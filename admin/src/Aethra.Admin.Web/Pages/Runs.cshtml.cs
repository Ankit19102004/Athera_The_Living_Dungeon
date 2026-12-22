using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Mvc.RazorPages;

namespace Aethra.Admin.Web.Pages
{
    public class RunsModel : PageModel
    {
        private static readonly List<RunRow> MockRuns = new()
        {
            new RunRow
            {
                Id = 1001,
                PlayerName = "ShadowKnight",
                FinalFloor = 100,
                Ending = "True Ending",
                DurationMinutes = 145,
                CompletedAt = new DateTime(2026, 12, 20, 18, 30, 0)
            },
            new RunRow
            {
                Id = 1002,
                PlayerName = "DragonSlayer",
                FinalFloor = 75,
                Ending = "Dungeon Escape",
                DurationMinutes = 98,
                CompletedAt = new DateTime(2026, 12, 19, 14, 20, 0)
            },
            new RunRow
            {
                Id = 1003,
                PlayerName = "NightWalker",
                FinalFloor = 100,
                Ending = "Hollow King Defeated",
                DurationMinutes = 167,
                CompletedAt = new DateTime(2026, 12, 18, 20, 15, 0)
            },
            new RunRow
            {
                Id = 1004,
                PlayerName = "IronFist",
                FinalFloor = 42,
                Ending = "Dungeon Defeat",
                DurationMinutes = 54,
                CompletedAt = new DateTime(2026, 12, 17, 11, 45, 0)
            },
            new RunRow
            {
                Id = 1005,
                PlayerName = "Phoenix",
                FinalFloor = 88,
                Ending = "Dungeon Escape",
                DurationMinutes = 112,
                CompletedAt = new DateTime(2026, 12, 16, 16, 10, 0)
            }
        };

        public List<RunRow> Runs { get; set; } = new();

        public string SearchTerm { get; set; } = "";

        public string SelectedEnding { get; set; } = "All";

        public int TotalRuns { get; set; }

        public int HighestFloor { get; set; }

        public double AverageDuration { get; set; }

        [TempData]
        public string? SuccessMessage { get; set; }

        [TempData]
        public string? ErrorMessage { get; set; }

        public void OnGet(string? search, string? ending)
        {
            SearchTerm = search ?? "";
            SelectedEnding = ending ?? "All";

            LoadData();
        }

        public IActionResult OnPostDelete(int id)
        {
            var run = MockRuns.FirstOrDefault(r => r.Id == id);

            if (run == null)
            {
                ErrorMessage = "Run not found.";
            }
            else
            {
                MockRuns.Remove(run);
                SuccessMessage = $"Run #{id} deleted successfully.";
            }

            return RedirectToPage();
        }

        private void LoadData()
        {
            TotalRuns = MockRuns.Count;

            HighestFloor = MockRuns.Count > 0
                ? MockRuns.Max(r => r.FinalFloor)
                : 0;

            AverageDuration = MockRuns.Count > 0
                ? Math.Round(MockRuns.Average(r => r.DurationMinutes), 1)
                : 0;

            IEnumerable<RunRow> query = MockRuns;

            if (!string.IsNullOrWhiteSpace(SearchTerm))
            {
                query = query.Where(r =>
                    r.PlayerName.Contains(
                        SearchTerm,
                        StringComparison.OrdinalIgnoreCase
                    )
                    || r.Id.ToString().Contains(SearchTerm)
                );
            }

            if (SelectedEnding != "All")
            {
                query = query.Where(r => r.Ending == SelectedEnding);
            }

            Runs = query
                .OrderByDescending(r => r.CompletedAt)
                .ToList();
        }

        public class RunRow
        {
            public int Id { get; set; }

            public string PlayerName { get; set; } = "";

            public int FinalFloor { get; set; }

            public string Ending { get; set; } = "";

            public int DurationMinutes { get; set; }

            public DateTime CompletedAt { get; set; }
        }
    }
}
