# Cantina tutorials and metal progression

The six cantina lessons replace the original private tutorial hub.

## Player behavior
At the Mos Eisley cantina, click a group label or any of its instructors to start a private lesson. The same routes are available through `/tutorial <type>`. The bare command lists the lessons. Completing a lesson or using `/tutorial leave` restores the player's location and inventory.

| Instructor | Command | Practice |
| --- | --- | --- |
| Rebel Pilot | `/tutorial vehicles` | Identify rhydonium fuel, deploy and fly an X-wing, then choose a planet in the practice chart |
| Din Djarin | `/tutorial saber` | Throw a saber, then browse lightsaber recipes |
| Beskar Mandalorians | `/tutorial clans` | View the map, then create, claim and disband a practice clan |
| Gamorrean, Quarren and Twi'lek guards | `/tutorial blaster` | Defeat three targets with a blaster |
| Jawas | `/tutorial shops` | Buy a component and sell salvage |
| Bossk and Boba Fett | `/tutorial survival` | Mine Agrinium, smelt the scrap and craft a pickaxe |

The Darksaber floats above Din’s Saber Training sign. The A280 floats above the Gamorrean group’s Blaster Training sign. Ochre froglights illuminate the tables and fixtures where the original cantina used light gray terracotta. To apply the lighting to an older copy of the Mos Eisley map, run this once from the server console.

```mcfunction
execute in minecraft:tatooine_review run minecraft:fill -16 68 8 17 70 49 minecraft:ochre_froglight replace minecraft:light_gray_terracotta strict
```

Each of the six lessons pays $500 on first completion. All three stages with the Rebel Pilot share one reward. Existing Combat rewards count toward Blaster. Saber has its own reward.

## Metal progression
Every existing themed ore drop is exactly one scrap, independent of Fortune. Existing tool and Silk Touch protections remain. All eleven metal scraps have a normal-furnace recipe producing one matching ingot. Nine-scrap crafting recipes and all sheet production recipes are removed. Every sheet ingredient becomes the corresponding ingot. The catalog no longer lists sheets; stable legacy sheet IDs resolve to ingots for queued rewards. `/recipes`, source descriptions and the handbook match the new process.

KOTH keeps its reward weights and quantities, replacing sheets with ingots. Beskar Rush selects ten spaced hosts from the previously verified mine. All ten nodes yield one scrap. Recovery still accepts previous 25-node journals, so upgrading cannot strand an old event's temporary terrain.

## Saved items and transaction boundaries
`MetalMaterials` converts old sheets one-for-one when inventories are loaded/opened or items are picked up, including nested shulker boxes and bundles. Old scrap presentation is refreshed to match the exact furnace recipes.

`scripts/migrate-metal-playerdata.py` performs the offline sweep. It uses canonical ingot ItemStack bytes exported by the native probe, handles inventory/ender storage, nested NBT, Paper byte-array inventory escrow and base64 saved items/auction receipts. Dry-run is the default. Applying requires the world's native session lock, per-file original backups, source-byte checks and atomic replacement. Unrelated fields, slots and stack counts are preserved. Backups and `.dat_old` files remain unchanged.

Completion is saved before payment. The credit ledger atomically saves each `(player, section)` receipt with its balance. Retry after an interrupted callback cannot pay twice. Legacy tutorial reward receipts are retained. Quitting or restarting during a private lesson restores the original inventory and location using the existing escrow.

## Verification
The dedicated native probe is `scripts/build-tutorial-hub-probe.sh` / `scripts/integration/TutorialHubProbe.java`. Run only in an isolated localhost:25590 runtime. It exercises real ore breaks, timed furnace smelting, native pickaxe crafting, actual blaster shots and saber contact, practice gray-Jawa menus, grouped entrances, full ModelEngine flight/cannons/landing, native Beskar mining, saved section payments and actual JVM recovery. It exports templates for the offline item migration.

The cantina-only fixture checks every group member and sign, cancellation while loading, restored inventories, and the flight-school route through the planetary chart.

The final reactor passes 342 Java tests (338 gameplay and four access); all 84 tooling checks pass. The full lesson walkthrough passes 605 assertions, actual JVM recovery passes 52, and the ten-node Beskar event passes 43. Tests cover all eleven furnace recipes, nested sheet migration, offline backup/locking/idempotence and deserialization of migrated Paper inventory bytes.

A prior live audit found 60 Agrinium sheets. The fresh stopped production sweep scanned 8 files and found 48 sheets in 1 file. Those sheets were converted one-for-one into canonical ingots, with original backups and unchanged hashes for the remaining player files. The development sweep found no sheets. Future migrations must re-read the stopped server's latest saves.

Development was stopped cleanly and fully backed up before deploying the final tested gameplay JAR and seven merged configurations. The stopped playerdata sweep scanned one file and found no sheets to convert. Normal startup loads 268 custom items and the tutorial without errors; all fourteen other binaries and the pinned resource pack remain unchanged. No probe plugin is installed on shared development.

## Shop playtest follow-up
The owner accepted the other sections and requested a centered stair approach plus a directional arrow farther inside the shop. The final route follows the owner’s five captured block coordinates: (-1, -17), (-17, -9), (-23, -9), (-23, -15), (-42, -15), using each block’s center. Each particle is placed 0.25 blocks above the highest collision surface near that walking level, resolving slabs, stair treads and carpets without selecting the building roof. Route segments follow the player’s nearest horizontal position, so missed waypoints or cutting corners cannot strand the trail behind them. A three-block particle arrow points inward at the endpoint and stays visible after entering, until selling completes. Both trail and arrow remain private.

Tutorial selling accepts any nearby public Batuu gray Jawa through the normal salvage tray. Previously a fixed shop rectangle rejected the buyer near the entrance even though normal trading worked; that rectangle is now used only for the interior instruction. Normal distance, entity identity and selling-step checks remain.

Verification of the initial follow-up: 342 Java tests and 342 focused native shop assertions passed, including sampled route clearance, the interior-only arrow packet check, observer privacy, all seven gray buyers and successful lesson sale. The final screenshot route passes 543 native checks: every sampled surface, eight exact stair/landing heights, actual rising particle packets, forward guidance after skipped waypoints, interior arrow privacy, all gray buyers and successful sale. The 342 Java tests also pass. The full tutorial was already owner-accepted apart from these shop refinements.

The follow-up is deployed to development after a full stopped-runtime backup. Startup is healthy with the exact tested JAR and one merged tutorial configuration. Other binaries, pack and production are unchanged. Next action: client-check the revised Shops lesson.

## Production activation
PR #51 (`d328e85`) is active on production after a completed stopped full backup, exact CI artifact/pack verification and the fresh sheet conversion. All 128 managed hashes and gameplay startup markers verify. Massiff health 30 and E-11 base damage 2.0 were promoted in the same release. Next action: client-play the final Shops route on production.
