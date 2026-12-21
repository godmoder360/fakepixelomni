# FakepixelOmni (fpomni) 1.6.0

Client-side QoL mod for Fakepixel SkyBlock, Minecraft 1.8.9 Forge, MCP stable_22.

## Build without using your laptop (GitHub Actions)
1. Create a repository on github.com and put the contents of this folder at its root,
   including the hidden `.github` folder. (GitHub Desktop keeps it; drag-and-drop in the
   browser may skip it, in which case add `.github/workflows/build.yml` with "Add file".)
2. Open the **Actions** tab. The `build` workflow runs on each push.
3. Download the `FakepixelOmni` artifact and put the jar in your `mods` folder.

If it fails, copy the log of the red step and send it back.

## Build locally (needs JDK 8 and 17, with 17 as JAVA_HOME)
    ./gradlew build          # jar in build/libs

## In game
| Action | How |
|---|---|
| Menu | Right Shift or `/fpomni` |
| Move HUD | `/fpomni hud` |
| Test alert | `/fpomni test` |
| Check detection | `/fpomni debug` |
| Set profile by hand | `/fpomni profile <name>` |

## Island chest search
On your own island, open each chest once; contents and position are saved per profile. Then type
in Aetheria's inventory search bar: chests holding a match are outlined through walls with the
number of matching items. Without Aetheria, use `/fpomni find <text>` and `/fpomni find clear`.
`/fpomni chests` shows what is remembered and whether your island and Aetheria are detected.
A broken chest is dropped automatically. If the island is not detected, turn on
"Treat every area as my island" in the menu. A container counts when it opens right after you click a chest block.

## Dungeon, combat and skill features
| Feature | Notes |
|---|---|
| Party Finder rules | Colours listings green/yellow/red; rules in the menu, `/fpomni party` |
| Join announcer | Class and level from chat, plus gear you have seen on them and any Cata level noted |
| Party HUD | Health, absorption, dead state; mana is shown for you only |
| Blessings, Mimic, Prince | Set Paul, Forbidden Blessing and Faker in the menu; floor III+ is detected |
| Dungeonbreaker waypoints | Needs Aetheria with Secrets on. See "Waypoints and paths" below |
| Buff bars | Started by right-clicking the item; durations are adjustable |
| Slayer ETA | Mobs left, cycle times, drops, RNG meter from chat or its menu |
| Bestiary | Open Bestiary pages once; counts melee kills and deaths that match a Combat XP gain |
| Forge timers, Powder to Max | On by default. Aetheria has both, so switch one side off if you see double |
| Nucleus checklist | Crystals from chat and tab; parts from your inventory, by name or item id |
| Sea creature counter | All creatures in range, with yours picked out from the catch message |
| Crimson Isle | Quests from tab, Kuudra tier, Dojo belt and a world guide for each test |

Check the server's rules before using through-wall outlines, Dojo guides or automatic party
messages.

## Waypoints and paths (needs Aetheria with Secrets on)
| Action | How |
|---|---|
| Mark or unmark a block | Look at it, press **B** |
| Name a block | Sneak + **B**, type the name, press Enter (or `/fpomni dbw name <name>`) |
| Make a path | Look at the start block, press **N**; look at the end block, press **N** |
| Name the last path | `/fpomni dbw path name <name>` |
| Remove the last path | `/fpomni dbw path undo` |
| Export | `/fpomni dbw export` (also written on every change) |

The export is `config/fpomni/export/waypoints.json`. Rooms added to
`assets/fpomni/data/waypoints.json` ship with the mod and never overwrite your own marks.

## Advisors
| Feature | How |
|---|---|
| Setup reminder | Automatic while mining, farming, foraging, fishing or fighting. Uses a loadout named after the activity (`/fpomni loadout save mining`); otherwise flags only gear known to belong elsewhere. `/fpomni setup write` to edit the list |
| Magic find reminder | Appears when a listed boss (Yeti, Reindrake and others) spawns nearby. `/fpomni loadout save mf` stops it once you are wearing that setup |
| Progression guide | `/fpomni guide`. Open Your Skills, your storage and Accessory Bag first |
| Alerts | Full inventory; Cookie Buff or God Potion nearly over |

The guide is general SkyBlock advice (`assets/fpomni/data/guide.json`), not Fakepixel-specific.

## Extras
| Feature | How |
|---|---|
| Chat coordinate waypoints | Appear when someone posts `x: 1, y: 2, z: 3`. `/fpomni coords` sends yours to party, `coords all` to public chat, `coords clear` removes waypoints |
| Reminders | `/fpomni remind 30m check forge`, `remind list`, `remind clear` |
| Low health warning | Below 30% by default; needs the health text above the hotbar |
| Purse change and deaths | In the Session Info HUD |
| FPS Saver | Off by default. Turn it on in the menu under General; hides far mobs, players and name tags |

## Trackers, HUD and shortcuts (1.4)
| Feature | How |
|---|---|
| Skill XP per hour | HUD from the action bar (`+12 Mining (1,000/5,000)`); pauses after 60 s idle (setting). Format is `skill.xp` in `patterns.json` |
| Ping, FPS, arrows | One HUD; arrows count while you hold a bow, warns below a number you set |
| Command buttons, aliases, keys | Edit `config/fpomni/shortcuts.json` (created with examples), restart. Buttons show in your inventory |
| Copy tools | `/fpomni copy sidebar`, `tab`, `held`, `nametags` put the text on your clipboard, for fixing patterns |
| Wiki, mark player | `/fpomni wiki <text>` gives a clickable link; `/fpomni mark <name>` outlines a player, again to unmark |
| Trade request and rich purse alerts | In Inventory & Buff Alerts settings |

Resetting and sizing:
- `/fpomni reset session|skillxp|slayer|loot|seacreatures|arrows|all` clears a tracker.
- `/fpomni hud list`, `/fpomni hud reset [id]`, `/fpomni hud scale <id> <0.5-3>`; or `/fpomni hud` to drag, scroll to resize, right-click to reset.
- HUD Style in the menu sets one overall size and a background box for every HUD element.

## How to get an item
Type an item in Aetheria's inventory search bar (3+ letters) and a box on the right shows where to get it:
NPC shop and trade prices, mob drops, Kat upgrades, forge and whether it is craftable, with the NPC's island and
coordinates. `/fpomni howto <item>` prints the same plus a wiki link. Where the data has no answer (many pets),
add your own: `/fpomni howto add grandma wolf = Talk to Shaggy in Spider's Den` (saved in `config/fpomni/howto.json`,
`/fpomni howto remove <item>` deletes it). Shipped notes are in `assets/fpomni/data/howto.json`.
The data is Hypixel's, from NotEnoughUpdates-REPO, so Fakepixel may differ.

## When something does nothing on Fakepixel
The text formats here are Hypixel-style and have not been confirmed on Fakepixel.
1. `/fpomni record`, then do the thing (open the menu, join a party, finish a slayer).
2. `/fpomni record` again. The file is in `config/fpomni/dumps/`. Private messages are left
   out, but read it before sharing: party and public chat are in it.
3. Send that file, or fix it yourself: `/fpomni patterns` writes `config/fpomni/patterns.json`.
   Edit a regex, keeping its capture groups, and restart. Invalid ones are ignored.

## Limits that remain
- The server does not send other players' mana, inventories or Catacombs level. The announcer
  only knows what you have seen: gear held or worn nearby, a profile menu you opened, or
  `/fpomni party cata <name> <level>`. "not seen" does not mean they lack the item.
- Bestiary and sea creature ownership are inferred from position and timing, so a shared mob
  farm can credit a kill that was not yours.
- The Dojo guides have not been tried in the test itself.

## Phase 2 features
| Feature | How to use |
|---|---|
| Minion calculator | Open a minion; the panel appears beside it |
| Crafting tree | Ctrl+R while hovering an item, or `/fpomni craft <name>` |
| Accessory path | Open every Accessory Bag page, then `/fpomni acc` |
| Loadout reminder | Wear a setup, `/fpomni loadout save f7`, `/fpomni loadout island f7 catacombs` |
| Trade and chest value | Appears beside trade windows and dungeon reward chests |
| Loot split | `/fpomni split [2-5] [say]`, `/fpomni loot` |
| Radial wheel | Hold G, point, release. Edit `config/fpomni/wheel.json` |
| Prices | Learned from Bazaar and Auction screens; `/fpomni price <ID> <coins>` |

Open your sacks, ender chest pages and backpacks once so the crafting tree knows what you own.

### Estimates to check
- `assets/fpomni/data/minion_drops.json` and `npc_prices.json` are approximate and hand-written.
  Override drops in `config/fpomni/minion_drops.json`.
- The minion calculator handles the Compactor, Auto Smelter, Flint Shovel and fuel duration.
  It counts the Solar Panel at half and assumes the fuel was just added.
- A reward chest is added to session loot two seconds after you buy it, unless the server
  refuses with a message it recognises. `/fpomni loot clear` resets.

Data: `config/fpomni/config.json` and `config/fpomni/data/<ign>/<profile>/`.

## Layout
    build.gradle, gradle.properties, settings.gradle, gradlew
    .github/workflows/build.yml
    src/main/java/com/godmoder360/fpomni/mixins/     GuiPlayerTabOverlayAccessor, MixinGuiContainer
    src/main/kotlin/com/godmoder360/fpomni/
      FakepixelOmni.kt
      core/     EventBus, Bus, ForgeBridge, Module, ModuleManager, Events, Scheduler,
                SkyBlockState, Notifications, OmniCommand, Text
      config/   Setting, ConfigManager, ProfileStore, JsonStore
      hud/      HudManager, HudElement, HudLayout, Render, HudEditorScreen, SessionHudModule
      gui/      ClickGuiModule, ClickGuiScreen
      data/     ItemDatabase, GameData, PriceBook, Models, Numbers
      inventory/  ContainerWatcher, ItemReader, Storage, CraftingTree, MinionMath,
                  Accessories, Loadout and their modules
      social/   SplitMath, SplitModule, RadialMath, RadialModule
      extras/   Parsers, coordinate, reminder, health and performance modules
      advisor/  SetupRules, ActivityDetector, Guide, Buffs and their modules
      dungeons/ slayers/ mining/ fishing/ crimson/
      render/   WorldRender
    src/main/resources/   mcmod.info, mixins.fpomni.json, assets/fpomni/ (icons, sounds)

## Adding a feature
Make an `object` extending `Module`, declare options with `setting(...)`, subscribe in
`register()` with `on<Event> { }`, then `ModuleManager.add(it)` in `FakepixelOmni.init`.

## Bundled data
Items, recipes, Bestiary, HotM and sack data come from NotEnoughUpdates-REPO (MIT), downloaded
at build time at the commit in `gradle.properties`; its licence is included in the jar.
Sea creature names and catch messages are as listed in SkyHanni-REPO. Blessing values are from the
Hypixel SkyBlock Wiki.
It describes Hypixel, so values that differ on Fakepixel will need overrides.

## 1.6.0 additions

**Before you upload:** the GitHub repo contained six files that are not part of this mod and break the build (they redeclare `Activity`). Delete them on GitHub:
`advisor/AdvisorModule.kt`, `advisor/Progression.kt`, `advisor/Rules.kt`, `dungeons/BreakerRouter.kt`, `dungeons/NameScreen.kt`, `dungeons/WaypointExport.kt` (all under `src/main/kotlin/com/godmoder360/fpomni/`).

- **Low-End Mode** (`/fpomni lowend on|off|status`): lowers render distance, particles, clouds, fancy graphics, ambient occlusion and entity shadows; your old values are saved and restored by `off`. Optional FPS throttle while the window is unfocused.
- **Adaptive FPS Saver**: the existing FPS Saver shortens its distances while FPS is below your target.
- **Position & Clock HUD**: coordinates, facing, clock (24h/12h). Moveable and scalable like the other HUDs.
- **Death Marker** (`/fpomni death [clear]`): marks where you died for a few minutes.
- **Zoom**: hold C (rebindable in module settings).
