using Microsoft.EntityFrameworkCore;
namespace Aethra.Admin.Data;

// Entities for the rows the rules protect.
public class Enemy { public int Id {get;set;} public int Floor {get;set;} public string Name {get;set;}=""; public string Type {get;set;}=""; public int Hp {get;set;} public int Power {get;set;} }
public class EnemyMove { public int Id {get;set;} public string EnemyType {get;set;}=""; public string Name {get;set;}=""; public string Type {get;set;}=""; public int Value {get;set;} public int Cooldown {get;set;} public bool ForBoss {get;set;} }
public class Item { public int Id {get;set;} public string Name {get;set;}=""; public string Type {get;set;}=""; public int Price {get;set;} public int Effect {get;set;} public bool Creative {get;set;} }
public class AuditLog { public int Id {get;set;} public string Who {get;set;}=""; public string TableName {get;set;}=""; public string RowId {get;set;}=""; public string? OldValue {get;set;} public string? NewValue {get;set;} public DateTime At {get;set;} }

// Maps to existing tables. All ASSUMED table/column names live here.
public class AdminDb(DbContextOptions<AdminDb> options) : DbContext(options)
{
    public DbSet<Enemy> Enemies => Set<Enemy>();
    public DbSet<EnemyMove> Moves => Set<EnemyMove>();
    public DbSet<Item> Items => Set<Item>();
    public DbSet<AuditLog> Audit => Set<AuditLog>();

    protected override void OnModelCreating(ModelBuilder b)
    {
        b.Entity<Enemy>().ToTable("enemies").HasIndex(e => e.Floor).IsUnique();
        b.Entity<EnemyMove>().ToTable("enemy_moves");
        b.Entity<Item>().ToTable("items");
        b.Entity<AuditLog>().ToTable("audit_log");
        // snake_case columns, e.g. EnemyType -> enemy_type
        foreach (var t in b.Model.GetEntityTypes())
            foreach (var p in t.GetProperties())
                p.SetColumnName(System.Text.RegularExpressions.Regex.Replace(p.Name, "(?<!^)([A-Z])", "_$1").ToLower());
    }
}
