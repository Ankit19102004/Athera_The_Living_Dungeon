using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Mvc.RazorPages;
using System.ComponentModel.DataAnnotations;

namespace Aethra.Admin.Web.Pages
{
    public class RewardsModel : PageModel
    {
        private static readonly List<RewardRow> MockRewards = new()
        {
            new RewardRow { Id = 1, RewardType = "Coins", Amount = 100, ItemName = "", Weight = 40 },
            new RewardRow { Id = 2, RewardType = "Coins", Amount = 250, ItemName = "", Weight = 25 },
            new RewardRow { Id = 3, RewardType = "Item", Amount = 1, ItemName = "Health Potion", Weight = 20 },
            new RewardRow { Id = 4, RewardType = "Item", Amount = 1, ItemName = "Iron Sword", Weight = 10 },
            new RewardRow { Id = 5, RewardType = "Item", Amount = 1, ItemName = "Dragon Armor", Weight = 5 }
        };

        public List<RewardRow> Rewards { get; set; } = new();

        public int TotalWeight { get; set; }

        [BindProperty]
        public RewardInput Input { get; set; } = new();

        [TempData]
        public string? SuccessMessage { get; set; }

        [TempData]
        public string? ErrorMessage { get; set; }

        public void OnGet(int? editId)
        {
            LoadData();

            if (editId.HasValue)
            {
                var reward = MockRewards.FirstOrDefault(r => r.Id == editId.Value);

                if (reward != null)
                {
                    Input = new RewardInput
                    {
                        Id = reward.Id,
                        RewardType = reward.RewardType,
                        Amount = reward.Amount,
                        ItemName = reward.ItemName,
                        Weight = reward.Weight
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

            string[] allowedTypes = { "Coins", "Item" };

            if (!allowedTypes.Contains(Input.RewardType))
            {
                ModelState.AddModelError("Input.RewardType", "Invalid reward type.");
                LoadData();
                return Page();
            }

            if (Input.Weight < 1 || Input.Weight > 10000)
            {
                ModelState.AddModelError("Input.Weight", "Weight must be between 1 and 10000.");
                LoadData();
                return Page();
            }

            if (Input.Amount < 1 || Input.Amount > 999999)
            {
                ModelState.AddModelError("Input.Amount", "Amount must be between 1 and 999999.");
                LoadData();
                return Page();
            }

            if (Input.RewardType == "Item" && string.IsNullOrWhiteSpace(Input.ItemName))
            {
                ModelState.AddModelError("Input.ItemName", "Item name is required for item rewards.");
                LoadData();
                return Page();
            }

            if (Input.RewardType == "Coins")
            {
                Input.ItemName = "";
            }

            if (Input.Id == 0)
            {
                int newId = MockRewards.Count == 0
                    ? 1
                    : MockRewards.Max(r => r.Id) + 1;

                MockRewards.Add(new RewardRow
                {
                    Id = newId,
                    RewardType = Input.RewardType,
                    Amount = Input.Amount,
                    ItemName = Input.ItemName?.Trim() ?? "",
                    Weight = Input.Weight
                });

                SuccessMessage = "Reward added successfully.";
            }
            else
            {
                var existing = MockRewards.FirstOrDefault(r => r.Id == Input.Id);

                if (existing == null)
                {
                    ErrorMessage = "Reward not found.";
                    return RedirectToPage();
                }

                existing.RewardType = Input.RewardType;
                existing.Amount = Input.Amount;
                existing.ItemName = Input.ItemName?.Trim() ?? "";
                existing.Weight = Input.Weight;

                SuccessMessage = "Reward updated successfully.";
            }

            return RedirectToPage();
        }

        public IActionResult OnPostDelete(int id)
        {
            var reward = MockRewards.FirstOrDefault(r => r.Id == id);

            if (reward == null)
            {
                ErrorMessage = "Reward not found.";
            }
            else
            {
                MockRewards.Remove(reward);
                SuccessMessage = "Reward deleted successfully.";
            }

            return RedirectToPage();
        }

        private void LoadData()
        {
            TotalWeight = MockRewards.Sum(r => r.Weight);

            Rewards = MockRewards
                .OrderByDescending(r => r.Weight)
                .Select(r => new RewardRow
                {
                    Id = r.Id,
                    RewardType = r.RewardType,
                    Amount = r.Amount,
                    ItemName = r.ItemName,
                    Weight = r.Weight,
                    Probability = TotalWeight > 0
                        ? Math.Round((double)r.Weight / TotalWeight * 100, 2)
                        : 0
                })
                .ToList();
        }

        public class RewardInput
        {
            public int Id { get; set; }

            [Required]
            public string RewardType { get; set; } = "Coins";

            [Range(1, 999999, ErrorMessage = "Amount must be between 1 and 999999.")]
            public int Amount { get; set; } = 100;

            [StringLength(60)]
            public string? ItemName { get; set; }

            [Range(1, 10000, ErrorMessage = "Weight must be between 1 and 10000.")]
            public int Weight { get; set; } = 10;
        }

        public class RewardRow
        {
            public int Id { get; set; }
            public string RewardType { get; set; } = "";
            public int Amount { get; set; }
            public string ItemName { get; set; } = "";
            public int Weight { get; set; }
            public double Probability { get; set; }
        }
    }
}
