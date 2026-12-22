using Microsoft.AspNetCore.Mvc.RazorPages;

namespace Aethra.Admin.Web.Pages
{
    public class AuditLogModel : PageModel
    {
        private static readonly List<AuditLogRow> MockLogs = new()
        {
            new AuditLogRow
            {
                Id = 1,
                AdminName = "Admin",
                TableName = "Enemies",
                RecordId = 12,
                Action = "UPDATE",
                OldValue = "HP: 100",
                NewValue = "HP: 150",
                CreatedAt = new DateTime(2026, 12, 22, 10, 30, 0)
            },
            new AuditLogRow
            {
                Id = 2,
                AdminName = "Admin",
                TableName = "Items",
                RecordId = 5,
                Action = "INSERT",
                OldValue = "—",
                NewValue = "Health Potion, Price: 50",
                CreatedAt = new DateTime(2026, 12, 22, 11, 15, 0)
            },
            new AuditLogRow
            {
                Id = 3,
                AdminName = "Admin",
                TableName = "EnemyMoves",
                RecordId = 8,
                Action = "UPDATE",
                OldValue = "Damage: 20",
                NewValue = "Damage: 30",
                CreatedAt = new DateTime(2026, 12, 21, 14, 20, 0)
            },
            new AuditLogRow
            {
                Id = 4,
                AdminName = "Admin",
                TableName = "Quests",
                RecordId = 3,
                Action = "DELETE",
                OldValue = "Defeat 5 Skeletons",
                NewValue = "—",
                CreatedAt = new DateTime(2026, 12, 21, 16, 45, 0)
            },
            new AuditLogRow
            {
                Id = 5,
                AdminName = "Admin",
                TableName = "Rewards",
                RecordId = 2,
                Action = "UPDATE",
                OldValue = "Weight: 20",
                NewValue = "Weight: 35",
                CreatedAt = new DateTime(2026, 12, 20, 12, 10, 0)
            },
            new AuditLogRow
            {
                Id = 6,
                AdminName = "Admin",
                TableName = "Runs",
                RecordId = 1004,
                Action = "DELETE",
                OldValue = "IronFist - Dungeon Defeat",
                NewValue = "—",
                CreatedAt = new DateTime(2026, 12, 19, 17, 30, 0)
            }
        };

        public List<AuditLogRow> Logs { get; set; } = new();

        public string SearchTerm { get; set; } = "";

        public string SelectedTable { get; set; } = "All";

        public string SelectedAction { get; set; } = "All";

        public DateTime? FromDate { get; set; }

        public DateTime? ToDate { get; set; }

        public int TotalLogs { get; set; }

        public void OnGet(
            string? search,
            string? table,
            string? action,
            DateTime? fromDate,
            DateTime? toDate)
        {
            SearchTerm = search ?? "";
            SelectedTable = table ?? "All";
            SelectedAction = action ?? "All";
            FromDate = fromDate;
            ToDate = toDate;

            LoadData();
        }

        private void LoadData()
        {
            TotalLogs = MockLogs.Count;

            IEnumerable<AuditLogRow> query = MockLogs;

            if (!string.IsNullOrWhiteSpace(SearchTerm))
            {
                query = query.Where(log =>
                    log.AdminName.Contains(
                        SearchTerm,
                        StringComparison.OrdinalIgnoreCase)
                    ||
                    log.TableName.Contains(
                        SearchTerm,
                        StringComparison.OrdinalIgnoreCase)
                    ||
                    log.RecordId.ToString().Contains(SearchTerm)
                    ||
                    log.OldValue.Contains(
                        SearchTerm,
                        StringComparison.OrdinalIgnoreCase)
                    ||
                    log.NewValue.Contains(
                        SearchTerm,
                        StringComparison.OrdinalIgnoreCase)
                );
            }

            if (SelectedTable != "All")
            {
                query = query.Where(log =>
                    log.TableName == SelectedTable);
            }

            if (SelectedAction != "All")
            {
                query = query.Where(log =>
                    log.Action == SelectedAction);
            }

            if (FromDate.HasValue)
            {
                query = query.Where(log =>
                    log.CreatedAt.Date >= FromDate.Value.Date);
            }

            if (ToDate.HasValue)
            {
                query = query.Where(log =>
                    log.CreatedAt.Date <= ToDate.Value.Date);
            }

            Logs = query
                .OrderByDescending(log => log.CreatedAt)
                .ToList();
        }

        public class AuditLogRow
        {
            public int Id { get; set; }

            public string AdminName { get; set; } = "";

            public string TableName { get; set; } = "";

            public int RecordId { get; set; }

            public string Action { get; set; } = "";

            public string OldValue { get; set; } = "";

            public string NewValue { get; set; } = "";

            public DateTime CreatedAt { get; set; }
        }
    }
}
