using Microsoft.AspNetCore.Mvc;
using Microsoft.AspNetCore.Mvc.RazorPages;

namespace Aethra.Admin.Web.Pages;

public class EnemyMovesModel : PageModel
{
    private static readonly List<EnemyMoveRow> MockMoves =
    [
        new() { Id = 1, EnemyType = "Slime", Name = "Acid Splash", Type = "Damage", Value = 15, Cooldown = 2 },
        new() { Id = 2, EnemyType = "Slime", Name = "Regenerate", Type = "Heal", Value = 10, Cooldown = 3 },
        new() { Id = 3, EnemyType = "Skeleton", Name = "Bone Strike", Type = "Damage", Value = 25, Cooldown = 2 },
        new() { Id = 4, EnemyType = "Skeleton", Name = "Bone Guard", Type = "Guard", Value = 20, Cooldown = 3 },
        new() { Id = 5, EnemyType = "Demon", Name = "Inferno", Type = "Damage", Value = 40, Cooldown = 3 },
        new() { Id = 6, EnemyType = "Demon", Name = "Dark Recovery", Type = "Heal", Value = 20, Cooldown = 4 },
        new() { Id = 7, EnemyType = "Dragon", Name = "Fire Breath", Type = "Damage", Value = 60, Cooldown = 3 },
        new() { Id = 8, EnemyType = "Boss", Name = "Hollow Strike", Type = "Damage", Value = 100, Cooldown = 4, IsBossMove = true }
    ];

    [BindProperty]
    public int MoveId { get; set; }

    [BindProperty]
    public string EnemyType { get; set; } = "Slime";

    [BindProperty]
    public string MoveName { get; set; } = "";

    [BindProperty]
    public string MoveType { get; set; } = "Damage";

    [BindProperty]
    public int Value { get; set; }

    [BindProperty]
    public int Cooldown { get; set; }

    [BindProperty]
    public bool IsBossMove { get; set; }

    public int? EditingMoveId { get; set; }

    public List<EnemyMoveRow> Moves { get; set; } = [];

    public void OnGet(int? editId)
    {
        Moves = MockMoves.OrderBy(x => x.EnemyType).ToList();

        if (editId.HasValue)
        {
            var move = MockMoves.FirstOrDefault(x => x.Id == editId);

            if (move != null)
            {
                EditingMoveId = move.Id;
                MoveId = move.Id;
                EnemyType = move.EnemyType;
                MoveName = move.Name;
                MoveType = move.Type;
                Value = move.Value;
                Cooldown = move.Cooldown;
                IsBossMove = move.IsBossMove;
            }
        }
    }

    public IActionResult OnPostSave()
    {
        string[] enemyTypes = { "Slime", "Skeleton", "Demon", "Dragon", "Boss" };
        string[] moveTypes = { "Damage", "Heal", "Guard" };

        if (!enemyTypes.Contains(EnemyType))
            ModelState.AddModelError(nameof(EnemyType), "Invalid enemy type.");

        if (!moveTypes.Contains(MoveType))
            ModelState.AddModelError(nameof(MoveType), "Invalid move type.");

        if (string.IsNullOrWhiteSpace(MoveName))
            ModelState.AddModelError(nameof(MoveName), "Move name is required.");

        if (Value < 1 || Value > 999)
            ModelState.AddModelError(nameof(Value), "Value must be between 1 and 999.");

        if (Cooldown < 0 || Cooldown > 99)
            ModelState.AddModelError(nameof(Cooldown), "Cooldown must be between 0 and 99.");

        if (!ModelState.IsValid)
        {
            EditingMoveId = MoveId == 0 ? null : MoveId;
            Moves = MockMoves.OrderBy(x => x.EnemyType).ToList();
            return Page();
        }

        if (MoveId == 0)
        {
            MockMoves.Add(new EnemyMoveRow
            {
                Id = MockMoves.Max(x => x.Id) + 1,
                EnemyType = EnemyType,
                Name = MoveName.Trim(),
                Type = MoveType,
                Value = Value,
                Cooldown = Cooldown,
                IsBossMove = IsBossMove
            });
        }
        else
        {
            var move = MockMoves.FirstOrDefault(x => x.Id == MoveId);

            if (move == null)
                return NotFound();

            move.EnemyType = EnemyType;
            move.Name = MoveName.Trim();
            move.Type = MoveType;
            move.Value = Value;
            move.Cooldown = Cooldown;
            move.IsBossMove = IsBossMove;
        }

        TempData["SuccessMessage"] = "Enemy move saved successfully.";
        return RedirectToPage();
    }

    public IActionResult OnPostDelete(int id)
    {
        var move = MockMoves.FirstOrDefault(x => x.Id == id);

        if (move == null)
            return NotFound();

        bool isLastDamageMove = move.Type == "Damage" &&
            MockMoves.Count(x => x.EnemyType == move.EnemyType && x.Type == "Damage") <= 1;

        bool isLastBossMove = move.IsBossMove &&
            MockMoves.Count(x => x.IsBossMove) <= 1;

        if (isLastDamageMove || isLastBossMove)
        {
            TempData["ErrorMessage"] =
                "Cannot delete this move. Every enemy type must retain a damage move and the game must retain a boss-fight move.";

            return RedirectToPage();
        }

        MockMoves.Remove(move);

        TempData["SuccessMessage"] = "Enemy move deleted successfully.";
        return RedirectToPage();
    }
}

public class EnemyMoveRow
{
    public int Id { get; set; }
    public string EnemyType { get; set; } = "";
    public string Name { get; set; } = "";
    public string Type { get; set; } = "";
    public int Value { get; set; }
    public int Cooldown { get; set; }
    public bool IsBossMove { get; set; }
}
