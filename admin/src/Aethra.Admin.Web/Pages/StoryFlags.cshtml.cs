using Microsoft.AspNetCore.Mvc.RazorPages;

namespace Aethra.Admin.Web.Pages
{
    public class StoryFlagsModel : PageModel
    {
        public List<StoryFlagRow> Flags { get; set; } = new();

        public void OnGet()
        {
            Flags = new List<StoryFlagRow>
            {
                new StoryFlagRow
                {
                    Id = 1,
                    FlagName = "tutorial_completed",
                    Description = "Indicates whether the player has completed the tutorial.",
                    StoryEvent = "Tutorial Completion",
                    Category = "Progression",
                    DefaultValue = false
                },
                new StoryFlagRow
                {
                    Id = 2,
                    FlagName = "met_hollow_king",
                    Description = "Indicates whether the player has encountered the Hollow King.",
                    StoryEvent = "Hollow King Encounter",
                    Category = "Main Story",
                    DefaultValue = false
                },
                new StoryFlagRow
                {
                    Id = 3,
                    FlagName = "defeated_first_boss",
                    Description = "Indicates whether the first dungeon boss has been defeated.",
                    StoryEvent = "First Boss Defeated",
                    Category = "Progression",
                    DefaultValue = false
                },
                new StoryFlagRow
                {
                    Id = 4,
                    FlagName = "discovered_ancient_secret",
                    Description = "Indicates whether the player discovered the ancient secret.",
                    StoryEvent = "Ancient Secret Discovery",
                    Category = "Exploration",
                    DefaultValue = false
                },
                new StoryFlagRow
                {
                    Id = 5,
                    FlagName = "final_battle_unlocked",
                    Description = "Indicates whether the final battle has been unlocked.",
                    StoryEvent = "Final Battle Unlock",
                    Category = "Main Story",
                    DefaultValue = false
                }
            };
        }

        public class StoryFlagRow
        {
            public int Id { get; set; }

            public string FlagName { get; set; } = "";

            public string Description { get; set; } = "";

            public string StoryEvent { get; set; } = "";

            public string Category { get; set; } = "";

            public bool DefaultValue { get; set; }
        }
    }
}
