# FakepixelOmni 1.6.0 test checklist

Mark each line `[x]` if it works. If not, leave it empty and write what happened after it.
Send this file back with `config/fpomni/export/waypoints.json`.

## Start
- [ ] Game starts with the new jar
- [ ] Right Shift and `/fpomni` open the menu
- [ ] `/fpomni hud` moves HUD elements and positions stay after restart
- [ ] `/fpomni test` shows an alert with sound
- [ ] `/fpomni debug` shows the right area
- [ ] Features can be switched off and on

## Waypoints (new)
- [ ] B marks and unmarks a block in a dungeon room
- [ ] Sneak + B opens chat, and the typed name shows above the block
- [ ] `/fpomni dbw name <name>` renames the block you look at
- [ ] N on a start block, then N on an end block, draws a line
- [ ] `/fpomni dbw path name <name>` shows the name at the start
- [ ] Same room in another run: blocks and path are in the right place (also when rotated)
- [ ] `/fpomni dbw record` marks blocks broken with the Dungeonbreaker
- [ ] `/fpomni dbw export` writes the file

## Setup reminder (new)
- [ ] Mining stone in Squash armor with Flying Fish pet warns (your report)
- [ ] Mining with a mining setup stays quiet
- [ ] Farming with mining armor or pet warns
- [ ] Fishing with the wrong pet warns
- [ ] Chopping logs and fighting mobs do not warn when the setup is right
- [ ] `/fpomni loadout save mining` then mining in something else warns
- Pet names or armor that warn wrongly, or should warn and do not:

## Magic find reminder (new)
- [ ] A Yeti (or another listed boss) shows the reminder
- [ ] No reminder after `/fpomni loadout save mf` while wearing that setup
- Other bosses to add:

## Guide and alerts (new)
- [ ] Open Your Skills, then `/fpomni guide` shows your levels
- [ ] Purse is shown correctly
- [ ] Next steps make sense for what you own
- [ ] Next accessories are listed after opening the Accessory Bag
- [ ] Full inventory warns once
- [ ] Booster Cookie / God Potion warning (only when under 60 minutes)
- Advice that is wrong for Fakepixel:

## Extras (new in 1.3)
- [ ] A chat message with `x: .. y: .. z: ..` shows a green waypoint
- [ ] `/fpomni coords` sends your position to party chat
- [ ] `/fpomni remind 1m test` fires after a minute
- [ ] Low health warning appears under 30%
- [ ] Session Info shows purse change and deaths
- [ ] FPS Saver on: far mobs and name tags disappear, near ones stay
- FPS before and after turning FPS Saver on:

## Trackers, HUD and shortcuts (new in 1.4)
- [ ] Mining or farming shows Skill XP per hour, and it is roughly right
- [ ] `/fpomni reset skillxp` clears it; `/fpomni reset all` clears every tracker
- [ ] HUD Style overall size and background change every HUD element
- [ ] `/fpomni hud scale session 1.5` and `/fpomni hud reset` work
- [ ] Ping and FPS show; arrows show while holding a bow, and warn when low
- [ ] Inventory shows the command buttons and clicking one runs its command
- [ ] An alias from shortcuts.json works as `/name`; a key entry runs its command
- [ ] `/fpomni copy sidebar` and `/fpomni copy nametags` fill the clipboard
- [ ] `/fpomni wiki test` gives a clickable link; `/fpomni mark <name>` outlines that player
- [ ] Trade request alert appears
- Skill XP text on the action bar looks like:

## How to get (new in 1.5)
- [ ] Search "grandma wolf" in Aetheria's search bar: a box on the right shows the Shaggy note
- [ ] Search an item sold by an NPC (e.g. "small andesite chunk"): shows the NPC, island and price
- [ ] Search a mob drop (e.g. "goblin egg"): shows the mob
- [ ] `/fpomni howto yeti rod` prints lines and a clickable wiki link
- [ ] `/fpomni howto add <item> = <text>` then search again shows your note
- Items that show nothing useful (send me the names):

## Inventory and island
- [ ] `/fpomni loadout island <name> <area>` warns on arriving there
- [ ] Minion calculator panel
- [ ] Ctrl+R and `/fpomni craft <name>`
- [ ] `/fpomni acc`
- [ ] Chest search from Aetheria's search bar
- [ ] `/fpomni find <text>`

## Social
- [ ] Trade and reward chest value panel
- [ ] `/fpomni split`, `/fpomni loot`
- [ ] Hold G for the wheel

## Dungeons
- [ ] Party Finder colours
- [ ] Join announcer
- [ ] Party HUD
- [ ] Blessings
- [ ] Buff bars

## Other
- [ ] Slayer ETA and drops
- [ ] Bestiary counts
- [ ] Forge timers, HotM, Nucleus checklist
- [ ] Sea creature counter
- [ ] Crimson quests, Kuudra, Dojo guides
- [ ] FPS feels the same as without the mod

## 1.6.0
- [ ] `/fpomni lowend on` lowers settings; `/fpomni lowend off` restores them exactly
- [ ] Tab out with Low-End slow mode on: FPS drops; tab back in: normal FPS returns
- [ ] Position & Clock HUD shows and can be moved with `/fpomni hud`
- [ ] Facing matches F3 (south/west/north/east)
- [ ] Die in game: red marker appears, disappears after the timer or when you get close
- [ ] Hold C zooms, releasing returns your normal FOV
- [ ] FPS Saver adaptive: distances shrink only when FPS is under target
