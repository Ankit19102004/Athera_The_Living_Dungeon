using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Mvc.RazorPages;
using System.ComponentModel.DataAnnotations;

namespace Aethra.Admin.Web.Pages;

public class ItemsModel : PageModel
{
    private static readonly List<ItemRow> MockItems =
    [
        new() { Id = 1, Name = "Iron Sword", Type = "Weapon", Price = 100, Effect = 15, IsCreative = false },
        new() { Id = 2, Name = "Wooden Shield", Type = "Shield", Price = 80, Effect = 10, IsCreative = false },
        new() { Id = 3, Name = "Dragon Armor", Type = "Armor", Price = 500, Effect = 50, IsCreative = true },
        new() { Id = 4, Name = "Health Potion", Type = "Potion", Price = 50, Effect = 30, IsCreative = false },
        new() { Id = 5, Name = "Greater Elixir", Type = "Elixir", Price = 150, Effect = 75, IsCreative = false }
    ];

    public List<ItemRow> Items { get; set; } = [];

    public string SearchTerm { get; set; } = "";
    public string SelectedType { get; set; } = "All";

    [BindProperty]
    public ItemInput Input { get; set; } = new();

    public void OnGet(string? search, string? type, int? edit)
    {
        SearchTerm = search ?? "";
        SelectedType = type ?? "All";

        LoadItems();

        if (edit.HasValue)
        {
            var item = MockItems.FirstOrDefault(x => x.Id == edit.Value);

            if (item != null)
            {
                Input = new ItemInput
                {
                    Id = item.Id,
                    Name = item.Name,
                    Type = item.Type,
                    Price = item.Price,
                    Effect = item.Effect,
                    IsCreative = item.IsCreative
                };
            }
        }
    }

    public IActionResult OnPostSave()
    {
        if (!new[] { "Weapon", "Shield", "Armor", "Potion", "Elixir" }
            .Contains(Input.Type))
        {
            ModelState.AddModelError("Input.Type", "Invalid item type.");
        }

        if (Input.Type == "Potion" && Input.Effect <= 0)
        {
            ModelState.AddModelError("Input.Effect",
                "Potion healing effect must be positive.");
        }

        if (!ModelState.IsValid)
        {
            LoadItems();
            return Page();
        }

        if (Input.Id == 0)
        {
            MockItems.Add(new ItemRow
            {
                Id = MockItems.Max(x => x.Id) + 1,
                Name = Input.Name,
                Type = Input.Type,
                Price = Input.Price,
                Effect = Input.Effect,
                IsCreative = Input.IsCreative
            });

            TempData["SuccessMessage"] = "Item added successfully.";
        }
        else
        {
            var item = MockItems.FirstOrDefault(x => x.Id == Input.Id);

            if (item == null)
                return NotFound();

            item.Name = Input.Name;
            item.Type = Input.Type;
            item.Price = Input.Price;
            item.Effect = Input.Effect;
            item.IsCreative = Input.IsCreative;

            TempData["SuccessMessage"] = "Item updated successfully.";
        }

        return RedirectToPage();
    }

    public IActionResult OnPostDelete(int id)
    {
        var item = MockItems.FirstOrDefault(x => x.Id == id);

        if (item != null)
        {
            MockItems.Remove(item);
            TempData["SuccessMessage"] = "Item deleted successfully.";
        }

        return RedirectToPage();
    }

    private void LoadItems()
    {
        Items = MockItems
            .Where(x => string.IsNullOrWhiteSpace(SearchTerm)
                || x.Name.Contains(SearchTerm, StringComparison.OrdinalIgnoreCase))
            .Where(x => SelectedType == "All" || x.Type == SelectedType)
            .OrderBy(x => x.Id)
            .ToList();
    }

    public class ItemInput
    {
        public int Id { get; set; }

        [Required(ErrorMessage = "Item name is required.")]
        [StringLength(60)]
        public string Name { get; set; } = "";

        [Required]
        public string Type { get; set; } = "Weapon";

        [Range(0, int.MaxValue, ErrorMessage = "Price cannot be negative.")]
        public int Price { get; set; }

        [Range(0, 99999, ErrorMessage = "Effect cannot be negative.")]
        public int Effect { get; set; }

        public bool IsCreative { get; set; }
    }

    public class ItemRow
    {
        public int Id { get; set; }
        public string Name { get; set; } = "";
        public string Type { get; set; } = "";
        public int Price { get; set; }
        public int Effect { get; set; }
        public bool IsCreative { get; set; }
    }
}
