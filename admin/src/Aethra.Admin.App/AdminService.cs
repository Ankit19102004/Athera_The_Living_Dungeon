using System.Data;
using System.Text.Json;
using Aethra.Admin.Data;
using Microsoft.EntityFrameworkCore;
namespace Aethra.Admin.App;

// Thrown when a change breaks a game rule; show Message on the page.
public class RuleException(string message) : Exception(message);

// All rule checks and audited saves. The web layer must write only through this.
public class AdminService(AdminDb db)
{
    static readonly string[] EnemyTypes = ["slime","skeleton","demon","dragon","boss"];
    static readonly string[] MoveTypes = ["damage","heal","guard"];
    static readonly string[] ItemTypes = ["weapon","shield","armor","potion","elixir"];

    static void Check(bool ok, string message) { if (!ok) throw new RuleException(message); }

    public Task UpdateEnemy(Enemy e, string who) => Save(who, async () =>
    {
        var old = await db.Enemies.FindAsync(e.Id);
        Check(old != null, "Enemy not found.");
        Check(!string.IsNullOrWhiteSpace(e.Name), "Name is required.");
        Check(EnemyTypes.Contains(e.Type), "Unknown enemy type.");
        Check(e.Hp is >= 1 and <= 99999, "HP must be 1-99999.");
        Check(e.Power is >= 1 and <= 999, "Power must be 1-999.");
        Check(e.Floor == old!.Floor, "An enemy cannot move to another floor.");
        Check(old.Floor != 100 || e.Type == "boss", "Floor 100 must stay a boss.");
        db.Entry(old).CurrentValues.SetValues(e);
    });

    public Task DeleteEnemy(int id) => throw new RuleException("Floor enemies cannot be deleted.");

    // Id 0 adds a move; otherwise edits it.
    public Task SaveMove(EnemyMove m, string who) => Save(who, async () =>
    {
        Check(EnemyTypes.Contains(m.EnemyType), "Unknown enemy type.");
        Check(MoveTypes.Contains(m.Type), "Unknown move type.");
        Check(!string.IsNullOrWhiteSpace(m.Name) && m.Value >= 0 && m.Cooldown >= 0, "Name required; value and cooldown must be 0 or more.");
        if (m.Id == 0) { db.Moves.Add(m); return; }
        var old = await db.Moves.FindAsync(m.Id);
        Check(old != null, "Move not found.");
        await CheckRemaining(old!.EnemyType, m.Id, old.EnemyType == m.EnemyType ? m : null);
        db.Entry(old).CurrentValues.SetValues(m);
    });

    public Task DeleteMove(int id, string who) => Save(who, async () =>
    {
        var old = await db.Moves.FindAsync(id);
        Check(old != null, "Move not found.");
        await CheckRemaining(old!.EnemyType, id, null);
        db.Moves.Remove(old);
    });

    async Task CheckRemaining(string type, int changedId, EnemyMove? replacement)
    {
        var moves = await db.Moves.AsNoTracking().Where(x => x.EnemyType == type && x.Id != changedId).ToListAsync();
        if (replacement != null) moves.Add(replacement);
        Check(moves.Any(x => x.Type == "damage"), $"{type} must keep a damage move.");
        Check(moves.Any(x => x.ForBoss), $"{type} must keep a boss-fight move.");
    }

    // Id 0 adds an item; otherwise edits it.
    public Task SaveItem(Item i, string who) => Save(who, async () =>
    {
        Check(!string.IsNullOrWhiteSpace(i.Name), "Name is required.");
        Check(ItemTypes.Contains(i.Type), "Unknown item type.");
        Check(i.Price >= 0, "Price must be 0 or more.");
        Check(i.Type != "potion" || i.Effect > 0, "A potion needs a positive heal effect.");
        if (i.Id == 0) { db.Items.Add(i); return; }
        var old = await db.Items.FindAsync(i.Id);
        Check(old != null, "Item not found.");
        db.Entry(old!).CurrentValues.SetValues(i);
    });

    // One transaction holds both the change and its audit rows.
    async Task Save(string who, Func<Task> change)
    {
        db.ChangeTracker.Clear();
        await using var tx = await db.Database.BeginTransactionAsync(IsolationLevel.Serializable);
        await change();
        db.ChangeTracker.DetectChanges();
        var changes = db.ChangeTracker.Entries()
            .Where(x => x.State is EntityState.Added or EntityState.Modified or EntityState.Deleted)
            .Select(x => (Entry: x, State: x.State,
                Old: x.State == EntityState.Added ? null : JsonSerializer.Serialize(x.OriginalValues.ToObject())))
            .ToList();
        await db.SaveChangesAsync(); // assigns new ids
        foreach (var (entry, state, old) in changes)
            db.Audit.Add(new AuditLog {
                Who = who, At = DateTime.UtcNow,
                TableName = entry.Metadata.GetTableName()!,
                RowId = entry.Property("Id").CurrentValue!.ToString()!,
                OldValue = old,
                NewValue = state == EntityState.Deleted ? null : JsonSerializer.Serialize(entry.Entity) });
        await db.SaveChangesAsync();
        await tx.CommitAsync();
    }
}
