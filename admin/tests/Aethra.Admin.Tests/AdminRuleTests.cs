using Aethra.Admin.App;
using Aethra.Admin.Data;
using Microsoft.Data.Sqlite;
using Microsoft.EntityFrameworkCore;
using Xunit;
namespace Aethra.Admin.Tests;

// Rule and audit tests on an in-memory SQLite database.
public class AdminRuleTests : IDisposable
{
    readonly SqliteConnection conn = new("DataSource=:memory:");
    readonly AdminDb db;
    readonly AdminService service;

    public AdminRuleTests()
    {
        conn.Open();
        db = new AdminDb(new DbContextOptionsBuilder<AdminDb>().UseSqlite(conn).Options);
        db.Database.EnsureCreated();
        db.Enemies.Add(new Enemy { Id = 100, Floor = 100, Name = "King", Type = "boss", Hp = 500, Power = 50 });
        db.Moves.Add(new EnemyMove { Id = 1, EnemyType = "boss", Name = "Smash", Type = "damage", ForBoss = true });
        db.SaveChanges();
        service = new AdminService(db);
    }

    static Enemy King(int hp = 500, string type = "boss") => new() { Id = 100, Floor = 100, Name = "King", Type = type, Hp = hp, Power = 50 };

    async Task Rejected(Func<Task> act)
    {
        await Assert.ThrowsAsync<RuleException>(act);
        Assert.Empty(db.Audit);
    }

    [Theory, InlineData(0), InlineData(100000)]
    public Task HpOutOfRange(int hp) => Rejected(() => service.UpdateEnemy(King(hp), "admin"));
    [Fact] public Task Floor100StaysBoss() => Rejected(() => service.UpdateEnemy(King(type: "slime"), "admin"));
    [Fact] public Task FloorDeleteRejected() => Rejected(() => service.DeleteEnemy(100));
    [Fact] public Task ZeroHealPotionRejected() => Rejected(() => service.SaveItem(new Item { Name = "P", Type = "potion" }, "admin"));
    [Fact] public Task LastDamageMoveKept() => Rejected(() => service.DeleteMove(1, "admin"));

    [Fact]
    public async Task SuccessfulChangeIsAudited()
    {
        await service.UpdateEnemy(King(900), "admin");
        var row = Assert.Single(db.Audit);
        Assert.Contains("500", row.OldValue);
        Assert.Contains("900", row.NewValue);
    }

    public void Dispose() { db.Dispose(); conn.Dispose(); }
}
