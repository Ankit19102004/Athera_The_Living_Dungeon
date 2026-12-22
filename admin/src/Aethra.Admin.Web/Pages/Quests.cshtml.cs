using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Mvc.RazorPages;
using System.ComponentModel.DataAnnotations;

namespace Aethra.Admin.Web.Pages
{
    public class QuestsModel : PageModel
    {
        private static readonly List<QuestRow> MockQuests = new()
        {
            new QuestRow { Id = 1, Title = "Slime Hunter", Giver = "Village Guard", TargetEnemy = "Slime", RequiredCount = 5, CoinReward = 100, ItemReward = "Health Potion" },
            new QuestRow { Id = 2, Title = "Bone Collector", Giver = "Old Scholar", TargetEnemy = "Skeleton", RequiredCount = 8, CoinReward = 180, ItemReward = "Iron Sword" },
            new QuestRow { Id = 3, Title = "Demon Slayer", Giver = "Royal Knight", TargetEnemy = "Demon", RequiredCount = 3, CoinReward = 300, ItemReward = "Greater Elixir" },
            new QuestRow { Id = 4, Title = "Dragon Threat", Giver = "King Aldric", TargetEnemy = "Dragon", RequiredCount = 1, CoinReward = 500, ItemReward = "Dragon Armor" }
        };

        public List<QuestRow> Quests { get; set; } = new();

        public List<DailyQuestRow> DailyRotation { get; set; } = new();

        [BindProperty]
        public QuestInput Input { get; set; } = new();

        [TempData]
        public string? SuccessMessage { get; set; }

        [TempData]
        public string? ErrorMessage { get; set; }

        public void OnGet(int? editId)
        {
            LoadData();

            if (editId.HasValue)
            {
                var quest = MockQuests.FirstOrDefault(q => q.Id == editId.Value);

                if (quest != null)
                {
                    Input = new QuestInput
                    {
                        Id = quest.Id,
                        Title = quest.Title,
                        Giver = quest.Giver,
                        TargetEnemy = quest.TargetEnemy,
                        RequiredCount = quest.RequiredCount,
                        CoinReward = quest.CoinReward,
                        ItemReward = quest.ItemReward
                    };
                }
            }
        }

        public IActionResult OnPostSave()
        {
            if (!ModelState.IsValid)
            {
                LoadData();
                return Page();
            }

            string[] allowedEnemies =
            {
                "Slime", "Skeleton", "Demon", "Dragon", "Boss"
            };

            if (!allowedEnemies.Contains(Input.TargetEnemy))
            {
                ModelState.AddModelError("Input.TargetEnemy", "Invalid enemy type.");
                LoadData();
                return Page();
            }

            if (Input.RequiredCount < 1 || Input.RequiredCount > 999)
            {
                ModelState.AddModelError("Input.RequiredCount", "Count must be between 1 and 999.");
                LoadData();
                return Page();
            }

            if (Input.CoinReward < 0)
            {
                ModelState.AddModelError("Input.CoinReward", "Coin reward cannot be negative.");
                LoadData();
                return Page();
            }

            if (Input.Id == 0)
            {
                int newId = MockQuests.Count == 0
                    ? 1
                    : MockQuests.Max(q => q.Id) + 1;

                MockQuests.Add(new QuestRow
                {
                    Id = newId,
                    Title = Input.Title.Trim(),
                    Giver = Input.Giver.Trim(),
                    TargetEnemy = Input.TargetEnemy,
                    RequiredCount = Input.RequiredCount,
                    CoinReward = Input.CoinReward,
                    ItemReward = Input.ItemReward?.Trim() ?? ""
                });

                SuccessMessage = "Quest created successfully.";
            }
            else
            {
                var existing = MockQuests.FirstOrDefault(q => q.Id == Input.Id);

                if (existing == null)
                {
                    ErrorMessage = "Quest not found.";
                    return RedirectToPage();
                }

                existing.Title = Input.Title.Trim();
                existing.Giver = Input.Giver.Trim();
                existing.TargetEnemy = Input.TargetEnemy;
                existing.RequiredCount = Input.RequiredCount;
                existing.CoinReward = Input.CoinReward;
                existing.ItemReward = Input.ItemReward?.Trim() ?? "";

                SuccessMessage = "Quest updated successfully.";
            }

            return RedirectToPage();
        }

        public IActionResult OnPostDelete(int id)
        {
            var quest = MockQuests.FirstOrDefault(q => q.Id == id);

            if (quest == null)
            {
                ErrorMessage = "Quest not found.";
            }
            else
            {
                MockQuests.Remove(quest);
                SuccessMessage = "Quest deleted successfully.";
            }

            return RedirectToPage();
        }

        private void LoadData()
        {
            Quests = MockQuests
                .OrderBy(q => q.Id)
                .ToList();

            DailyRotation = Enumerable.Range(0, 14)
                .Select(day => new DailyQuestRow
                {
                    Date = DateTime.Today.AddDays(day),
                    QuestTitle = Quests.Count == 0
                        ? "No quest available"
                        : Quests[day % Quests.Count].Title
                })
                .ToList();
        }

        public class QuestInput
        {
            public int Id { get; set; }

            [Required(ErrorMessage = "Quest title is required.")]
            [StringLength(80, ErrorMessage = "Title cannot exceed 80 characters.")]
            public string Title { get; set; } = "";

            [Required(ErrorMessage = "Quest giver is required.")]
            [StringLength(60)]
            public string Giver { get; set; } = "";

            [Required]
            public string TargetEnemy { get; set; } = "Slime";

            [Range(1, 999, ErrorMessage = "Count must be between 1 and 999.")]
            public int RequiredCount { get; set; } = 1;

            [Range(0, 999999, ErrorMessage = "Coin reward cannot be negative.")]
            public int CoinReward { get; set; }

            [StringLength(60)]
            public string? ItemReward { get; set; }
        }

        public class QuestRow
        {
            public int Id { get; set; }
            public string Title { get; set; } = "";
            public string Giver { get; set; } = "";
            public string TargetEnemy { get; set; } = "";
            public int RequiredCount { get; set; }
            public int CoinReward { get; set; }
            public string ItemReward { get; set; } = "";
        }

        public class DailyQuestRow
        {
            public DateTime Date { get; set; }
            public string QuestTitle { get; set; } = "";
        }
    }
}
