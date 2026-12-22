using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Mvc.RazorPages;

namespace Aethra.Admin.Web.Pages;

public sealed class FloorsModel : PageModel
{
    private static readonly List<FloorRow> MockFloors =
        Enumerable.Range(1, 100)
            .Select(i => new FloorRow
            {
                Id = i,
                Name = i == 100 ? "The Hollow King" : $"Floor Enemy {i}",
                Type = i == 100 ? "Boss" :
                    i % 4 == 0 ? "Skeleton" :
                    i % 3 == 0 ? "Demon" :
                    i % 2 == 0 ? "Slime" : "Dragon",
                Hp = i == 100 ? 99999 : 100 + (i * 25),
                Power = i == 100 ? 999 : 10 + i
            }).ToList();

    [BindProperty]
    public int FloorId { get; set; }

    [BindProperty]
    public string EnemyName { get; set; } = "";

    [BindProperty]
    public string EnemyType { get; set; } = "";

    [BindProperty]
    public int Hp { get; set; }

    [BindProperty]
    public int Power { get; set; }

    public int? EditingFloorId { get; set; }

    public string SearchTerm { get; set; } = "";

    public string SelectedType { get; set; } = "All";

    public List<FloorRow> Floors { get; set; } = [];

    public void OnGet(int? editFloor, string? search, string? type)
    {
        SearchTerm = search ?? "";
        SelectedType = type ?? "All";
        EditingFloorId = editFloor;

        LoadFloors();

        if (editFloor.HasValue)
        {
            var floor = MockFloors.FirstOrDefault(x => x.Id == editFloor);

            if (floor != null)
            {
                FloorId = floor.Id;
                EnemyName = floor.Name;
                EnemyType = floor.Type;
                Hp = floor.Hp;
                Power = floor.Power;
            }
        }
    }

    public IActionResult OnPostSave()
    {
        var floor = MockFloors.FirstOrDefault(x => x.Id == FloorId);

        if (floor == null)
            return NotFound();

        if (string.IsNullOrWhiteSpace(EnemyName))
            ModelState.AddModelError(nameof(EnemyName), "Enemy name is required.");

        if (Hp < 1 || Hp > 99999)
            ModelState.AddModelError(nameof(Hp), "HP must be between 1 and 99,999.");

        if (Power < 1 || Power > 999)
            ModelState.AddModelError(nameof(Power), "Power must be between 1 and 999.");

        string[] allowedTypes = { "Slime", "Skeleton", "Demon", "Dragon", "Boss" };

        if (!allowedTypes.Contains(EnemyType))
            ModelState.AddModelError(nameof(EnemyType), "Invalid enemy type.");

        if (floor.Id == 100 && EnemyType != "Boss")
            ModelState.AddModelError(nameof(EnemyType), "Floor 100 must remain a Boss.");

        if (!ModelState.IsValid)
        {
            EditingFloorId = FloorId;
            LoadFloors();
            return Page();
        }

        floor.Name = EnemyName.Trim();
        floor.Type = floor.Id == 100 ? "Boss" : EnemyType;
        floor.Hp = Hp;
        floor.Power = Power;

        TempData["SuccessMessage"] = $"Floor {FloorId} updated successfully.";

        return RedirectToPage();
    }

    private void LoadFloors()
    {
        IEnumerable<FloorRow> result = MockFloors;

        if (!string.IsNullOrWhiteSpace(SearchTerm))
        {
            result = result.Where(x =>
                x.Name.Contains(SearchTerm, StringComparison.OrdinalIgnoreCase) ||
                x.Id.ToString() == SearchTerm);
        }

        if (SelectedType != "All")
        {
            result = result.Where(x => x.Type == SelectedType);
        }

        Floors = result.OrderBy(x => x.Id).ToList();
    }
}

public sealed class FloorRow
{
    public int Id { get; set; }
    public string Name { get; set; } = "";
    public string Type { get; set; } = "";
    public int Hp { get; set; }
    public int Power { get; set; }
}
