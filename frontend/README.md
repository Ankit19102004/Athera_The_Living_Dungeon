# Aethra web frontend (React 18 + Vite + TypeScript)

The browser screens for Aethra: hero creation, city, battle, guild, store and inventory.
It only displays what the Spring Boot server sends; all game rules stay in the backend.

```
frontend/
  index.html  package.json  vite.config.ts  tsconfig*.json  .env.example
  src/
    main.tsx  App.tsx  styles.css
    config.ts         game name, subtitle and tagline (change the name here)
    api.ts            every endpoint as a typed fetch function
    types.ts          interfaces that mirror the backend DTOs
    storage.ts        current hero id in localStorage (try/catch)
    format.ts  classInfo.ts            display helpers and class texts
    hooks/            useLoad, useHeroId, useReducedMotion, useViewScale, useEffectOnce
    sprites/          atlas.ts (sheet reader), sheets.ts (loader), bodies.ts (heroes and enemies),
                      effects.ts, powerFx.ts (power -> animation + effect)
    components/       SpriteAnimator, Fighter, Portrait, StageBackground, Bar, Loading, ErrorBox,
                      ScreenHeader, LearnPower, RequireHero
    screens/          HeroCreate, City, Character, Battle, Guild, Store, Inventory
    assets/sprites/   CC0 sprite sheets (PNG + JSON atlas), see assets/sprites/README.txt
```

## How to run

You need Node.js 18 or newer, and the backend running on http://localhost:8080
(database loaded, engine built: see `server/README.md`).

1. Install the packages:

       cd frontend
       npm install

2. Set the backend address. Copy the template and edit it if needed:

       cp .env.example .env

   - `VITE_API_URL` is the base URL of the server. **Leave it empty in development.** The backend sends
     no CORS headers, so the browser calls `/api` on the Vite server and Vite forwards it to
     `VITE_PROXY_TARGET` (default `http://localhost:8080`).
   - Set `VITE_API_URL=https://your-host` only when the page and the API share an origin or sit behind
     the same reverse proxy.

3. Start the dev server:

       npm run dev

   Open http://localhost:5173. Other commands: `npm run build` (production files in `dist/`),
   `npm run preview`, `npm run typecheck`.

## Play one full run

1. **Create a hero.** Type a name, pick a gender and a class card, press *Begin the adventure*.
   (Try pressing it empty first to see the errors next to each field.)
2. **City.** You see your hp, coins and floor 1. Press **Dungeon**.
3. **Fight.** Floor 1 is a slime. Press a power button each turn; the log shows what the engine
   reports. A power you just used greys out with its cooldown. Keep going until the slime is defeated.
4. **Victory.** The green panel shows the xp and coins you earned (and any loot or quest progress).
   If you levelled up, pick the new power and the power to forget. Press **Continue** to return to the city.
5. **Character** (city screen) opens the character board: story, level and xp, stats and the 4 powers (the magnifier shows a power's details).
6. Optional: **Guild** to accept quests (a 4th active quest is refused), **Store** to buy a Health Potion,
   **Inventory** to use it (disabled at full hp) or sell it for half the price.
7. **Restart with a new hero** (city screen) clears only the browser's saved hero id; the old hero stays in the database.

## Notes

- Every screen sits on one stage background (`components/StageBackground.tsx`): a light lilac page with a purple diagonal band, like the character-board reference. Dark mode swaps the colours.
- Characters are animated sprite sheets (CC0, by SpriteCanvas). Warrior and Mage use the swordsman, Healer and Rogue use the moss knight (tinted per class). Enemies: slime = slime, skeleton = goblin (grey), demon / dragon / boss = golem (tinted); unknown types use the mushroom. Each power has an animation and an effect in `sprites/powerFx.ts`.
- The hero stands on a still frame until it acts. With `prefers-reduced-motion` all sprite animation and effects are off and the numbers just update.
- The game name is `GAME_NAME` in `src/config.ts` (currently "Aethra").

- Animations are plain CSS transforms. Sprites stay still until the hero attacks; with
  `prefers-reduced-motion` all motion is switched off. A dark theme follows `prefers-color-scheme`.
- The server does not send the enemy's maximum hp or name, so the enemy bar shows `HP ???` before the
  first hit, then its hp relative to the highest value seen. The enemy is named after its type.
- Class descriptions and starting powers on the creation screen are display text in `src/classInfo.ts`.
- The floor 100 boss shows a placeholder message, as the backend has no boss fight yet.
