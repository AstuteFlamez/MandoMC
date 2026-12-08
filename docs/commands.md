# Commands and travel

Public planetary travel now uses [the ship’s Hyperdrive menu](features/vehicle-hyperspace.md). Former warp, spawn, home, back and teleport-request commands have retired. Staff moderation teleports remain available.


## C0-M5 and Discord account linking

Join https://discord.gg/bruuZCG5Pk. Right-click the silver C0-M5 droid near M4-ND on Tatooine, or run `/discord` in Minecraft to get a
private code, then use `/link code:<code>` in the MandoMC Discord server. The code
has eight characters and expires after ten minutes. Click the code to copy it, or Copy command to copy the full `/link` command. The Discord-blue join link opens the invite. Keep your code private. `/link` without a code checks your link.
If linking reports that it is unavailable, contact staff; this optional feature
does not affect travel, credits or ordinary gameplay.

Linked accounts can synchronize explicitly configured Minecraft ranks and Discord
roles in both directions. Only staff-approved mappings participate. Discord also
offers `/players`, `/baltop`, and private support tickets through `/ticket` or the
ticket panel. Linking rewards 5,000 credits once on production after your Minecraft account has joined there. Rewards survive retries and restarts without repeating; balances remain owned by the native economy. Discord `/players` and `/baltop` offer a server option and default to production. See [Discord linking](features/discord-linking.md).

## Administration and vehicle travel
Essentials and Multiverse are replaced by MandoMC. See [native utilities](features/native-utilities.md) for syntax, limits, permissions and migration.

| Commands | Access | Behavior |
| --- | --- | --- |
| `/flyspeed`, `/fly`, `/speed` | Operator | Flight and movement speed |
| `/gm`, `/gm0`–`/gm3`, `/gms`, `/gmc`, `/gma`, `/gmsp` | Operator | All four game modes |
| `/heal`, `/feed`, `/god`, `/vanish` | Operator | Health, hunger and moderation |
| `/invsee`, `/enderchest` (`/ec`) | Operator | Live online inventory inspection/editing |
| `/time`, `/weather` | Operator | World time/weather; weather locks remain |
| `/tp`, `/tppos`, `/tphere`, `/tpall`, `/mvtp` | Operator | Immediate direct teleports; normal combat/cancellation still apply |
| `/vehicle menu` | Seated pilot | Open ship navigation and see fuel |
| `/vehiclefuel <owner> <fill/add/set> [units]` | Operator | Set or add rhydonium to a deployed vehicle |
| `/c home`, `/c setlanding` | Member, leader | Inspect clan home or designate a nearby landing zone |

Operator nodes use `mandomc.admin.<command>` (`gamemode` for all mode aliases); targeting others needs `mandomc.admin.others`. Staff direct teleports apply the normal combat and cancellation checks.

`/vehicle recall` returns your deployed vehicle to your inventory; `/recallvehicle` and `/vrecall` are shortcuts. The vehicle must be landed, stationary, empty and out of combat. The vehicle retains its health and rhydonium.

## Command catalogue
| Command | Permission | Destination/behavior | Status |
| --- | --- | --- | --- |
| `/event` | `mandomc.event` | Current/next event and selection chances; alias `/events` | Implemented |
| `/event start koth`, `stop`, `forceend`, `next koth`, `reroll`, `status`, `list`, `reload`, `enable koth`, `disable koth` | `mandomc.event.admin` (op) | Manage shared event lifecycle; reload/enable/disable only while idle | Implemented |
| `/databank [item]` | `mandomc.recipes` | Browse item sources and recipes. Use `/db` as a shortcut. `/wiki`, `/recipes` and `/recipe` also work. | Implemented |
| `/tutorial <type>` | `mandomc.arrival` | Start survival, clans, blaster, saber, shops or vehicles. The bare command lists clickable lessons. | Implemented |
| `/tutorial leave` | `mandomc.arrival` | Cancel entry or leave practice and restore your inventory and location. | Implemented |
| `/mandomc give [player] [item]` | `mandomc.items.give` (op) | Give custom items or open recipient browser | Implemented |
| `/mandomc items reload` | `mandomc.items.reload` (op) | Validate and atomically reload item catalog | Implemented |
| `/mandomc` | `mandomc.admin.status` | Validate arrivals/status | Operator diagnostic |

SurvivalWorld is the MandoMC world alias for the existing dev_world dimension. No terrain was regenerated or renamed on disk. SpawnWorld remains the recovered outpost. Commands resolve exact arrivals from MandoMC worlds.yml through ArrivalDestinations, preserving one coordinate authority.

## Add a command
1. Declare its name, usage, description and permission in `plugin.yml`. Give player-facing features their own permission; only Creative skips the public countdown.
2. Register it in its feature's command class. `ArrivalCommands` is the first example. `bind` handles no-argument commands and returns usage for unexpected arguments. For a command with arguments/subcommands, use a dedicated CommandExecutor/TabCompleter in that feature, rather than extending a central command-name switch.
3. Keep parsing and permission decisions in the command handler. Put behavior in an injected feature service; do not put more gameplay logic into bootstrap.
4. For teleporting, pass the shared `TeleportService` a player and a destination supplier. The supplier must validate world, location and route policy, and is called at request and completion. A future home route must recheck membership/claim ownership at both points. Never start another warmup scheduler inside a command, GUI, terminal or tutorial.
5. Add meaningful route/failure tests, document its permission and update this catalogue. Command aliases must resolve to the same service. Check command ownership in Paper when vendors register similar names.

## Teleport contract
`TeleportService` owns one request per player across all routes and one main-thread tick task for all requests and arrival effects. Duplicate requests are refused without resetting the current timer. Disabled plugins cancel tasks and clear active titles; no requests survive restart.

Creative travellers teleport immediately after normal validation and consent; switching into Creative during a pending trip completes it on the next tick. Other modes use a three-second countdown (60 server ticks). At request, display 3; after one second, 2; then 1; teleport after the full delay. Tick lag can lengthen wall-clock duration, never shorten the required stationary period. Camera yaw and pitch are ignored. Walking, jumping, falling, knockback or accumulated position change beyond 0.001 blocks cancels, with a message explicitly saying the player moved. Damage, external teleport, death, logout, mounting, passengers and combat also stop/refuse travel. Position is compared against the original position, so tiny incremental movements cannot evade cancellation.

The destination is validated again before teleporting. An unsafe/missing destination or a cancelled Bukkit teleport never produces success titles or arrival effects. Successful arrival shows a short aqua title, a teleport sound and a bounded double-helix END_ROD spiral (two particles per tick; 30 ticks by default). The spiral stops if the player leaves, dies, changes worlds or moves far away. Countdown sounds are private; arrival sound/particles are visible nearby.

Configuration: `travel/teleport.yml` owns schema version, warmup seconds (1..30), effect toggle, volume (0..2), namespaced sound keys and spiral duration (1..100 ticks). `language/messages.yml` owns MiniMessage titles, subtitles and cancellation text; `<seconds>` is an unparsed placeholder. Bundled message defaults fill new keys without overwriting operator translations. Restart after changes. The former `arrival.warmup-seconds` key is removed/ignored; there is only one timer source now. A sanitized deployable example is in `server/config/common/mandomc/travel/teleport.yml`.

## Combat boundary
CombatService owns one 15-second mob/PvP tag shared by travel, sidebar and logout death. Uncancelled positive-damage attributed hits refresh it for involved players, including WeaponMechanics E-11. The sidebar counts down with one decimal. Environmental damage cancels travel without tagging. External voluntary Bukkit teleports are also denied while tagged. Tagged logout causes death and full carried-item drops; clean server shutdowns are exempt. `travel/teleport.yml` no longer owns `combat-block-seconds`; delete that old key and use `combat/combat.yml:tag-seconds`. Future damage paths that bypass Bukkit events must integrate with CombatService. See [combat basics](features/combat-basics.md).

## Tutorial direction — deferred

## Design references
PirateCraft documents movement during the stationary period as a way to cancel teleports: https://wiki.piratemc.com/Commands . EssentialsSMP documents warmups for spawn and movement cancellation: https://wiki.chunklabs.net/essentials-smp/mechanics/teleportation.html . These are published precedents, not claims that their current visuals were tested. The colored countdown, sound progression and spiral are MandoMC's chosen presentation.

## Custom item administration
`/mmc` aliases `/mandomc`. `/mmc give` opens the category browser for yourself; `/mmc give <player>` opens it for an online recipient. `/mmc give <item>` gives yourself one; `/mmc give <player> <item>` gives that player one and works from console. With one argument, a registered item ID takes precedence over a matching player name. Vanilla `/give` is unchanged.

The browser has All items and category pages, 45 entries per page, previous/next/back controls and a visible recipient. Click gives one; shift-click gives the item's actual maximum stack (one for robes, 64 for plasma cells). Inventory capacity is checked before delivery; insufficient space refuses the whole grant. Permissions and recipient availability are rechecked on every click. Menu previews never become granted items.

Root subcommands register a handler, permission and completer with `RootCommand`; feature code owns behavior. Add ordinary custom items in `plugins/MandoMC/items/definitions/*.yml`, then `/mmc items reload`. Invalid reloads preserve the previous catalog; successful reloads close old browsers. Vendor items are explicitly listed in `items/catalog.yml`, generated by their vendor API. See [Desert Robes](features/desert-robes.md).

Vader's first saber is available as `/mmc give vader` (same give permission), or under Weapons. Main-hand left click attacks, right click blocks/reflects, sneak + left click throws. See [Vader's Lightsaber](features/vader-lightsaber.md).

Left-click fires the selected blaster. Right-click aims. A main-hand blaster takes priority over an offhand blaster. A280 fires three-shot bursts. EE-3 defaults to burst and can switch to single fire. Press the drop key (default Q) to vent. During overheat, press on blue for instant cooling or on gold for three seconds of heat-free fire. See the [heat guide](features/blaster-heat.md).

Cycler rifle: `/mmc give cycler_rifle`, also in Weapons. Mob definitions: `TuskenRaiderSniper`, `TuskenRaiderMelee`, `Bantha`, `Dewback`, `Massiff`; use MythicMobs administrator commands for isolated model/combat checks. Natural spawns are limited to selected sandy SurvivalWorld biomes. Drops are not implemented yet.

## Planetary events

Use `/events` for the current and upcoming events. Pilots can fly to Tatooine for Jabba’s Palace or Mandalore for Beskar Rush. Hoth KOTH is disabled for this release. Staff can use `/event reload` to validate event settings while the scheduler is idle.

## Identity and credits
- `/sb` or `/scoreboard`: toggle the full sidebar for this session (`mandomc.hud`).
- `/balance [player]`, `/bal`, `/money`: view credits (`mandomc.credits.balance`).
- `/pay <player|UUID> <amount>`: transfer credits (`mandomc.credits.pay`).
- `/balancetop`, `/baltop`: ten largest balances (`mandomc.credits.top`).
- `/credits give|take|set <player|UUID> <amount>`: operator/MandoStudios balance adjustment (`mandomc.credits.admin`).
- `/mmc rank list|get <player|UUID>|set|add|remove <player|UUID> <rank>`: operator/MandoStudios rank management (`mandomc.ranks.manage`).

Rank IDs: `mandostudios`, `mod`, `builder`, `creator`, `mandalore`, `marshal`, `warrior`, `default`. UUIDs support offline changes; names must already be known to the server. Monetary values use at most two decimals, with no self-payment or overdrafts. Fresh credit balances are zero.

Native auction house: `/ah` (`/auctionhouse`, `/auction`) browses player listings; `/ah sell <price> [amount]` lists the held quantity for a total stack price; `/ah selling` manages your listings; `/ah collect` reclaims items; `/ah search <name>` filters item or seller names. Price/newest sorting is in the menu. Normal players have `mandomc.auction`; Creative, Spectator and combat-tagged actions are denied. Eight listings, 48 hours, no fees/tax, permanent claims. No new plugin or currency.

Quantity update: `/mmc give <item> [quantity]` and `/mmc give <player> <item> [quantity]` accept a trailing whole number from 1 to 2304. Default remains one. Console uses the target form. Factory-generated items split into valid stacks; insufficient storage refuses the whole grant. Existing permission/browser behavior remains.

## Native clan map
`/c map` displays a north-up chunk grid. Orange marks safezone, dark red marks warzone, gray marks wilderness and the yellow `+` marks your chunk. Claims appear green for your clan, light red for other clans and blue for an ally. Hover for the owner, chunk coordinates and block bounds. The map reads the same territory and claim rules as entry titles and loads no terrain.

## Native clans and KOTH crate

`/c` (`/clan`, `/cl`) opens your roster and clan information. `/c info <clan>` opens another clan’s roster and land count. `/c help` lists management commands. Clan names use 3–16 letters, digits or underscores. Both leaders run `/c ally <clan>` within five minutes when the two rosters have exactly four players between them. An allied pair shares four member slots. Either leader can use `/c unally <clan>` to end the alliance.

`/crates preview imperial`, `/crates keys`, `/crates open imperial` and `/crates claim` use the shared crate engine. [Native clans](features/native-clans.md)

`/setcrate camtono` or `/setcrate imperial` starts administrator placement. Aim at solid ground, right-click to place, or left-click to exit. Imperial needs two adjacent supported blocks. Left-click a placed crate to preview its rewards. Right-click to spend a matching key and open it. [Modeled crates](features/crate-models.md)

## Private messages

Send a private message to an online player with `/msg <player> <message>`. Use `/reply <message>` or `/r <message>` to reach the last player you exchanged a private message with.

## Staff mode

`/staff [on|off]` (alias `/staffmode`) switches between the saved survival inventory and an empty Creative staff inventory. `/gms` and other gamemode changes keep staff mode active; use `/staff off` to restore the saved inventory, location and player state. After a normal server restart, you return in staff mode with your staff inventory, location and game mode. Logging out while the server is running ends staff mode. Staff mode can use crafting tables, anvils, enchanting tables and other temporary workstations. Accessible shared storage opens for inspection. Staff permissions require active staff mode; ordinary permissions apply while off. `/parkour checkpoint <1-4>` is a staff-mode-only Ilum testing shortcut. Console `staff revokeop <online-player>` revokes an imported vanilla operator entitlement; native rank membership is separate. See [development playtest fixes](features/dev-playtest-fixes.md) for recovery and acceptance checks.

### M4-ND and recipe search
`/ask [question]` opens M4-ND's private question dialog or asks a question directly. M4-ND explains verified MandoMC gameplay, discusses Star Wars lore and relevant Minecraft mechanics, and offers friendly droid conversation. Unrelated factual questions receive a brief redirect; mixed questions retain their supported part. AI replies have a daily/cooldown allowance; greetings, written gameplay guidance and direct own-balance/current-event answers remain available without AI quota. Right-click M4-ND on Tatooine for the same interface. `/recipes` includes native text search and an ingredient-use toggle; Back preserves the search.

Admin enchanting: `/enchant <enchantment> <level> [player]` edits the held compatible item or enchanted book. Short names resolve custom enchants first, so `/enchant recovery 5` and `/enchant endurance 5` work alongside `/enchant sharpness 5`; namespaced IDs are accepted. Requires `mandomc.admin.enchant` (operator by default), and targeting another player also requires `mandomc.admin.others`. Levels 1–255 may exceed survival caps; 0 removes an enchantment. Endurance remains bounded so charge costs cannot become zero or negative. Jetpack remains I–II because its flight ability implements two tiers. Fishing enchants remain unavailable. `/minecraft:enchant` retains the vanilla command.

## Tactical Guide

Use `/tacticalguide` or `/tg` to browse mob discoveries by planet and group. Right-click a mob or encounter it in combat to reveal its entry. Undiscovered entries show where to look.

Click the **Twi'lek Guard** card to track all seven color variants. Each color unlocks on encounter. Finding all seven unlocks the main guard entry and its loot information.
