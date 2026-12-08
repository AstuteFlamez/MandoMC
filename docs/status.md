# Resume here

## Paper 26.3 production cutover (2026-12-08)

The production promotion includes dev Tatooine and an all-player gameplay reset. The stopped production archive was extracted on PebbleHost and verified across 15 world and plugin directories. A separate 7.41 GB manual server backup completed. The replacement terrain carries 98,901 verified wilderness originals.

The merged release passed its server checks. A full-size rehearsal then found a 25-second main-thread pause while publishing the prepared chunk set. The startup change retains an immutable terrain lookup using a hash table with buckets. Verify the full-map startup and the exact release marker when activating production.

## Paper 26.3 production candidate (2026-12-08)

The candidate integrates the local dev branch with the production history, the running crate and clan changes, the blaster gauntlet artwork, and the four Tatooine biome definitions. Its 565 gameplay classes match the running dev instructions. All 2,315 resource-pack entries match dev after decoding PNGs and comparing JSON values.

The build passed 472 Java tests. The tooling suite ran 132 tests with seven environment skips. A private Paper 26.3 build 262 rehearsal using dev Tatooine and a copy of production Naboo passed access, arrival, clans, crates, voting, and M4-ND startup at `3ea37bfa2cef`. The guide loaded 493 approved sources. Production still serves 26.1.2. The four verified 26.3 runtime binaries are in private inactive staging on PebbleHost.

Production's Tatooine has air beneath the candidate's cantina spawn and sandstone at its spaceport arrival. The next step is to settle the Tatooine migration and public source publication before activating the upgrade.

## Saber Workbench hologram on local dev (2026-12-08)

The fitting and design screens use hand-drawn 128×128 art with translucent bands behind the labels. The design screen displays larger saber previews. All 78 preview models clear the labels and navigation row.

Local `dev` integrated the change at `ae2b106d3059` and passed 471 Java tests and the resource-pack build. The workbench classes match the candidate that passed 90 Paper checks and rendered in a connected Minecraft 26.3 client. The local server restarted, served verified pack `22a348ae5ca0`, and resumed Jabba’s Palace. GitHub `dev` still targets 26.1.2 and lacks the in-world workbench. Next action is to test the hologram on the running local server.

## Mob faction combat on local dev (2026-12-01)

Tuskens and massiffs, Hutt guards and the Rancor, bounty hunters, and Beskar Breakout's Mandalorian defenders attack nearby rivals. Boba Fett and Bossk fight on the Hutts' side. Jawa traders and passive wildlife stay neutral. [Mob faction combat](features/mob-faction-combat.md)

All 471 Java tests passed, and the tooling suite ran 130 checks with seven environment skips. Two Paper 26.3 rehearsals each passed 32 assertions, with unprompted damage from all 12 combat mob types and peaceful coexistence for the allied and neutral mobs. Local dev loaded build `17f465e4db0a` and resumed Jabba's Palace with Beskar Breakout queued. Next, observe a patrol crossing paths with another faction in regular play.

## Seven-color Twi’lek discovery on local dev (2026-12-01)

Mint is back in the guard spawn pool at equal odds with the six recolors. The Twi’lek Guard card opens a seven-color checklist even while locked. Each first encounter shows “Found [color] Twilek Guard” in that color. The seventh unlocks the main portrait, loot info, and guide progress credit.

Build `990497e50208` passed all 471 Java tests. A Paper 26.3 rehearsal passed 569 spawn, renderer, announcement, and unlock checks plus 33 after restart. Local dev loaded the tested build, served pack `38ae14667cff`, and resumed Jabba’s Palace. Next, encounter Mint and check its announcement from a connected client. [Tactical Guide](features/tactical-guide.md)

## Twi’lek guard colors on local dev (2026-12-01)

Twi’lek Guards in Mesa Outliers and Jabba’s Palace roll one of six approved palettes and save their look with the entity. Click the discovered Twi’lek Guard in `/tg` to see all six portraits in one gallery. Each palette shares the same discovery. [Tactical Guide](features/tactical-guide.md)

Build `35fa420b1884` passed all 471 Java tests and the tooling suite. A Paper 26.3 rehearsal passed 405 spawn, renderer, and guide checks plus 16 after a restart. Minecraft’s model baker verified all six portrait bounds and the 24 world-model aliases. Local dev serves pack `38ae14667cff` and resumed Jabba’s Palace. Next, open the Twi’lek Guard gallery from a connected client.

## Tactical Guide lore badges on local dev (2026-12-01)

The first tooltip line in `/tg` uses the legacy badge frame and lettering for Mob and Biome. Boss-tier entries display a single Mob badge. The full build passed 471 Java tests, the Minecraft 26.3 font loader accepted both glyphs, and the lore check confirmed the single Mob badge. Local dev restarted, served the verified pack `24dfaeab2974`, and answered both Tactical Guide command aliases. Next action is to hover a mob and a biome in a connected client.

## Camtono and Imperial crate placement and openings

Administrators can place the Camtono and Imperial crates with `/setcrate camtono` or `/setcrate imperial`. The private placement preview uses the oversized-block controls and checks the full footprint. Players can preview by left-clicking and open by right-clicking. The physical crate shakes, displays the reward roulette, opens its flaps or lid, and sends the visual prize to the recipient before closing. Voting and King of the Hill award physical Camtono and Imperial Crate Keys. Both modeled crates require a matching item in the player’s inventory. Existing virtual balances convert to items on join or through `/crates claim` as space allows.

The five roulette icons now face the opener in a spaced row. Paper 26.3 passed 55 play assertions and eight restart assertions, including spacing from the front and side and the winner settling at the center. Local dev restarted and verified the scoped build `8bcdc443c067`. Next action is to inspect both roulettes in the connected Minecraft client.

## Camtono and Imperial crate artwork (2026-12-01)

Reworked both 32× texture atlases in three passes for prop markings, material shading and wear, and pixel cleanup. The Camtono uses matte ivory and graphite markings. The Imperial crate uses orange latches and end braces, black vents, and a central warning panel. The Camtono fits within one block and the Imperial spans two blocks. See [crate models](features/crate-models.md).

The diagonal touch-up cleaned up the Camtono stencils, Imperial X-braces, and hazard stripes. The Imperial stripe panel has directional shading, and the lid has a single offset service cover and restrained rail wear. The artwork pack built and Minecraft 26.3 baked all 120 closed-model faces. The geometry pass passed 471 Java tests.

## Staff mode across server restarts (2026-12-01)

Staff who are online during a server restart resume staff mode with their current gear, location and game mode. `/staff off` returns them to their original Survival inventory and location. An ordinary logout ends staff mode.

All 471 Java tests passed. A disposable Paper 26.3 server verified a clean stop and Paper’s `/restart` command, including the player's world, position, facing, inventory, armor, offhand, held slot and permissions. The rehearsal also covered normal logout and recovery from a blocked logout. Local dev is running the tested staff classes from `92fd7d122d4c` with Jabba’s Palace active and Beskar Breakout queued. Next, confirm the experience with a connected client during a planned restart.

## Sabine’s TIE wing joints and paint seams (2026-12-01)

The black slivers on the inward wing hubs now match the gunmetal around them. The original paint bands and checkerboard meet at the cockpit and pylon seams. The raised-panel rims meet the existing markings.

Minecraft 26.3 baked 1,198 faces for review. Regression checks cover all 12 cockpit edges, four pylon seams, and the inward wing hubs. All 471 Java tests passed on the tested build, and the tooling suite ran 130 checks with seven environment skips. Local dev serves verified pack `c4db42aeffe0`. Next action is to view both wing joints and the cockpit corners on a deployed TIE.

## Lightsabers icon in the Databank (2026-12-01)

An ignited blue lightsaber marks the Lightsabers category in `/databank`. The build passed 467 plugin tests and four access tests. Paper 26.3 passed 31 checks on the scoped dev JAR and configuration, including the category's model. Local dev restarted, served verified pack `56ed680e0b07`, and resumed Jabba's Palace with Beskar Breakout queued. Next action is to open `/db` from a connected client.

## X-wing and TIE fighter venting on local dev (2026-12-01)

X-wings fire four proton torpedoes per volley and overheat after two successive volleys. TIE fighters fire twin green bolts and overheat after 18 consecutive volleys. Both fire without inventory ammo. The drop key starts a 10-second manual vent, and full overheat recovery takes 15 seconds. [Vehicle firing and cooling](features/vehicles-and-explosions.md)

All 471 Java tests passed, and the tooling suite ran 129 checks. The exact staged Paper 26.3 build passed 48 gameplay checks on both starfighters. Local dev restarted on `2131d7abc82a`, serves verified pack `6c45dfccb381` and restored Jabba’s Palace with Beskar Breakout queued. Next action is to playtest both fighters from a connected client.

## Black Kyber hint text (2026-12-01)

The fitting hint renders the word “black” in pure black (`#000000`). All 467 Java tests and 84 staged Paper checks passed. Local dev loaded `6583c547e3cd` and kept Jabba’s Palace active with Beskar Breakout queued. Next action is to inspect the hint from a connected client with a Single Hilt fitted.

## Kyber hint colors and the green Shoto name (2026-12-01)

Each color name in the fitting hint uses its kyber color. The green Ahsoka Shoto uses green text in the catalog and both states of the design picker. Existing Shotos with the old default name refresh automatically.

All 467 Java tests and 84 staged Paper checks passed. Local dev loaded `bcb477b505a2`, served pack `6c45dfccb381` and restored Jabba’s Palace with Beskar Breakout queued. Next action is to check the new text colors from a connected client while fitting a hilt and browsing designs.

## Sabine’s TIE rear engine frame (2026-12-01)

The rust-red livery wraps around the raised rear engine panel, including its underside and side strips. Minecraft 26.3 baked 1,198 faces for the before-and-after review. The four strips account for all 384 changed texels. All 467 Java tests passed, and the tooling suite ran 129 checks with seven environment skips.

Local dev restarted and serves verified pack `6c45dfccb381`. Next action is to inspect the rear engine panel from below on a deployed TIE.

## Two-part saber assembly and preview clearance (2026-12-01)

Assemble a saber from one fitted hilt and compatible kyber. The recipe guide and M4-ND instructions list the same inputs. Saber models and their labels face the front in separate rows.

All 467 Java tests and 75 staged Paper checks passed. The authored bounds of all 78 preview models leave at least half a block of vertical clearance below the labels. Local dev loaded `6d594f6986a6` with pack `e7041348ae9a` and kept Jabba’s Palace active. Next action is to verify the layout from a connected client when the commissioned bench model arrives.

## Sabine Wren TIE Fighter (2026-12-01)

The TIE Fighter’s skin picker includes Sabine Wren’s livery from *Rebels*. The inner wing panels are orange and yellow, the pylons have checkerboards, and a gold starbird sits under the cockpit. The painted TIE keeps its skin as a packed item and shows `[Selected Skin] Sabine Wren`. [Vehicle skins](features/vehicle-skins.md)

Paper 26.3 passed 114 checks across two boots, including changing the TIE’s skin in Vehicle controls, packing it, redeploying it and restoring it after restart. Minecraft 26.3 baked 1,198 stock and painted faces for review and resolved 30 display contexts across all six alternate skins. All 467 Java tests passed, and the tooling suite ran 129 checks with seven environment skips.

Local dev restarted and serves verified pack `e7041348ae9a`. Beskar Breakout is active with Jabba’s Palace queued. Next action is to equip Sabine Wren in Vehicle controls and inspect the painted wing panels in flight.

## Saber Workbench hologram spacing and refunds (2026-12-01)

The holograms face the front in spaced rows with transparent backgrounds and shadowed text. Staff Mode returns parts directly to its temporary inventory. Parts waiting for Survival storage stay with that inventory.

All 467 Java tests and 76 checks on the staged Paper build passed. Local dev loaded workbench build `f70d2399501e`, served the active pack `cc096776d248` and kept Beskar Breakout queued. Next action is to check the hologram placement from the front of the commissioned workbench model when it arrives.

## Inventory cursor synchronization (2026-12-01)

Rapidly picking up and placing an item could leave a fake stack on the cursor when the pickup packet arrived after the client had predicted placement. After processing clicks and drags, MandoMC now sends the settled server cursor once per tick for each player who interacted.

The regression reproduced on the previous Paper 26.3 development JAR. The patched JAR passed the same delayed-packet scenario in the player inventory with stone and across a chest view with Bantha Hide. Both moves preserved the count and item metadata. All 467 Java tests passed. Local dev restarted on the verified patched JAR. Next action is to reconnect and try moving a stack between slots.

## U-wing component textures on local dev (2026-12-01)

The U-wing Cockpit and U-wing Wing crafting items now show hand-drawn 32×32 icons in factory ivory and blue. The pack build and nine pack-model tests passed. Minecraft 26.3 decoded both textures and baked the generated item models. Local dev restarted and served verified pack `cc096776d248`, which changes two item wrappers and adds their models and textures. Next action is to check both components in an open Minecraft inventory.

## Carson Teva X-wing skin (2026-12-01)

The X-wing picker now has four previews in one centered row. Carson Teva's New Republic patrol livery gives the stock X-wing pale gray armor, dark burgundy bands and ochre markings. The packed item also shows the paint and `[Selected Skin] Carson Teva`. [Vehicle skins](features/vehicle-skins.md)

Paper 26.3 passed 101 checks across two runs. The tests switched between the three alternate X-wing skins while piloted, verified the packed item, redeployed it and restored Carson Teva after restart. Minecraft 26.3 baked 2,052 faces and verified the GUI and held transforms for all five alternate skins. All 467 Java tests passed, and the tooling suite ran 128 checks with seven environment skips.

Local dev restarted and serves verified pack `e4cfe81559cc`. Beskar Breakout resumed with Jabba's Palace queued. Next action is to equip Carson Teva in Vehicle controls and inspect the packed item.

## Hologram Saber Workbench on local dev (2026-12-01)

Players click the bench or hologram to fit and swap parts, browse three saber designs per page, then assemble or apply a style. Two supported blocks form one new workbench. A full inventory keeps draft refunds in player data until space opens. [Saber customization](features/saber-customization.md)

The combined build passed 467 Java tests and the tooling suite ran 128 checks with seven skips. The exact staged Paper build passed 49 checks, including real client packet handlers, two-block placement and break, refunds, crystal tinting and metadata-preserving restyles. Local dev loaded build `9ef5ef96f7e2` and served pack `845c420480f1`. Next action is to install the commissioned bench model and verify the mount and hologram offsets from a connected client.

## Hilt socket art and planned hologram workbench (2026-12-01)

The crossguard arms now sit behind the center shaft and the orange accent is removed. Each hilt has the same empty crystal recess and shares a tintable fitted-crystal overlay. The pack builds, the tooling suite ran 128 checks with seven environment skips, and Minecraft 26.3 decoded and exercised the empty and tintable variants for all three hilts. The hologram flow is documented as planned behavior. Next action is to fit the display anchors to the final two-block model and test an in-world assembly.

## Neuranium Ore hidden from the Databank (2026-12-01)

The Databank hides stone and deepslate Neuranium Ore. All 467 Java tests passed. On Paper 26.3, direct lookup returned no matches for either ore ID and tab completion omitted both. The tested configuration is staged on local dev for its next restart.

## Plain Saber Workbench during the stonecutter design (2026-12-01)

The textured screens are retired. The plain menus provide assembly, restyling and upgrades while the stonecutter layout is evaluated. Paper passed 60 checks on the staged build. Local dev restarted on `92d06e4c1be7` and served pack `b90a61224b60`. Next action is to decide how the stonecutter receives its hilt and kyber.

## Textured Saber Workbench (2026-12-01)

The bench has a dedicated fitting screen and a paged design library. The three hilt inputs use the old flat sprite style, and every selectable saber comes from the existing catalog. The bench shows the colors that fit when a combination has no authored design. Standard sabers already in circulation keep their metadata and original crystals through migration. [Saber customization](features/saber-customization.md)

The combined build passed 467 Java tests and the tooling suite ran 129 checks with seven environment skips. The exact dev candidate passed 61 Paper checks. Minecraft 26.3 decoded both menus and confirmed their glyph dimensions and alignment to the six-row canvas. Local dev loaded build `808fdb116561` and served pack `5a94abe5fb2c`. Next action is to reconnect and try a double-blade build.

## Saber Workbench picker (2026-12-01)

The replacement workbench picker assembles and restyles compatible single, double and crossguard designs. It supports crystal swaps and opens the existing enchantment-book flow. Ilum awards crystals directly, including rare Black Kyber. [Saber customization](features/saber-customization.md)

The combined build passed 467 Java tests and the packaged M4-ND knowledge check. The resource pack built and the tooling suite ran 128 checks with seven environment skips. Paper 26.3 passed all 49 checks on the exact staged JAR and merged dev configuration. Local dev restarted on build `fa71aafcb10d` and served verified pack `e788f48fe0a2`. Beskar Breakout resumed with Jabba’s Palace queued. Next action is to reconnect and assemble a saber at a placed workbench.

## Packed vehicle paint (2026-12-01)

The packed item carries its selected skin model in inventory and both held perspectives. The tooltip shows `[Selected Skin]` alongside the vehicle stats. The lifecycle journal supplies the saved paint when older packed items are refreshed on login, container open or pickup. [Vehicle skins](features/vehicle-skins.md)

Paper 26.3 passed 92 checks across two runs, including picking up an older packed bike, preserving its token, selecting it in the hotbar, and redeploying the serialized item after a full restart. Minecraft 26.3 resolved 20 model contexts spanning the inventory and both hands in first and third person. All 467 Java tests passed, and the tooling suite ran 127 checks with seven environment skips.

Local dev loaded the tested JAR and served pack `5f4c814835bb`. Beskar Breakout resumed with Jabba's Palace queued. Next action is to equip a Partisan skin, pack the ship, and inspect it in both camera views.

## Partisan vehicle skins (2026-12-01)

Owners with skin access can equip Partisan on the X-wing or U-wing from the bottom-right vehicle item in Vehicle controls. The X-wing picker includes Factory, Partisan and Blue Squadron. Both charcoal-and-white liveries use the original ship meshes and textures repainted after Saw Gerrera's fighters. [Vehicle skins](features/vehicle-skins.md)

Paper 26.3 passed 78 checks across two runs, including switching the X-wing directly from Blue Squadron to Partisan while piloted, the U-wing preview and both saved paints after restart. Minecraft 26.3 baked 4,112 faces across 23 models. All 467 Java tests passed, and the tooling suite ran 127 checks with seven environment skips.

Local dev restarted and served verified pack `5f4c814835bb`. Beskar Breakout resumed with Jabba's Palace queued. Next action is to reconnect and inspect both Partisan ships in flight.

## Gaffi Stick drop color on local dev (2026-12-01)

The Tusken melee drop reads Gaffi Stick in the standard Uncommon green. Paper passed 14 checks including the exact label and RGB color. Local dev loaded the patch and restored Beskar Breakout with Jabba’s Palace queued. Next action is to hover the discovered Tusken melee entry in `/tg`.

## Tactical Guide layout and Tusken drop label on local dev (2026-12-01)

The Tusken melee drop reads Gaderffii Stick. The planet menu places Biomes two rows below the first group row. Paper passed 13 checks including the exact drop line and opening the moved button. Local dev loaded the scoped patch after the Databank rollout and restored Beskar Breakout with Jabba’s Palace queued. Next action is to open the Tatooine page in `/tg`.

## Item Databank live on local dev (2026-12-01)

Use `/databank` or `/db` to browse item sources and recipes. `/wiki`, `/recipes` and `/recipe` also open the Databank. The menu, handbook, cantina lessons and M4-ND point to the new command. [Item Databank](features/item-wiki.md)

Build `368da4360e62` passed all 466 Java tests and the packaged knowledge check. Paper 26.3 passed 26 item and command assertions and 22 focused tutorial assertions. The broader fixtures stopped on a missing explicit Thermal Detonator buyback price and an older Electrum smelting expectation. Local dev loaded the staged JAR, recognized all five command names and resumed Beskar Breakout with Jabba’s Palace queued. Next action is to open `/db` from a connected client.

## Mining Guild TIE retired (2026-12-01)

The skin picker and resource pack have retired the Mining Guild TIE. Previously saved Mining Guild TIEs load in Factory paint with their existing vehicle records. The active alternate skins are Scout White for the 74-Z and Blue Squadron for the X-wing. [Vehicle skins](features/vehicle-skins.md)

All 466 Java tests passed, including the saved-skin fallback. The tooling suite ran 127 checks with seven environment skips. Local dev restarted and served pack `cf0f7a60b8ef`. Beskar Breakout resumed with Jabba's Palace queued. Next action is to choose a canon livery for a texture-only pass.

## Mining Guild wing finish (2026-12-01)

The deployed TIE and menu preview now use one surface for the rails and solar panels, with no overlapping faces on either wing. Both Guild crests align with the horizontal ribs. Compact octagonal gunmetal plates replace the tall stock hubs. [Vehicle skins](features/vehicle-skins.md)

The Minecraft 26.3 client model baker processed 2,768 faces, and reversing the face draw order gave pixel-identical renders from both sides. The asset suite passed seven checks, the tooling suite ran 129 with seven environment skips, and the combined dev build passed all 465 Java tests. Local dev restarted and served pack `b66e2ceb5b1c`, with Beskar Breakout active and Jabba's Palace queued. Next action is to reconnect and inspect both sides of the wings in flight.

## Tactical Guide biomes and mob drops on local dev (2026-12-01)

Mob and biome tooltip badges lead the lore. Discovered mobs show drop ranges and odds. The guide’s virtual cards skip item sale pricing. Tatooine has separate wilderness patrols for Gamorreans in Jundland Canyons, Twi’leks in Mesa Outliers and Quarren in Red Sand Basin. Gray Jawa wanderers share the brown Jawa’s trade, loot and retaliation on Mandalore. Beskar Caves and Mandalore Wastelands appear in the guide and travel menus. [Tactical Guide](features/tactical-guide.md)

All 465 Java tests passed. The Paper 26.3 rehearsal passed 72 checks covering real biome IDs, all four encounter groups, mob and biome badges, loot lore and virtual-item price suppression. Local dev served the new badge pack, loaded the biome registry and restored Beskar Breakout with Jabba’s Palace queued. Eligible Mandalore chunks get their biome assignments as they load. Next action is to browse the guide in a connected client.

## Mining Guild TIE Fighter (2026-12-01)

Owners with skin access can equip Mining Guild from the bottom-right vehicle item in Vehicle controls. The livery follows *Star Wars Rebels* with a yellow cockpit, charcoal panels, and Guild markings. Both stabilizer meshes have an open V-shaped cut in their forward edge, visible on the deployed fighter and its menu preview. [Vehicle skins](features/vehicle-skins.md)

Paper 26.3 passed 78 checks across two runs, including switching both wing models while seated and restoring the selected skin after restart. The Minecraft 26.3 client model baker processed 1,908 faces and confirmed that the preview fits its inventory slot. All 463 Java tests passed, and the tooling suite ran 128 checks with seven environment skips.

Local dev serves verified pack `37ce7dbb07ca` after a warned restart. Beskar Breakout resumed with Jabba's Palace queued. The next player check is to reconnect and inspect both wing cutouts from the front and side.

## Tactical Guide categories on local dev (2026-12-01)

Tatooine uses Creatures, Tusken Raiders, Wanderers, Hutt Clan and Bounty Hunters. Rancor is under Creatures. Boba Fett and Bossk are under Bounty Hunters. Mandalore uses Mandalorians. The practice Jawa has left the roster, which now has 15 entries. Existing real mob discoveries carry over.

All 463 Java tests passed. The Paper menu rehearsal passed 22 checks with previously saved discoveries. Local dev loaded the revised catalog and restored Beskar Breakout with Jabba’s Palace queued. Next action is to open `/tg` and check the new categories.

## Vehicle controls layout (2026-12-01)

The bottom-right vehicle preview shows current and maximum hull health and fuel, top speed, seat count, hyperdrive capability and the equipped paint. Authorized owners click it to open the skin picker. The Hyperdrive compass is bottom left on the X-wing and U-wing. Menu previews skip Jawa pricing.

Paper 26.3 passed 63 checks across two runs, covering both layouts, live hull and fuel updates, permission and ownership, the Hyperdrive chart, preview tooltips and rendered paint after restart. All 463 Java tests passed in the combined development build. The tooling suite ran 127 checks with seven environment skips.

The tested menu update is active on local dev after a warned restart. The served pack and queued Beskar Breakout were verified. Next action is to hover over the bottom-right preview and change paint from Vehicle controls. [Vehicle skins](features/vehicle-skins.md)

## Neuranium ore artwork (2026-12-01)

Stone and deepslate neuranium ore use hand-drawn 32×32 artwork with tall prongs, angled wedges and small chips. The shadow pass uses Durasteel and Beskar's neutral rock-edge shades, lighter lower rims and softer mineral recesses. The crystal shapes and highlights carry through pixel for pixel.

The resource pack built successfully. The Minecraft 26.3 model bake decoded both textures and baked all 12 cube faces. All 463 Java tests passed, and the tooling suite ran 127 checks with seven environment skips. Local dev restarted and serves verified pack `aab5e8c30a36`, with the other 2,105 entries preserved byte for byte. Beskar Breakout resumed. The next player check is to inspect the revised shadows on both variants in the Tatooine wilderness.

## Tactical Guide live on local dev (2026-12-01)

Use `/tacticalguide` or `/tg` to browse 16 mobs by planet and group or in one rarity-sorted grid. Locked entries give location hints. Encounters reveal the portraits and save discoveries per player. Tatooine includes the cantina Shops lesson salvage buyer. Mandalore includes all three Beskar Breakout defenders. [Tactical Guide](features/tactical-guide.md)

All 463 Java tests passed. Paper 26.3 passed 35 menu and discovery checks plus six after a full restart. The Minecraft 26.3 model baker verified 439 faces across all 16 portraits within their inventory slots. Local dev loaded the tested plugin and corrected resource pack, retained the vehicle skin release, and restored Jabba’s Palace with Beskar Breakout queued. Next action is to run `/tg` in a connected client and inspect a newly revealed portrait.

## Vehicle skins (2026-12-01)

Owners with `mandomc.vehicles.skins` can preview and equip Scout White on the 74-Z or Blue Squadron on the X-wing from Vehicle controls. Factory paint is also selectable. Paint is saved with the vehicle and survives packing, redeployment and restart.

Paper 26.3 passed 44 checks across two server runs, including ownership, revoked access, seat retention and ModelEngine rendering after restart. All 460 Java tests passed. The tooling suite ran 126 checks with seven environment skips. Minecraft 26.3 baked 3,212 faces for the vehicle models and menu previews.

Local dev runs the rehearsed plugin and serves pack `a5da9c38321a` after the warned restart. The development pack carried forward its 2,043 prior entries byte for byte, and Jabba's Palace resumed. Next action is to reconnect and preview both new paints from Vehicle controls. [Vehicle skins](features/vehicle-skins.md)

## Vehicle fuel tooltip (2026-11-30)

The Rhydonium tank in the Vehicle and Hyperdrive menus shows fuel and ship stats. The portable canister in player inventory displays its Jawa value.

All 460 Java tests passed. The Paper 26.3 menu rehearsal passed 43 checks, including tooltip projection for both fuel meters and the portable canister. Local dev loaded the rehearsed plugin and resumed Jabba's Palace. The next player check is to hover over the tank from a vehicle seat.

## Slower hyperspace wipe (2026-11-29)

The black edge moves at a steady pace across the visible frame. Both Minecraft Java 26.3 recordings show about 1.08 seconds from first coverage to the last visible edge. The earlier Mandalore recording measured 0.53 seconds. Terrain and daylight switch while the view is fully covered.

All 460 Java tests passed. The client rehearsals passed 680 checks at Mandalore and 684 at Tatooine. Local dev loaded the rehearsed flight classes, verified its resource pack, and resumed Beskar Breakout. The next player check is to fly either route and judge the new pacing. [Hyperspace sequence](features/vehicle-hyperspace.md)

## Hyperspace black wipe (2026-11-29)

At the planet crossing, a left-to-right black wipe covers the crew's view. The terrain and destination lighting switch in at full coverage. The moving edge then reveals the original landing approach.

All 460 Java tests passed. The Minecraft Java 26.3 rehearsal passed 616 checks at Mandalore and 612 at Tatooine. Captured frames show the left edge covering the planet, a fully covered cut, and the left-to-right reveal on both routes. Local dev restarted with the rehearsed flight classes and serves pack `a1b017ce141ff`. The clan journal loaded, the saved watchdog timeout was restored, and Beskar Breakout resumed. The next player check is to fly either route on local dev. [Hyperspace sequence](features/vehicle-hyperspace.md)

## Cuboid hyperspace planets (2026-11-29)

Tatooine and Mandalore have six-sided cuboid models in the arrival cinematic. Hand-drawn 32×32 textures give Tatooine dunes and Mandalore fractured slate with teal seams. The faces grow together and fade into the destination terrain.

All 459 Java tests and 125 tooling tests passed. Minecraft Java and Paper 26.3 completed both directions with 748 checks on arrival at Mandalore and 743 on arrival at Tatooine. Local dev loaded the rehearsed plugin and served pack `a1b017ce141ff`. Paper needed one startup retry with a longer watchdog window to load the existing 98,901-chunk clan journal. The saved timeout was restored and Beskar Breakout resumed. The next player check is to take either route on local dev. [Flight artwork](features/vehicle-hyperspace.md#flight-artwork)

## Custom block ground drops (2026-11-29)

Successfully breaking a placed custom block drops one item at the part that was broken. Players pick it up with Minecraft's normal pickup delay and inventory-space rules. The item keeps its saved metadata, including barrel fuel, drill upgrades and packed E-Web hull damage. Failed breaks produce no drop, and the world’s block-drop setting applies.

Paper 26.3 passed 26 custom-block checks covering native mining, full-inventory pickup, blocked breaks on multi-block placements, exact barrel fuel and disabled block drops. The E-Web fixture passed 151 checks, including picking up and placing a cannon with its remaining hull health. All 459 Java tests passed, and the tooling suite ran 125 checks with seven environment skips. Local dev restarted with the exact rehearsed JAR, verified by its deployed checksum, and resumed Beskar Breakout after event recovery. The next action is to mine and pick up a fueled barrel during a normal local development fueling run.

## Equipped Bantha and Dewback saddle artwork (2026-11-29)

Both equipped saddles now use nine solid cuboids and separate native-pixel leather/cloth atlases. Every face uses two texture pixels per model unit with proportional UVs. Regeneration replaces existing saddles deterministically; original animal geometry, animation and saddle/mount identities remain unchanged. Paper 26.3 passed eighteen native equipment/rider checks and recorded eighty-one advancing poses. Minecraft 26.3 baked all 346 animal/saddle quads from the built pack. Side/above, seated-player and native walk reviews showed attached saddles and clear moving straps. These are offline baked reviews; an authenticated client appearance check remains. All 450 Java tests passed; the tooling suite ran 123 checks with seven environment skips. The scoped pack preserves all 2,033 unrelated live entries byte for byte. Local dev activated the scoped pack `dc6fcabb1b68` and both blueprints after a normal restart; the served ZIP and runtime ModelEngine saddle bakes match the reviewed artwork. The artwork rollout retained the existing gameplay JAR and restored the previous event schedule. Next action: reconnect with Minecraft and ride each animal to confirm appearance in the connected client. [Artwork workflow](features/bantha-dewback-herds.md#equipped-saddle-artwork-2026-11-29)

## Thermal Detonator crafting (2026-11-29)

Players can craft one Thermal Detonator from two Durasteel, one Tibanna Gas Vial and one Electrum Dust. Paper passed 15 crafting and wiki checks, including the exact output and rejected ingredient substitutions. Use `/wiki thermal_detonator` to see the grid and ingredient sources. [Crafting and throwing grenades](features/bossk.md#aiming-and-throwing-player-grenades)

## E-Web inventory fit and blaster fire (2026-11-29)

The inventory shows the complete 3D E-Web with its original texture. The gunner can fire a traveling red E-11 bolt across the 2×2 pad and hit mobs on either side of the hinge. A direct hit deals 18 HP and exposed targets within five blocks take splash. Brown Jawas that survive a hit recognize the gunner and retaliate. [Controls, recipe and damage](features/e-web-cannon.md)

Local dev loaded build `fcaa05ab9178` and serves the matching resource pack. All 446 Java tests and 123 tooling tests passed. Paper 26.3 passed 88 checks, including a brown Jawa hit from 22 blocks, an idle pig behind the pad, a husk beside the gunner, cover, operator handoff and recovery. The model check leaves at least one pixel clear around the complete gun. For a client check, reconnect and inspect the E-Web at your usual GUI scale.

## Player vibroblade hand poses (2026-11-29)

The first-person Vibroblade uses the diamond sword’s grip position, tip position and blade plane in either hand. In third person, it projects forward from the fist at a right angle to the forearm. The pose tests measure the grip against the 26.3 sword model and check both hands. All 449 Java tests passed, and the tooling suite ran 121 checks with seven environment skips. For an in-game comparison, switch between the Vibroblade and a vanilla sword in first person, then view the held blade from the side in third person.

## Dioxis canister and thermal detonator stats (2026-11-29)

Dioxis has a native 32×32 inventory sprite. Its held and thrown steel canister uses seven cuboids with the thermal model’s two texture pixels per model unit. Paper passed 21 checks covering the Dioxis model selection and thermal tooltip on both new and saved stacks. To see them, reconnect to local dev and use `/mmc give dioxis_grenade` or `/mmc give thermal_detonator`. [Grenade controls and blast stats](features/bossk.md#aiming-and-throwing-player-grenades)

## E-Web Heavy Repeating Blaster (2026-11-29)

The E-Web is active on local dev. Craft one from two Barrel Liners, two Circuit Boards, two Durasteel, a Fusion Coil Stabilizer and a Plasma Capacitor Array. Aim at the southeast tile of a flat 2×2 pad to see the private placement hologram. Empty both hands, use the base, and aim and fire with Attack. The head turns independently of the tripod and generator. A hit deals up to 18 HP, with splash falling to 6 HP at five blocks. [Cannon controls and recipe](features/e-web-cannon.md)

Build `4e7feaa63f01` passed 445 Java tests and 121 tooling tests. Paper 26.3 passed 76 crafting, placement and combat checks, plus 75 checks across two JVMs with the cannon installed across four chunks. The same two displays and head pose survived the restart. Another player could operate it and recover exactly one item. Local dev loaded the rehearsed JAR and pack, the matching M4-ND knowledge, and the item and wiki commands. For the next player check, fire from each side of the pad and judge the crosshair alignment at close range.

## Protected clan claims (2026-11-29)

Warpoints and clan raiding have been removed. PvP kills grant no access to another clan’s blocks, doors or storage. Claim protection covers offline clans and the 24 hours between inactivity and reclamation. Existing clan saves retain their members, roles, alliances, homes and claims. Old rivalry scores and raid timers are discarded. The clan menu, handbook and M4-ND describe the updated rules.

Build `b2ca8e334a66` passed 438 Java tests and 81 Paper 26.3 checks. The Paper rehearsal loaded an active raid and a 47-point rivalry, tested ordinary PvP, TNT and weapon blasts across a claim boundary, and verified chest access through inactivity and restoration. The tooling suite ran 115 tests with seven environment skips. Local dev restarted with the tested plugin, kept the existing claim and its owner, served the updated `/c help`, and loaded the matching M4-ND guide. For a player check, have a member and an outsider try the same claimed chest. [Clan rules](features/native-clans.md)

## Thermal detonator and grenade aiming (2026-11-29)

The Thermal Detonator uses the shared wilderness explosion and restoration rules. Both player grenades have a private blue trajectory preview. The inventory icon is the native 32×32 sprite. The held and thrown item use the supplied four-cube Blockbench model and its embedded texture. Paper 26.3 verified the private aiming packets, impact location, safe-zone boundary, and original block recovery after the 60-second delay. The in-client check is to hold each grenade in Wilderness and look up before throwing. See [grenade controls](features/bossk.md#aiming-and-throwing-player-grenades).

## Wiki components, Kyber colors and Jawa sell prices (2026-11-29)

Plastoid marks Materials and a Circuit Board marks Components. All 24 Components entries show the Component badge, including the ten that previously said Material. Existing component stacks still work in recipes. All eight Kyber crystal titles use the matching saber color, including crystals on older stacks.

Jawas now have a whole-credit unit price for all 289 MandoMC items and all 1,657 Minecraft item types in Paper 26.3. A Circuit Board sells for $80, an E-11 for $182 and a Rancor Skull for $1,450. The tooltip, sale quote and payout use the same prices. [Full price list](../plugin/src/main/resources/mobs/jawas.yml#L268)

Build `6b64e0c5f188` passed 441 Java tests, 3,273 Paper wiki and crafting checks, and 90 Jawa buyer checks. The tooling suite ran 115 tests with seven environment skips. Local dev restarted, loaded the matching M4-ND knowledge, answered `/wiki` and resumed Jabba’s Palace. For the next playtest, compare a Circuit Board’s $80 tooltip with the quote in a Jawa’s Sell Goods tray.

## Tatooine aquifers, starter string and item wiki (2026-11-28)

Local dev has 74 underground water aquifers on Tatooine, up from 37. Each bank has 36 clay blocks. Two clay balls, sand and coal craft two Plastoid. The starter kit grants 16 string once. Both legacy Raw Agrinium forms remain in the wiki. The four stone tools appear in Tools, and Supplies shows verified acquisition notes for flowers, vines, seeds and clay. The dye and wool previews use obtainable ingredients.

The plain Iron Pickaxe and Rhydonium Canister are out of the wiki and crafting registry. The Rhydonium Drill now takes an Agrinium Pickaxe. Manual and powered repairs preserve its identity and durability. Rancor Skull lore shows separate Use and Hold Attack controls for placement and recovery.

Build `cb715dbb9cfc` passed 439 Java tests, 1,223 Paper wiki and crafting checks, and a powered Crafter rehearsal. Paper loaded all 74 water and clay pairs and checked each twice, 60 ticks apart. After the local dev restart, all 74 sites and the 98,901-entry clan restoration journal verified. The server answered `/wiki`, loaded its matching M4-ND knowledge and resumed Jabba’s Palace. For a survival playtest, enter the cave at `204, 68, -39` and dig the clay at `183, 16, 95`. [Item wiki](features/item-wiki.md) and [Tatooine aquifers](features/tatooine-access.md).

## Approved wiki removals and Neuranium Ore (2026-11-28)

Local dev now hides the 52 reviewed item listings and all eight dependent recipes. One Neuranium Ore entry explains where to find the stone and deepslate variants and how Silk Touch affects the drop. Recipes that require an unavailable ingredient still show the ingredient in its original slot.

All 439 Java tests and 621 Paper wiki checks passed. Local dev restarted on build `66ce16993934`, verified `/wiki` and M4-ND readiness, and resumed Jabba’s Palace. Next, hover Neuranium Ore in `/wiki` to check the combined description in game.

## Item wiki cleanup and Hyperdrive (2026-11-28)

Wiki previews show rarity and category. Hovering shows acquisition notes, and clicking a craftable item opens its recipe. The Vehicles tab lists the four rideable models. The ship menus and guides use Hyperdrive. Wilderness gathering notes now point to Tatooine. The guide hides 81 entries, including the 70 confirmed removals, and hides Black Kyber and the KOTH Crate Key while KOTH is disabled.

Local dev restarted on build `16372b462476` and verified `/wiki` and M4-ND readiness. All 439 Java tests passed. Paper 26.3 passed 629 wiki checks and 14 vehicle checks. A separate crafting check confirmed one Electrum Dust makes one blue dye. Next, confirm the additional entries with missing acquisition routes after the wilderness and Jawa shop changes.

## Sell-only Jawas (2026-11-28)

Right-click a gray or brown Jawa to open the private Sell Goods tray directly. Confirm the quote to receive credits or close the tray to recover the deposit. The Shops lesson uses the same tray with 16 practice string. The handbook, wiki and M4-ND describe the available acquisition routes.

All 439 Java tests passed. The tooling suite ran 115 tests with seven environment skips. Paper 26.3 passed 90 Jawa assertions, 13 tutorial assertions and 345 wiki assertions. Local dev loaded build `23913b32edf4`, initialized all seven gray Jawa models and restarted the previously running Beskar Breakout. Next, try a sale with a roaming brown Jawa during a normal wilderness encounter.

## Item wiki and Jawa buybacks (2026-11-28)

`/wiki` browses all 289 MandoMC catalog items and the vanilla items used in its recipes and stores. Craftable entries link through the recipe graph. Terminal ingredients and loot-only items show their sources. Both kinds of Jawa offer Sell Goods, and the green Price section quotes whole credits per item. Unlisted items sell for one credit. Four gray Jawa retail prices rose to one credit per item so they cannot be bought and immediately resold for profit.

All 439 Java tests passed, and the tooling suite ran 115 tests with seven environment skips. Paper 26.3 passed 343 wiki checks and 91 Jawa checks, including native recipe layouts, source lore, outgoing price tooltips, payouts and saved deposit recovery. Local dev restarted with the verified overlay at `e6e07c78b0fe`. The console confirmed `/wiki` and M4-ND readiness, with Jabba’s Palace running and Beskar Breakout queued. Next, play a normal wilderness trade. [Item wiki and buyback rules](features/item-wiki.md)

## Wild spawner drops (2026-11-28)

Wild Massiffs, adult untamed Dewbacks and Banthas, and roaming brown Jawas each have a 1% chance to drop one matching spawner on death. Placed cages, including stacks of 64, produce mobs with a 0% spawner drop rate. The roll uses the mob’s saved encounter origin. Existing wild herds and patrols already carry it. For brown Jawas, only new roaming groups qualify because older groups lack a reliable origin.

All 438 Java tests passed. A disposable Paper 26.3 server passed 47 checks with a forced drop, including actual ground items from all four wild species and all four cages. Local dev restarted with the 1% setting and the four updated acquisition notes. Next, check the spawner entries in `/recipes` during a Tatooine hunt.

## Custom block placement and recovery (2026-11-28)

Refined neuranium uses a solid block state with no placement ghost. Existing recorded blocks convert in place when loaded. Signs, helmets, trophies and barrels can be recovered by holding attack with an empty hand. Fuel pipes take any pickaxe. Refined neuranium, drills and pumps take iron or better, including equivalent custom pickaxes. Hits and placement use block sounds. Routine interactions are quiet, and fuel readings and actionable failures use the action bar. Recovered items retain their stored fuel, drill levels and custom metadata.

Paper 26.3 passed 18 checks covering owned-block migration, native mining, tool requirements, tool wear, early release, exact fuel recovery and quiet feedback. A Minecraft 26.3 client confirmed the neuranium texture and standard selection outline. All 436 Java tests passed, and the tooling suite ran 115 tests with seven environment skips. Local dev restarted with the verified pack and kept Jabba's Palace queued. Next, play a normal fueling run and judge the recovery timing.

## Staff tutorial practice and mob combat (2026-11-28)

Staff can open cantina lessons and use their menus with the temporary inventory saved. Leaving restores staff gear, and ending staff mode restores the original Survival gear and location. Use `/gms` to test mob combat in Survival with staff permissions. All 436 Java tests and 68 Paper 26.3 checks passed, including damage in both directions, the practice furnace and Jawa menus, reward isolation, and inventory recovery after death or an interrupted lesson. Local dev restarted with the tested classes and kept Jabba's Palace queued. Next, play a full lesson and a roaming encounter in a connected client.

## Tatooine wilderness encounters (2026-11-28)

Roaming brown Jawas now share Tatooine's wilderness spawner with Tusken patrols, Banthas, Dewbacks and Massiffs. The shared spawner accepts the Dune Sea, Jundland Canyons, Mesa Outliers and Red Sand Basin alongside the original desert and badlands. Jawa groups keep their shop categories and configured density.

The build passed 436 Java tests. A disposable Paper rehearsal passed 41 checks for scheduled Jawa and wildlife spawns across all four custom biomes, shared limits, durable shop categories and recovery from a cancelled group spawn. Local dev restarted with the scoped JAR and spawn config. The live console confirmed shared spawning and the Dune Sea biome at Mos Eisley. Encounter density on the full terrain still needs a player pass. Next, travel through the Dune Sea and Jundland Canyons to check encounter spacing.

## Jabba's Palace on the 5,000-block Tatooine map (2026-11-28)

Local dev now announces the northwest palace road and entrance at X -2114, Y 121, Z -2113. The relocated layout is in the development config. The room 2 guard spawn at X -2137 was over a drop and now uses sandstone floor at X -2140, Y 107, Z -2092. A private Paper 26.3 run using the map-aware dev build passed 1,041 checks across all nine rooms, 51 enemies, 22 caches, 274 gate cells, the exit window, cleanup and a second start. All 435 Java tests passed. The idle dev event settings reloaded successfully and Jabba's Palace stayed queued. Next, walk the palace road and play a normal run with players. [Palace settings](features/jabba-dungeon.md)

## Inventory tooltips and menu hints (2026-11-28)

The Minecraft 26.3 rehearsal checked full hover lore in Survival, Adventure, Creative and a Spectator menu. It verified the Gaffi Stick's green upright title, Vader's red upright title, Creative item copies, chest transfers, and badges on the player's inventory under staff menus. The give menu's quantity hint and the recipe guide's acquisition and recipe hints use lavender footers. Search Recipes uses a gold left-click hint. Local dev loaded scoped patch `b3ff4bc75199` on port 25565, opened all eleven gallery exhibits, and kept Jabba's Palace queued. Next, check longer tooltips at your normal GUI scale.

## Built-in DevWorld blaster gallery (2026-11-28)

MandoMC owns the eleven DevWorld displays and their catalog claims. The gallery defaults to disabled and runs only with an explicit opt-in on a loopback bind. The disposable Paper 26.3 rehearsal claimed all eleven blasters, checked heat and stat lore, and verified duplicate clicks and full inventories. The Java build passed 433 tests, and the tooling suite ran 114 tests with seven skips. Next, claim a blaster north of spawn in local DevWorld.

## Brown Jawa hitbox and dropped blaster (2026-11-26)

Brown Jawas used their host pig's 0.9-block hitbox, which stopped below the visible hood. Their model now supplies a 1.5-block hitbox on spawn and load. A Minecraft 26.3 client reproduced the missing hood hit with both rifles at 20 blocks. After the fix, the Cycler damaged the lower body and hood at 20 blocks, and a shot over the hood missed. The Amban hit the lower body and hood at 80 blocks. The Cycler Rifle and Amban use their original spread settings. The dropped Jawa blaster is centered and measures about three-quarters of a block along the barrel. Next, check hood hits and return fire in a roaming Tatooine group.

## Jawa ionization stun bolt (2026-11-26)

The ionization blaster fires hollow blue squares. The leading ring, its bright inner edge, and the smaller trailing ring each have four straight sides. A Minecraft 26.3 client showed the open center and both square outlines. Pack checks confirmed the original width, height, thickness and spacing of all three bands. Next, check the square silhouette in a Tatooine encounter.

## Sprint support-arm proportions (2026-11-26)

The six newest two-handed sprint poses use wider gauntlets and tuck the support elbow closer to the grip. Geometry checks cover sleeve proportions, wrist contact and bottom-edge reach in both hand settings. Next, compare the revised silhouettes with players on local dev.

## Two-handed blaster sprints (2026-11-26)

The Cycler, A280, Jawa ionization blaster, EE-3, Relby V-10 and Amban each have a support hand fitted to their sprint pose. Geometry tests check wrist contact and sleeve length in both hands. Next, review the six sprint grips together on local dev.

## GALAAR-15 upright sprint (2026-11-26)

The GALAAR-15 raises its muzzle on the run. With the offhand slot empty the opposite gauntlet cups the fore-end, with the sleeve extending below the view. The SE-14C keeps its one-handed pistol sprint. The client check covers both main-hand settings, reversals, and swapping the offhand while running. Next, review the GALAAR sprint with players before extending it to other blasters.

## Compact blaster poses (2026-11-26)

The SE-14C raises its muzzle for a pistol sprint. The E-11 shows its receiver at idle and tucks downward on the run. The GALAAR-15 swings its longer barrel across the lower frame. The 26.3 client comparison covers idle, sprint, aim and firing in both hand settings. Next, get player feedback on the three silhouettes during a Tatooine chase.

## Blaster firing sounds (2026-11-26)

The GALAAR-15 shares the WESTAR-35 firing sound. The Amban randomly selects from two close firing takes from Fortnite, and the Relby V-10 fires its close laser shot from Battlefront II. The Relby still has a separate explosion on impact. The new game recordings are bundled for local development. The 26.3 client playback check covers shots from all three blasters and both Amban variations. Next, compare the sounds in a group firefight.

## First-person blaster motion and impacts (2026-11-26)

All eleven handheld blasters use the vanilla 26.3 render clock for aim, sprint and recoil. A 60 FPS client capture showed the E-11 moving between server ticks, with independent gun and gauntlet transforms in both hands. The player Relby deals 8.5 base HP and splashes exposed opponents within three blocks. Paper rehearsals checked direct and ground impacts, cover, passive bystanders and scripted NPC shots. Six Jawas hitting one player produced one half-second hold, four seconds of recovery and a new hold after recovery. The victim fired back during the first hold. The SE-14C, Jawa ion blaster and IB-94 gained model-specific firing sounds. See [blaster controls and balance](features/blaster-heat.md) and [Jawa combat](features/jawa-traders.md). Next, play a crowded Tatooine encounter with players on different network connections.

## Blaster poses and player balance (2026-11-26)

The eleven [player blasters](features/blaster-heat.md) raise to aim in four ticks and lower to sprint in five. The 26.3 client checked all eleven endpoints, reversed partially completed aim and sprint transitions, swapped hotbar slots, and used both hands with each hand preference. The Relby fired during the raise with the attack swing suppressed. Its manual vent showed the countdown, blocked fire and cleared on time.

Two Survival clients checked eight player profiles against an unarmored opponent. At five blocks, the SE-14C, WESTAR and IB-94 required seven, five and three body hits. At twenty blocks the Cycler required three and the Amban two. The two burst rifles delivered bolts two ticks apart. NPC-fired EE-3, Amban and both Jabba guard profiles retained their prior damage. Existing and newly issued blasters show the current stats, and an older renamed Amban retained its inscription. All 426 Java tests passed. Next, compare the raise and sprint timing at typical multiplayer latency.

## Blaster display names (2026-11-26)

The Cycler Rifle uses the same regular lettering as the other player blasters. Paper verified all 11 player names and both guard profiles. Opening an inventory updated the two older Cycler name styles and preserved a player rename and custom inscriptions. All 425 Java tests passed. Next, playtest the blaster pose transitions and rarity tuning.

## Manual vent countdown (2026-11-26)

Pressing Q to vent a warm blaster or cannon shows the remaining time in tenths of a second. A Minecraft 26.3 Survival client saw a Cycler Rifle count down from 2.0s, keep firing locked during the vent, and fire again at Ready. All 425 Java tests passed. Next, check how the countdown reads during sprint and aim transitions.

## Heat gauge cues and missed vents (2026-11-26)

The action bar shows heat percentage, highlights the active blue or gold Q window, and counts down failed vents and heat-free fire. Missing Q starts a full three-second lockout at the time of the press. An early manual vent takes two seconds even after one shot. Repeated Q and fire inputs preserve both deadlines.

A Minecraft 26.3 Survival client checked blue and gold success, a late miss on a Cycler Rifle and a 74-Z, and repeated fire and Q inputs during manual and failed vents. Both late misses displayed a full red gauge and 3.0 seconds. All 425 Java tests passed. Next, playtest the window highlight at typical multiplayer latency.

## Blaster heat and weapon statistics (2026-11-26)

Handheld blasters, the 74-Z and the U-wing use the [heat gauge and Q timing windows](features/blaster-heat.md). Blaster lore lists damage per bolt, fire rate, accuracy and shots to overheat. Burst rifles also show bolt spacing and trigger delay. The three retired handheld cells have no crafting recipes or gameplay rewards. Existing stacks retain their item identities.

A 26.3 Survival client fired a three-bolt A280 burst and an older empty Amban with a custom inscription. It verified the blue reset, three seconds of gold fire, a missed vent, and both vehicles’ cannon lockouts and Q recovery. All 418 Java tests passed. Next, playtest the blue and gold timing at typical multiplayer latency.

## Inventory item lore (2026-11-26)

The personal Survival and Adventure inventory uses the approved E-11 layout across custom item families. A Minecraft 26.3 client checked the default hover for all 289 catalog items and inspected blasters, a saber, a speeder, armor, food, a fuel barrel and a repair wrench. It toggled the E-11 in place, stacked scrap, transferred the rifle through a chest and returned from Creative to a collapsed Survival view. Next, playtest the longer vehicle control lists at your usual GUI scale.

## Blaster left-click animation (2026-11-26)

The E-11 and WESTAR-35 fired in a 26.3 Survival client without a punch or first-person dip. The E-11 also fired while scoped and after equipping an older loaded stack. An ordinary diamond hoe kept its swing. With only an offhand blaster, the gun stayed steady and the empty main hand punched. Next, playtest the firing pose on local dev.

## Rhydonium fill heights and drill pricing (2026-11-25)

The 32-pixels-per-block barrel shows five rising red reservoir levels on its body. Its full state uses the approved full-barrel atlas, including the lit orange port. Held, placed and placement-preview textures share the same fill line. A Minecraft 26.3 Survival client placed 0, 125, 250, 375 and 500 units side by side. The drill refused an upgrade with 2,499 credits, then charged 2,500 for level 2 and another 5,000 for level 3. Next, compare the updated upgrade costs with earnings from a normal Tatooine outing.

## Native fuel walls, hose handling and credit upgrades (2026-11-25)

Crafted fuel pipes now place real retextured polished blackstone walls. The client verified migration of the first-release station, low connected arms under a roof, two-way wall connections, branch removal, and crafting six pipes with one neuranium above three walls. The hose has a pump swivel, a sagging line, a modeled coupling and a reel-in animation. A player can interrupt a transfer by sneak-using the connected vehicle.

The Minecraft 26.3 Survival client paid 250 credits for level 2 and 500 for level 3. A low balance left both the drill and the balance intact. The paid drill retained level 3 after pickup, replacement and restart. The client showed production, price and balance in the upgrade tooltip. It also verified hose reach, the original tool returning, a partial disconnect and a full tank with matching storage debits. See the [station guide](features/rhydonium-stations.md). Next, compare the two upgrade prices against credits a player earns on a normal Tatooine outing.

## Rhydonium fueling and neuranium mining (2026-11-25)

A Minecraft 26.3 Survival client mined both natural ore hosts on a copy of playable Tatooine, collected 22 scraps, smelted ingots and crafted the drill, barrel, hose, pipes and pump. Three empty barrels filled to 500 / 150 / 0. A 74-Z went from 150 to 250 as storage fell to 500 / 50 / 0. A separate pump-only outpost restarted mid-transfer with 20 in the vehicle and 480 in the barrel. The client checked all eight gauge boundaries, a paid drill upgrade, automatic hose retraction, pipe interruption, both public pumps and the 250-credit Mandalore purchase. The 26.3 client revealed reversed pipe arms, which the checked build corrects. The feature uses the [station recipes and balance](features/rhydonium-stations.md). Next, playtest drill output against the fuel used on a typical player outing.

## Paper 26.3 local development upgrade (2026-11-25)

Paper 26.3 build 262 loaded the existing dev dimensions and the blaster ports. The upstream CoreProtect 25.0 development build at `5704874e721e6f1c1493e2b4a64aeb51a424b0fa` opened the copied SQLite history, enabled WorldEdit logging and persisted a test placement. Build it with Java 25 and `mvn -Dproject.branch=development package`. The resource pack targets 97.1 and uses the 26.3 particle shader interface. The enchantment datapack targets 121.0. Local dev now reports Paper 26.3 build 262 on port 25565 (protocol 777). A full stopped-server backup preceded the upgrade. All eleven saved dimensions were present afterward, WeaponMechanics loaded 38 weapons, M4-ND loaded build `dc2250b2e5d1`, and Jabba’s Palace resumed. The server served pack `a5d23929a45c`. A vanilla 26.3 client loaded both resource packs and linked the particle shader. Its log still reports two missing model references and a missing particle texture reference on the Jawa projectile. Next, check those visuals in a connected client.

## Blaster ground use and reload indicators (2026-11-24)

Aiming at the ground with a blaster leaves the soil intact in either hand. Accepted reloads shade the active weapon’s icon until completion or cancellation. All 414 Java tests, 109 tooling tests and 269 Paper checks passed, covering all eleven player blasters and both guard variants. A connected Minecraft 26.1.2 client aimed at grass, tilled it with an ordinary hoe and saw the reload sweep advance and clear while a spare E-11 stayed clear. At the DevWorld range it fired and reloaded the E-11 in each hand. Local dev loaded build `75a93f14b296` and restored Jabba’s Palace with Beskar Breakout queued. Next, playtest the controls in a normal encounter on local dev.

## Cantina lighting and tutorial displays (2026-11-24)

Din stands one block west and one block north of his original cantina position, on the same sandstone floor. His Saber Training sign, click target and floating Darksaber share that anchor. The Gamorrean group displays the A280 above Blaster Training. A matching Minecraft client compared pearlescent and ochre froglights beneath the tables. The ochre finish matches the sandstone floor. Local dev loaded build `eed6da5449cc`. A saved-world comparison confirmed all 181 replacements and the original block states at every other position in the 4,284-block selection. Live entity checks found Din, both signs, both click targets and the two floating weapon models. The Paper walkthrough passed 673 checks across all six lessons. All 414 Java tests and 109 tooling tests passed. Next, revisit the lesson content when the new walkthroughs are ready.

## Cantina tutorial entrances (2026-11-24)

Players can enter six private lessons from cantina instructors, their floating signs or `/tutorial <type>`. The Rebel Pilot teaches fuel, X-wing controls and planetary travel in one session. Din teaches sabers and the Gamorrean group teaches blasters. Each section has a once-only reward. `/tutorial leave` and normal completion restore the player's original location and inventory.

A 683-check Paper walkthrough exercised all twelve instructor bodies, six sign hitboxes, loading cancellation, inventory restoration, all six completions and their separate rewards. All 414 Java tests and 109 tooling tests passed. Local development loaded `ece6fa9af8a7` and verified six signs, six click targets, the X-wing, saber and blaster displays, and removal of the pilot nameplate. Minecraft client captures show the transparent, shadowed lettering, the three floating models, and a single flight-school sign above the pilot. Next, play the six stations on local dev before revising the lesson content.

## Din’s beskar finish (2026-11-24)

Din’s helmet, chest, shoulder, wrist and thigh plates use a brighter silver finish. The NPC uses a separate native-resolution texture for its six armored bones. The original atlas still supplies the player’s blaster grips. A paired vanilla-client capture from the same spot at Tatooine spawn verified the finish. Pixel comparison identified 863 lightened texels on the 128×128 atlas, with identical transparency and color-channel differences. All 109 tooling tests passed. Local dev served the tested pack `f77f4a3cd002`, confirmed Din at Tatooine spawn and reopened Beskar Breakout. Next, judge the brightness at spawn during play.

## Tatooine spawn and wilderness persistence (2026-11-24)

Din Djarin, a Mandalorian Gunslinger and a Mandalorian Sentry have three individually captured Tatooine spawn positions. Ordinary wilderness edits and voluntary unclaims persist until a planned world reset. Staff will capture the finished world before release. The inactive-clan public-loot window and abandoned-claim cleanup retain their existing rules. All 414 Java tests and 107 tooling tests passed. Two Paper boots verified each spawn anchor, retained ordinary edits with expired and partially applied legacy deadlines, and completed a forced abandoned-claim restore. Local dev loaded build `1f1b00147aff`, verified exactly one of each model at the captured coordinates, and retired both outstanding ordinary timers. Next, archive the finished world before release.

## Cycler and Amban sprint carry (2026-11-24)

The Cycler uses the Amban’s first-person sprint angle and gauntlet, with its trigger aligned to the same palm point at its own scale. A vanilla 26.1.2 survival client checked both rifles from idle through movement and back to idle in the main hand and offhand with both hand preferences. Local dev served the tested pack `9640686705f7` and reopened all eleven exhibits and Beskar Breakout. Next, compare the two rifles on a run from the DevWorld gallery.

## Single active blaster and Cycler running carry (2026-11-24)

The main-hand blaster takes priority for firing, aiming, reloading and the action bar. A lone offhand blaster supports the same controls with an empty main hand or a held item. The Cycler lowers alongside the player during a sprint. Vanilla 26.1.2 movement checks covered both hands and both main-hand preferences. The input rehearsal checked burst ammo, sights, reload cancellation when switching hands and the action-bar text received by the client. The vendor draws spare cells from unselected inventory slots. All 149 Beskar checks passed. Local dev loaded build `644405bf7619` and served pack `2af7db684701`. Its eleven gallery claims and reloads across all three ammo families passed, and Beskar Breakout reopened. Next, playtest switching between an offhand rifle and a main-hand sidearm at the DevWorld gallery.

## Din’s grappling hook (2026-11-24)

A successful hook now reels a miner to about 1.5 blocks from Din. The cable slows on arrival and releases at obstructions. A stationary vanilla client settled 1.67–1.78 blocks away from starts at 6, 18 and 32 blocks, including a two-block ledge. A low wall placed mid-pull stopped the player on its far side. The Mandalore rehearsal passed 148 checks. Private dev loaded `35de89da5e65` and reopened Beskar Breakout with ten seams and eleven defenders. Next, check the spacing while two miners strafe Din in the mine.

## Player-relative blaster scale and sights (2026-11-24)

Nine third-person models have been resized against their weapon bones and the standing player. The Cycler and Amban now approach their authored rifle lengths, and the GALAAR remains 1.25 times the WESTAR’s length. The E-11 and IB-94 retain their compact third-person sizes. The Jawa and Cycler sights center on a target in either hand. The Cycler has a shouldered idle pose. The three revised moving sprints lower the muzzle across the screen. Vanilla 26.1.2 checked all eleven side-on and in front and rear F5 with both hand preferences, plus eighteen first-person poses and four long-rifle running checks. Local dev served the same pack, `4ea4153df090`, and reopened all eleven exhibits and Beskar Breakout. Next, compare the running carry and the long rifles in a DevWorld encounter.

## Din’s Amban sling and walking recovery (2026-11-24)

Din’s rifle now rests at its slung angle between poses. He finishes an attack before advancing. The original display renderer showed up to 60° of unintended rifle rotation and a ten-tick frozen leg during movement. The corrected model showed under 0.2° of sling drift in a vanilla-client rehearsal, and the original and corrected firing poses matched. The final Paper run recorded 190 moving samples, all with walk active, including 98 during combat. Maximum slung drift was 0.43°. The 148 encounter and 45 DevWorld checks passed. Local dev loaded `2dacb0f36d26` and reopened Beskar Breakout with eleven defenders. Next, watch Din pursue a second miner around a cave bend.

## Blaster fit and rarity playtest (2026-11-24)

The E-11 uses a smaller first-person scale. The Jawa and Cycler seat the gauntlet at the trigger, with separate sight and moving carry poses. The Jawa sits higher in third person. The Cycler, EE-3, A280 and Relby have longer third-person silhouettes. A vanilla 26.1.2 client checked the three first-person fits in both equipped hands during idle, aim and moving sprint. All six passed front and rear F5 checks with both main-hand preferences and a WESTAR in the other hand.

The Cycler is Uncommon, the A280 is Rare and the Relby is Epic. A Paper rehearsal checked new items, migration of renamed partially loaded weapons, all eleven gallery claims and reloads across the three ammo families. Local dev loaded build `97286fc91039` and served pack `9501d5696525`. Live checks read all three new badges directly from their displays, counted eleven claim targets and completed a reload with each ammo family. Beskar Breakout reopened after startup. Next, compare the rifle lengths and sight pictures during a DevWorld playtest.

## Beskar defender attacks and target tracking (2026-11-24)

The gunslinger uses the dual-pistol burst, jetpack shot and left-wrist flame sweep. Hits from a player can trigger either dodge. The sentry uses both authored carbine bursts. All three defenders track one visible target through attacks and cooldowns. The final DevWorld rehearsal recorded every guard combat clip, three flame hits, and correct head and body facing on all 590 sampled ticks for each defender. All three stopped firing behind a wall and approached to within eight blocks after it opened. The DevWorld and mine rehearsals passed 45 and 148 checks respectively.

Local dev loaded plugin build `006af473475f` with the current gallery pack. Beskar Breakout reopened with ten seams and eleven defenders. Next, playtest a moving two-miner fight through adjoining caves to judge target changes at the corners.

## DevWorld blaster gallery and give menu (2026-11-24)

The local-dev gallery places all eleven player blasters north of DevWorld spawn. A vanilla 26.1.2 survival client claimed each catalog gun with one compatible stack. Paper exercised the interaction and reload paths across all three ammo families and preserved a full inventory. The give menu separates Sabers and Other weapons. Third-person lengths now use the WESTAR as a reference, with the GALAAR at 1.25× and the E-11 at 1.20×. Local dev loaded build `04f0c08e4049` and now serves pack `ba473f865848` from `075ba9237977`. The final pack adjusts the Cycler and ionization blaster sight lines. A matching vanilla client checked both hands, and a fresh server restart counted exactly eleven gallery targets. Beskar Breakout reopened after the restart. The on-server check passed all eleven stands, completed a reload from each ammo family and verified duplicate-hand and full-inventory behavior. The temporary check was removed after it disabled itself. A survival client exercised both F5 views, both main-hand preferences, actual offhand items and moving sprints for every gun. The give menu granted items from both sections and paginated all 78 sabers. Next, playtest the resized long guns in a moving dual-wield encounter.

## Beskar grips, shared blaster inputs and Din’s gauntlet (2026-11-24)

The four event guns sit in the palm with a 14° forward cant on pistols and 16° on long guns. A vanilla client captured 32 dual-wield views, including moving sprints and both F5 cameras. Din fires a particle grapple from an empty socket on his animated left wrist. Its reach is 36 blocks. Three whistling birds spiral apart and converge on visible targets.

All MandoMC blasters use left-click to fire and right-click to aim. The A280 fires three-round bursts, the EE-3 supports burst and single fire, and other blasters fire once per click. A Paper rehearsal exercised both hands firing together, independent magazines, migration of an older EE-3, a mixed burst and tap-fire pair, a 32-block grapple, solid cover, and encounter cleanup.

Local dev loaded the combined release `f67e5aa6f42d` in one restart and restored Beskar Breakout with ten seams and eleven defenders. The served pack matched the vanilla client captures. The combined rehearsal passed 148 encounter and input checks and 28 DevWorld and staff checks. Din pulled a miner from 32 blocks. At one point during a volley, each of the three birds was at least 2.21 blocks from the other two.

Next, try the grapple while crossing a cave opening and check the third-person cant during a running turn.

## DevWorld guard and staff playtesting (2026-11-24)

A disposable Paper server recorded WESTAR-35 and GALAAR-15 shots in DevWorld after using the real `/spawnmob` command outside an event. Both guards survived an event start and stop and continued shooting. Staff picked up and dropped a five-item stack in Creative and Survival, then exited staff mode with the original inventory restored. Next, repeat the encounter with a second player in DevWorld.

## Beskar Breakout weapons and pursuit (2026-11-24)

The WESTAR-35 and GALAAR-15 are Rare, the IB-94 is Epic and the Amban is Legendary. The items use their defenders’ gun geometry. A vanilla 26.1.2 client checked all four inventory icons and captured 24 first-person poses across both hands, including aimed and sprinting states. Each grip meets a first-person Mandalorian gauntlet. A Paper rehearsal passed 97 checks, including all 20 animation overrides, existing gun badges, pursuit beyond the old recall distance and encounter cleanup.

Local dev loaded build `cd84c1988057` and served the same pack used for the client captures. A fresh live Beskar Breakout opened ten seams and spawned all eleven defenders.

Next, play through a full mining run with the new poses and check how Din’s pursuit feels between caves.

## Beskar Breakout (2026-11-24)

Din Djarin and ten cave guards defend the active Mandalore seams. A three-player Paper rehearsal on peaceful Mandalore passed 45 checks covering all four blasters, successful whistling-bird and grapple hits, crafting and consuming Precision Power Cells, and event cleanup. The full Java build passed 412 tests. The tooling suite ran 103 tests with seven environment skips. Local dev activated build `f13301deb4f7` on November 24 at 10:11 a.m. Central. The live scheduler reported Beskar Breakout, and the entity query returned five gunslingers, five sentries and Din at (11.5, 1, 0.5). The dev client pack was downloaded and hash-verified on loopback. Next, play the encounter in a Minecraft client to judge the sightlines, weapon poses and wind-up timing. See [Beskar Breakout](features/mandalore-beskar-event.md).

## Planet pass into terrain (2026-11-23)

Local dev runs `e72bf19629b2`. Once the ship crosses the original planet icon, the starfield and the icon dissolve into the destination terrain. The ship picks up the rider’s destination lighting during the dissolve. Both routes use the existing flight path and landing camera.

In the previous U-wing recordings, terrain landmarks first appeared 0.03 seconds after the client’s last planet display sample. In the new unedited flights, Mandalore’s ridges appeared 0.50 seconds before that sample and Tatooine’s buildings appeared 0.53 seconds before it. Both recordings show the artwork and real terrain together. The zoom check found zero contractions over 1% during either measured approach. Both flights returned to the cockpit after touchdown. All 412 Java tests, 102 tooling tests and the eight-rider delayed-load and restart rehearsal passed. The local restart verified the exact build.

Next, check the dissolve from a passenger seat on a night arrival.

## Smooth planet enlargement (2026-11-23)

Local development runs `dbf34d94e332`. The original planet icon briefly shrank as the client received a new size every four ticks, then jumped forward as its fade began. The client now finishes three longer blends along the approach curve before the fade. The moving camera carries the ship through the icon into the terrain reveal.

The frame diagnostic tracked landmarks in the original artwork throughout the same two seconds of each unedited U-wing approach. Both old recordings had eight contractions over 1%. Both new recordings had zero. Peak growth per 1/60 second fell from 12.14% to 3.73% for Mandalore and from 10.43% to 3.03% for Tatooine. Both flights landed. All 412 Java tests, 102 tooling tests and the eight-rider restart rehearsal passed. The restarted development server loaded the verified build.

Next, check the planet enlargement from a passenger seat on a higher-latency connection.

## Hyperspace timing, planet fade and combat chat (2026-11-23)

Local development runs `e465c4b4f20c`. In two unedited vanilla U-wing flights, the star stretch overlapped the return to the cockpit and the destination icon appeared during braking. Both routes used the same exterior pass. Each original icon faded once against the crew’s starfield, with destination terrain first visible in the landing shot. The recordings retain the native world switch and cockpit handoff.

On the previous Tatooine pass, the client’s rendered opacity rebounded from 13 to 249 out of 255. The text display interpolated its opacity as a signed byte. Both corrected fades decreased through the midpoint without rebounding. The client also reproduced the bare combat-lock notice and then displayed `ᴍᴀɴᴅᴏᴍᴄ » Hyperspace is locked during combat.` in the shared error style. Ordinary player chat retained its own name and separator.

All 412 Java tests and 102 tooling tests passed. The eight-rider Paper rehearsal held for a delayed passenger, rejected camera and movement changes, restored the original seats and charged the ship once. It also passed interruption and restart recovery. The local dev restart verified chat presentation, hyperspace, cantina placement and the exact-build knowledge bundle.

Next, playtest the shared sequence from a passenger seat on a higher-latency connection.

## Tatooine approach background (2026-11-23)

Both directions use the original flight and camera paths. A vanilla client recording showed sand and buildings through Tatooine’s fading icon even with opaque starfield glyphs. The Tatooine panels now have a solid, crew-only backing above the sand for the duration of the space shot. The return-flight probe checks the backdrop and the ship’s position at the reveal. Next, check this view from a passenger seat at a clan landing pad.

## U-wing spectator seats and camera motion (2026-11-23)

A vanilla client showed all eight U-wing seat armor stands before the change. The ship now suspends its empty mount helpers for both halves of the cinematic and restores them on touchdown or interruption. The destination model takes the landing heading before the cockpit camera attaches. Each moving camera receives a full-precision position and orientation every tick with three ticks of client interpolation. A matching client rehearsal showed the U-wing hull and cockpit with the seat helpers gone, including after the planet switch. In the same two-second landing pan, frames with less than 0.01 degrees of view rotation fell from 44 of 72 to 13 of 73. The eight-rider Paper rehearsal checked the renderers and the original seat assignments. Next, judge the motion with a U-wing passenger on a higher-latency connection.

## Cockpit hyperspace and planetary approach (2026-11-23)

The takeoff camera returns each rider to their assigned cockpit view. A starfield stretches through the jump and a destination globe fills the approach before the camera follows the ship down. The vanilla loading panorama uses the flight starfield. A vanilla X-wing client rendered the flight to Mandalore. The eight-seat U-wing rehearsal exercised distinct viewpoints, spectator exit and target changes, a delayed client and exact seat restoration. Next, judge the cockpit transition with a crew playing over a higher-latency connection.

## First-join speeder and hotbar (2026-11-23)

New players receive the Training Lightsaber, 74-Z Speeder Bike and E-11 in the first three slots. Dewback Legs take slot 4, the four stone tools take slots 5–8 and plasma cells take slot 9. The handbook and planting supplies fit in the main inventory.

The build passed 410 Java tests and 102 tooling tests. A disposable Paper server passed 49 starter-kit checks, including the slot order, equipped robes, preserved belongings, whole-kit retry and once-only delivery. Next, try the 74-Z from slot 2 on a fresh development account.

## Ground clearance and hyperspace star tunnel (2026-11-23)

The U-wing menu separates the cockpit from its two banks of numbered passenger seats. A vanilla client showed the missing-torpedo and recharge messages for two seconds each. Cockpit stats yield throughout a blaster reload. The native test boarded the gunner and all six passengers through their individual menu slots. All occupied seats block personal ranged weapons. Boarding preserves the model’s cockpit and hull height. On both temporary pads the X-wing and U-wing rested at the surface after boarding and touchdown. A vanilla X-wing client rendered the star tunnel on Tatooine and Mandalore and returned to its cockpit. The eight-rider rehearsal checked seat assignment, fuel, delayed world loading and crew-only tunnel visibility. Next, play the route with a passenger on a higher-latency connection to judge the handoff.

## Ship stats and landing cameras (2026-11-23)

Two X-wing jumps in the dev log timed out after the world switch. Hyperspace now waits for a client round trip after destination camera tracking and chunk delivery. The X-wing and U-wing lift vertically in landing configuration, transition to flight and accelerate through a curve. A full ship pays one fare. Both menus have pane borders and the galaxy chart uses the original planet positions. Vehicle items list all four stats, including the TIE fighter’s local-only capability and the U-wing’s 36 BPS maximum. A vanilla 26.1.2 X-wing pilot saw the camera and ship on Mandalore and returned to the cockpit. The eight-rider Paper rehearsal exercised the withheld client reply, a blocked return, exact crew seats and a single ship-tank debit. Next, play the U-wing route with passengers to judge the wing and gear timing.

## Vehicle rhydonium and hyperspace (2026-11-22)

The 74-Z, X-wing, TIE fighter and U-wing carry persistent rhydonium. Starships can jump between the temporary Tatooine and Mandalore ports and to an eligible clan home. First arrivals stay in the Mos Eisley cantina after the resource pack loads. Players can click the invitation to enter the tutorial. Admins use `/vehiclefuel` during the playtest. See [vehicle fuel and hyperspace](features/vehicle-hyperspace.md).

The fuel release was activated and its cantina location verified on local development after a stopped backup. The build passed 407 Java and 102 tooling tests. An eight-rider Paper rehearsal verified a delayed world-load acknowledgement, exact seat restoration, one fare, interruption recovery, restart, recall and redeployment. The drill, pump, fuel sales, permanent spaceports and Ilum route await later work. Next, fly the route with a client to judge both camera transitions and the landing approach.

## Tatooine NPC placements (2026-11-22)

Bossk, the Gamorrean Guard, the Twi’lek and M4-ND use their recaptured positions and facings. Quarren and the Twi’lek now stand apart. The three brown dialogue Jawas stand two blocks apart in a triangle around the same center. They face inward at rest and turn toward nearby players. Right-clicking each Jawa still gives its own dialogue.

M4-ND and C0-M5 face each other by default, as do Bossk and Boba Fett. All four turn toward nearby players and return to their idle directions when the players leave. The Rebel Pilot, Boba Fett and C0-M5 retain their captured Tatooine positions. C0-M5 also supports relative placement for older configurations.

A Paper rehearsal with a moving player verified that all three Jawa heads follow the player and that both pairs turn toward the player and return to their partner. All 405 Java tests, 102 tooling tests, and 73 native Jawa checks passed. The placement check found all eleven selected NPCs on Tatooine and the seven shop Jawas and three massiffs on Batuu. Next, playtest the two-block Jawa spacing on dev.

## First-join starter kit and Tatooine placement (2026-11-22)

New players receive 64 Dewback Legs, 64 dirt, 16 grass blocks, all 11 items in the vanilla saplings tag, and a blue Training Lightsaber with four base melee damage. Desert Robes equip on delivery. Existing armor stays equipped and the corresponding robe goes into storage. The once-only marker and full-inventory retry still apply.

The development build passed 403 Java tests and 30 native Paper checks. The latter exercised first-join delivery, the catalog food and saplings, armor slots, post-refresh saber damage, occupied slots and atomic retries. The Rebel Pilot and Boba Fett are at their captured Tatooine positions in the local development world. The remaining captures are recorded above.

## Full Rhydonium barrel texture (2026-11-21)

The full barrel uses the approved 32-pixels-per-block artwork for its held and placed model and both translucent placement previews. The published-pack build strips image metadata. Its decoded pixels match the approved artwork, and the other 1,329 entries match the previous dev ZIP byte for byte. The pack tooling suite passed with eight environment skips. Next, inspect the full barrel on dev after reconnecting.

## Barrel front orientation (2026-11-21)

The north UV of the Rhydonium model contains the orange front panel. The shared placement plan now snaps the panel toward the placer for every fuel level. Existing barrels retain their saved yaw. The dev-copy rehearsal passed 77 checks, including the orange face direction on each preview and placed barrel from all four sides. Shared development is running the checked `de9c14151e0d` build. All 68 live checks passed, including the four facings on preview and placement. The full Java build passed 403 tests. Next, collect player feedback on barrel placement.

## Private oversized-block placement preview (2026-11-21)

The Rhydonium Barrel now uses the durable custom-block placement flow, the archived upright two-cell mount and the five existing fuel models. Aiming and clicking evaluate every occupied cell against obstructions, reservations, borders, territory and clan permissions. The player's private display uses translucent blue or red versions of the placed model.

A two-player Paper rehearsal compared preview and placed transforms, checked the upper-cell obstruction and exact hand retention, and traced the entity spawn packets. The observer received the installed barrel alone. A wider footprint also rejected its claimed outer cell. See [placement preview](features/placement-preview.md).

Shared development runs feature commit `a8c20cbf22fb` with its 11 local clan and terrain classes preserved. After a warned restart and stopped backup, both native test players completed 42 live checks. The owner received the private preview spawn and the observer received the permanent barrel spawn. The test verified exact pose, tint transitions, blocked inventory retention, placement, recovery and cleanup. The one-shot probe disabled itself and its JAR was removed. The anonymous resource-pack download matches SHA-1 `aa35a24d2dc6cd56deae9c30d76837a33055a3d6`.

The staged build passed 402 Java tests, 95 tooling tests (seven additional environment skips), and 51 dev-copy checks including the foreign claim boundary. Next, collect player feedback on the preview's visibility in game.

## Electrum Dust smelting (2026-11-18)

One Electrum Dust now smelts into one Electrum Ingot in a normal furnace.
The regular and deepslate Electrum Ore recipes still smelt intact ore into
ingots. The recipe guide prefers the dust recipe, and M4-ND covers both paths.

Development ran `b24c112964d0` with the verified Electrum pack. The native
Paper checks covered furnace output and consumption, intact ore smelting, and
ordinary lapis rejection.

PR #84 promoted the same source tree to production as `ce3c94650998`. After the
in-game warning and a clean stop, the stopped-world migration applied and read
back all 20,528 ore replacements, preserving 3,354 frozen originals and retaining
backups. Startup verification covered the 146 managed paths, the matching
Electrum pack, and the exact 410-source M4-ND knowledge bundle. Representative
acquisition and Fortune answers passed. Next, check the block appearance in a
Minecraft client during normal play.

## Electrum storage textures (2026-11-18)

Electrum Dust Blocks and Electrum Ingot Blocks share the original 32 × 32 gold
storage face in the world and inventory. Their names, crafting and power
behavior remain distinct. The pack regression and pinned client model routes
verify the shared texture. All 400 Java tests pass. Tooling ran 101 tests with
seven environment skips.

Development runs `399327383d31`. Paper restarted after the 30-second warning
and a stopped backup, then loaded the exact 410-source M4-ND bundle and the
hash-verified published pack. PR #80 merged the checked source into dev.

PR #81 merged the identical source tree into main as `a8668c59d4e8`.
Production CI, pack publication and upload passed. Independent readback verified
all 146 managed paths, the exact 410-source M4-ND bundle and the anonymous pack
download. The later Electrum Dust smelting release above superseded this
queued build and activated the pack using a fresh, stopped production snapshot.

## Unified Electrum circuitry (2026-11-18)

All sixteen original English names containing the old circuit material now use
Electrum. One Electrum Dust stack serves circuit recipes, wiring, gold armor trim
and enchanting. Old native dust converts at its existing quantity. Wires return
the same material when broken, and compacted dust blocks unpack into dust. Intact
Silk Touch ore remains the furnace source for ingots.

The pack assigns four gold wire brightness levels using native geometry for all
sixteen states. Circuit accents, the dust sprite, and spark frames are 32 × 32.
The particle shader compiled and linked against the existing pinned client.
Disposable Paper passed 2,834 assertions, including crafting, mining, wire power
and drops, protected placement, enchanting, and armor trim.

Development runs `e30fefe0b32f` with the matching public pack pinned. The
30-second in-game warning, stopped backup, and restart completed. Paper startup,
the deployed file hashes, and the 410-source M4-ND bundle verified. All 396
gameplay and four access tests passed. Tooling ran 100 tests with seven skips.

Next, reconnect with the updated pack to visually check the wire, sparks, and
enchanting slot in the client.

## Electrum slot and wiring (2026-11-18)

The enchanting slot uses the actual 32 × 32 Electrum Dust silhouette in gray.
Electrum Dust places ordinary redstone wire and pays one dust per successful
placement. Both wire sources share the gold wire and spark palette. Electrum
Dust is no longer a furnace input for ingots. Silk Touch Electrum Ore and its
deepslate variant still smelt into an ingot.

Disposable Paper passes 2,828 assertions, including native placement, power,
drops, cancellation, regular ore yields, enchanting, and both new recipes.
The pinned terrain and particle shaders compile and link. The build passes all
396 gameplay and four access tests. The 98 toolkit tests pass with seven skips.

Development runs `765c0a6a1573` with the matching public pack verified and pinned.
The scoped config and JAR hashes and exact-build M4-ND startup passed after the
30-second in-game warning, stopped backup, and restart.

Next action: reconnect with the updated pack to check the slot hint and wire colors in the client.

## Gameplay feedback and C0-M5 leaderboard (2026-11-18)

The development branch contains the gameplay, economy, clan, UI, resource-pack
and C0-M5 updates from playtest feedback. Electrum Dust is a 32 × 32 asset and
both ore variants drop exactly one dust even with Fortune III. Disposable Paper
passes 2,819 gameplay and enchantment assertions and 38 encounter assertions.
A separate clan probe covers actual /msg and /r packets, the foreign clan menu,
alliances, and piston protection and wilderness restoration. The frozen-world
terrain rehearsal preserved 3,141 original snapshots and verified 20,616 intended
block changes over 218.9 million checked states. All 396 gameplay, four access,
45 Discord Worker and 97 tooling checks pass, with seven tooling environment skips.

Development runs `d56a3f4574fb` with the matching published and pinned resource pack.
After the full 30-second in-game warning and a clean stop, the backed-up terrain
migration applied 20,616 block changes. Paper startup, the scoped files and the
410-source M4-ND knowledge bundle verified. GitHub Server checks passed. Production
Minecraft remains on its current release.

C0-M5's additive D1 migration and Worker update are active. Discord registration
has the Credits, Player Kills and Ilum Time choices and no global or guild /baltop.
Both bridges report fresh data. All three boards are available for Development.
Its Ilum board currently has no recorded entries. Production provides Credits
until its Minecraft bridge is promoted. C0-M5 has Manage Nicknames and will set
the verified IGN for new links. A fresh live link was not performed during rollout.

Next action: client-playtest the development pack and complete one new Discord link.

## C0-M5 join/copy polish requested during playtest (2026-11-18)

The first checked rollout is active on development and PR #77 is merged. The dev-to-main release is open as PR #78 and has not been activated. The owner requested the preferred invite https://discord.gg/bruuZCG5Pk, Discord blue in chat and the hologram, no deployment labels in player instructions, and codes that are both shorter and copyable. New codes use eight unambiguous Base32 characters with the existing expiry/throttle and backward compatibility for outstanding old codes. Added real join, code-copy and full-command-copy client events, including clickable M4-ND invite answers. All 40 Worker tests, 390 gameplay/integration plus four access tests, and 95 tooling checks pass (six existing environment skips). Copied Batuu passes 20 native checks including real OPEN_URL and both COPY_TO_CLIPBOARD client packets. Tickets now use durable short numbered names such as support-001 and bug-report-002; migration 0003 is applied. Next action: deploy the checked follow-up to development and include it in the queued main-server release.

## C0-M5 hosting and both-server activation in progress (2026-11-18)

The owner approved all seven explicit two-way mappings (Mando Studios, Server Mod,
Build Team, Creator, Mandalore, Marshal, Warrior), Mando Citizen as default, activation
on both servers, and the production Minecraft-hosted Gateway connection for Online,
DM relay and join auto-role. Cloudflare free Worker/D1 is provisioned and authorized;
the existing Discord application routes signed interactions to it, with legacy ticket
controls retained. Four new cosmetic rank roles were created with zero permissions.
C0-M5’s bot username, guild nickname and matching rendered silver-droid avatar are
applied to the existing bot. The Developer Portal application name is also C0-M5, with its saved name verified through Discord’s application API. No token reset
or incoming-webhook changes occurred. Old MySQL refused read-only login (1045), so no
legacy link ownership has been inferred or imported.

The owner additionally requested C0-M5 as a linking NPC near M4-ND, transparent M4-ND
text backgrounds, a one-time 5,000-credit production linking reward, and M4-ND Discord
guidance. Added a pinned signed silver TC-14 skin, exact head renderer, safe supported
placement five to ten blocks from M4-ND, existing private proof on right-click, and
atomic credit/reward receipts. Verified an existing non-expiring guild invite and
added exact local guidance for joining, linking, rewards, sync and tickets. Both server
bridges now use distinct credentials, shared rank intent with durable per-server ACKs,
and separate status/baltop snapshots. Steady-state rank polling avoids unnecessary
link-row writes. Production alone runs the separate JDA 6.7.0 Paper Gateway plugin.

Verification so far: 38 Worker tests pass; 388 gameplay/integration and four access
tests pass. Disposable Paper passes six HTTPS reconciliation stages with durable
rank receipts; the expanded fixture also checks repeated link-payout delivery and a ledger reload. A second disposable Paper instance loads the real Gateway dependency,
authenticates the existing bot and observes Gateway READY/Online, then stops cleanly.
Copied Batuu passes 16 native checks for both droids, clear supported placement, hologram spacing, transparent backgrounds, signed silver skin, real right-click proof invocation and exact M4-ND Discord answers. All 95 tooling checks pass (six existing environment skips). Worker migration 0002 and the updated
Worker are deployed; live Minecraft runtimes are not yet changed. Next action: finish
native spawn verification, then roll out the checked build to dev and production
through the normal promotion, backup and restart workflow.


## C0-M5 rollout verified on development and production (2026-11-18)

PRs #77 and #79 integrated the Discord linking updates into dev, and PR #78
promoted them as `30e633c0678b`. A checked restart activated the exact production
build and its 405-source M4-ND knowledge bundle. Development ran `4120bec0f04c`
after a backed-up, scoped deployment. Both servers acknowledged a real account
link, and production verified one 5,000-credit reward. The production Gateway
reported ready and online. Copyable one-use codes and numbered ticket channels
were verified. Next, client-playtest linking and copy actions alongside M4-ND's
Discord help. Follow the shared-server warning in the
[production runbook](production-workflow.md) before any restart.

## Cloudflare account connected in browser; deployment authorization pending (2026-11-18)

Verified the owner is signed into the intended MandoMC Cloudflare account in the
Mando Chrome profile and pinned the ignored deployment configuration to that account.
All 27 Worker tests pass and the exact prepared hosting config bundles successfully.
Opened the official Wrangler consent page with only user/account read, Worker-script
write, D1 write and required background access. The computer-use confirmation policy
requires owner approval for this new app access; approval was requested and no
Authorize button has been clicked. No Cloudflare resources, billing plan or Discord
settings changed. Next action: after owner approval, authorize Wrangler and provision
the bot's free Worker/D1 service using the private prepared configuration and secrets.

## Original Discord token recovered and verified (2026-11-18)

After the owner authorized a laptop file search, located the original MandoBot
project and its private environment file. Recovered the existing token into ignored
owner-only local configuration and verified it through read-only Discord identity,
guild and channel requests. It authenticates as the same application previously
inspected in the Developer Portal. Verified the original panel's `ticket_select`
control, all four category values and existing global link/players/baltop commands.
No token values or database credentials were printed or committed. The original
project, its environment and its uncommitted ticket/main/requirements changes are
unchanged. No credential reset, command registration or live Discord write occurred.

Both GitHub Server checks passed for implementation plus discovery checkpoint
6ec24b3, and exact-commit packaging/knowledge verification passes. Cloudflare CLI
is not authenticated; no hosted resources have been provisioned. The private prepared
Worker config includes the verified existing IDs with an empty rank mapping.
Live hosting and guild smoke checks remain pending. Next action: connect the owner's
Cloudflare account and provision the free Worker/D1 service using the recovered token.

## Existing Discord configuration collected (2026-11-18)

Read-only inspection of the owner's signed-in Discord and Developer Portal verified
the existing MandoBot application, matching bot account, MandoMC guild, staff/Citizen/
Linked role IDs, Tickets category, ticket-log channel and original ticket panel.
Saved the verified IDs, public key and a prepared Worker configuration only in
ignored owner-readable `.local/discord/`. Both the application webhook endpoint
and Interactions Endpoint are blank; all three Gateway intents are already enabled.
The bot's existing highest role has Administrator and is above the staff/link roles.
No settings, credentials, roles, messages, channels or webhook URLs were changed.

The role list does not contain Warrior, Marshal, Mandalore or Creator. Keep rank
mapping empty until the intended mappings/role creation are selected. The existing
token cannot be viewed again in the Developer Portal, and no reset was performed;
the owner was asked for the original private `.env`/hosting configuration location.
Cloudflare account/database setup and live guild checks remain unfinished.

Draft PR #77 contains the implementation. Both push and PR Server checks pass for
8993307; publication and production upload were skipped. Next action: recover the
existing token from the owner's original private bot configuration without rotating it.

## Discord bot and bidirectional ranks implemented (2026-11-18)

On `bilal/discord-bot-sync`, recreated MandoBot's link/baltop/players/ticket behavior
inside `discord-bot/` for Cloudflare Workers/D1. Added optional Gateway companion for
ordinary DM relay, join auto-role and presence. Reused the original ticket component
IDs and supported adoption of old ticket channels in the configured guild/category.
The original source has no custom webhook contract; existing incoming webhook URLs
are untouched. The same Discord application/token can be reused, but the old MySQL
backend is not silently replaced or imported.

Minecraft `/discord` issues one-use, ten-minute account proof. The outbound bridge
uses native CreditLedger snapshots and RankService writes, explicit matching role
mappings, durable reconciliation intent, snapshot checks, bounded batches and retries.
Both rank directions include offline UUIDs, preserve unrelated memberships and never
change operator status. First link uses Minecraft's baseline. Integration defaults
off; private credentials are excluded from source and deployments.

Verification: 27 Worker tests and six companion tests pass. Java reactor passes
383 gameplay/integration tests plus four access tests. Tooling passes 95 checks
(six pre-existing environment-dependent skips), and the 1,196-entry resource pack
build passes. Wrangler 4.164.0 bundles successfully; a real local Cloudflare runtime
applies the D1 schema and verifies authenticated code/snapshot/sync routes. A disposable
Paper 26.1.2 / Java 25 fixture passes six HTTPS stages for native offline rank persistence,
managed-only merge, stale response rejection and outage recovery. Discord API calls
are mocked; real guild role hierarchy, permissions, linking and tickets are not yet
verified. CI includes the new bot checks. Public command notes and feature guidance
are included in the exact-build M4-ND knowledge bundle.

No Cloudflare resources, live Discord settings/roles/messages, production server files
or webhooks were changed. Live activation needs the owner's Cloudflare account,
Discord app credentials and approved guild/role/channel IDs. Next action: configure
the Worker and verify one non-staff rank mapping with the existing Discord application.

## Workbench recipe discovery and production coal migration verified (2026-11-17)

The Workbench recipe keeps five Durasteel, two Agrinium, one Circuit Board and
one Smithing Table. It appears under Lightsabers and Tools in `/recipes`, and
`/recipes saber_workbench` opens it directly. Native checks verified ingredient
consumption and output pickup at a regular crafting table. PRs #73–75 integrated
the combined release into dev, and PR #76 promoted it to `main` as `14935f2`.
The production upload verified 141 managed files and the matching pack and
404-source knowledge bundle.

A fresh stopped production snapshot passed the terrain audit over 217,055,232
block states in 2,208 chunks. The separate migration added 33,652 coal blocks
across Hoth, Mandalore, Naboo and Tatooine. All 16 region files and the restoration
overlay were installed and read back, with source-region backups retained.
The audit preserved 3,301 frozen originals and verified claims and territory
hashes. The November 17 handoff recorded the files ready for the owner's
restart.

## Single-mob spawner speed deployed to development (2026-11-17)

Combined cages now spawn one creature per due time and reduce the delay by their combined count, rounded up to a server tick. The shared nearby cap remains six. Default waits are 30 seconds at 1×, 15 at 2×, 7.5 at 4× and 0.5 at 64×. Combining shortens the pending wait; loaded counts use the same rule, and blocked attempts do not accumulate catch-up spawns. Preview/block refresh remains once per second while due times run at server-tick precision. The Java build passes 383 tests, all 95 tooling checks pass, and Paper passes 90 native checks covering exact delays, accelerated pending timers, no early spawns, single-creature cycles, the unchanged cap and prior stacking/recovery rules. The final combined build passes ten actual-JVM-restart checks, including tick-precision scheduling and saved count holograms. Development now runs the clean tested `02b0068` artifact after a complete stopped-runtime backup, one-class/one-guide-config scoped deployment and normal restart. The newest workbench title/Mace-style corrections are preserved. Startup verifies the exact JAR/config and 404-source matching knowledge; all 13 unrelated binaries, server property values, private credential, original snapshots, coal overlay, datapacks and pinned pack remain unchanged. No probe is installed on shared development; production is unchanged. Next action: client-playtest the faster single-creature cadence with a combined cage on development.


## Compact workbench titles and Mace style refresh deployed to development (2026-11-17)

The hub and all three native workbench screens now use short dark-gray titles: Saber Workbench, Saber Crafting, Saber Styles and Saber Enchanting. The 26.1.2 stonecutter client caches options by input material; all sabers are shields, so a recipe-cache update alone can leave Mace with no styles. After filtered recipes, the adapter now refreshes only the client input slot through empty and back to its authoritative contents. No server inventory mutation or ingredient consumption occurs. Mace offers both Revan redeemed and Vernestra Rwoh styles.

The full Java build passes (379 gameplay plus four access tests). The strengthened native regression reproduced the empty Mace list with the previously deployed adapter, then passed 2,764 assertions with the fix. Checks replay actual outbound recipe/inventory packets using the pinned client cache behavior, switch Mace/red/green/Mace inputs, verify client/server index agreement, select both purple outputs and take a real result while preserving name/enchantments. All four titles are checked for exact text, dark-gray color and native-font width, including Survival/staff navigation. The existing enchantment/lore/anvil/combat suite also passes. The newer independent stacked-spawner release already on development is integrated unchanged. Development now runs the exact native-tested `feef448` build after a complete stopped-runtime backup, two-class scoped deployment, one merged title config and normal restart. Startup verifies all four live titles, matching bundled 404-source knowledge and no errors; all unrelated binaries, private credential and the active verified pack are preserved. PR #74 contains the source; production is unchanged. Client visual confirmation remains pending. Next action: reopen the Workbench on dev and client-playtest its compact titles and Mace style choices.
## Spawner combining deployed to development (2026-11-17)

Shift-right-click with matching spawners combines the held stack into a placed cage, up to 64, preserving excess in hand. Holograms use the persistent count; pickup returns the full amount. Each cycle attempts one creature per combined spawner while retaining the shared nearby cap. Transfers defer until interaction protection finishes and recheck clan permission, reach and held items. Development now runs the clean native-tested `ee1e7a6` build after a full stopped-runtime backup, scoped JAR/four-config merge and normal restart. The build passes 383 Java tests and all 95 tooling checks. Native Paper passes 55 transfer, duplicate-click, permission, overflow, migration, live spawn-cap and full-recovery assertions; an actual JVM restart passes nine saved-count/hologram checks. The newer workbench/menu/lore correction is preserved; only five owned spawner class entries changed. Startup verifies the exact JAR/configs and 404-source matching knowledge. All 13 unrelated binaries, server property values, private credential, 3,141 original snapshots, coal overlay, datapacks and pinned pack are unchanged. No probe is installed on shared dev; production is unchanged. Draft PR #73 contains the combined spawner follow-up. Next action: client-playtest combining a held stack inside your own claim and recovering the full amount.

## Workbench button fixes and bottom enchantment lore deployed to development (2026-11-17)

On `bilal/saber-workbench-menu-fix`, fixed the real-player workbench failures: native workstation titles are now assigned through MenuType builders before opening, and session ownership is registered before InventoryOpenEvent so staff Creative can use the transient workbench screens. Ordinary physical storage remains blocked in staff mode; cancelled opens clean up session ownership. Menu transitions and session matching use stable holder/container identity.

One shared enchantment-lore formatter now puts applied vanilla/custom enchantments beneath original equipment descriptions and controls, with one separator and stable ordering. The old Jetpack-only formatter migrates into this footer. Item badges, player notes, renames, enchantment data and deliberately hidden enchants are preserved; removing enchants restores original lore and hide flags. Style previews use the same footer. Book notes precede the final enchantment explanations and multiple effects have clean spacing.

The full Java build passes. The isolated Paper regression passes 2,721 assertions, including actual inventory-click packets for Craft/Style/Enchant in Survival and staff Creative, workstation session validation, blocked staff chest access, original inventory restoration, equipment/book footer ordering, idempotence, legacy Jetpack migration and the existing native crafting/enchanting/combat scenarios. Development is running the exact native-tested `68d54ee` build after a complete stopped-runtime backup and normal restart. Startup is clean, matching bundled M4-ND knowledge contains 404 sources, and all unrelated plugin binaries, the private credential and the active resource-pack bytes are preserved. The newer deployed spawner-preview release is included. PR #74 contains this fix and its code checks pass. Next action: reconnect and client-playtest the three workbench buttons and bottom enchantment lore.

## Spawner appearance follow-up verified (2026-11-17)

Placement hints explicitly allow unclaimed Wilderness and the player’s own clan claims. Spawner items and placed blocks clear the native pig; matching miniature creature rigs rotate inside cages with gold `1x Massiff`, `1x Dewback`, `1x Bantha` and `1x Jawa` holograms. Existing items/blocks migrate while keeping identity and custom names. Inert, unsaved previews clean up on break, chunk unload and shutdown. Herd scaling now applies only to actual horse-based animals, preserving cosmetic miniature scales.

Development now runs the native-tested `3869f83` release, preserving the newer Saber Workbench source. All 383 Java tests and 95 tooling checks pass. The focused disposable Paper probe passes 68 assertions for all models/labels, item/block migration, name/count preservation, repeated tracking, chunk lifecycle, pickaxe removal, own-clan placement and final cleanup. An actual JVM restart passes the same 68 assertions again with healthy clans and cleaned synthetic state. The probe explicitly tickets its arena and removes its synthetic clan before shutdown; early runs exposed retained test-state and chunk-loading mistakes, which are corrected. Exact-build M4-ND knowledge covers 404 approved sources. The clean stop, full runtime backup, scoped deployment and normal restart are complete. Only nine owned class entries and four three-way-merged configurations changed. Startup confirms the exact JAR/config hashes and matching knowledge marker; all 13 unrelated binaries, server property values, private credential, 3,141 original snapshots, existing coal overlay, datapacks and pinned resource pack are unchanged. No probe was installed on shared development, and production was not modified. Draft PR #73 records this follow-up. Next action: visually check all four cage models and gold labels on development, including one placed inside your clan claim.

## Saber Workbench and enchantments deployed to development (2026-11-17)

Development is running the native-tested `361eb26` build after a complete stopped-runtime backup, scoped three-way configuration merges and a normal restart. The unified Saber Workbench replaces the prototype forge: native crafting, filtered saber styling and anvil-style enchanting; saber recipe pages show the Workbench station. Existing marked blocks/items, old material upgrades and saved recipe-book entries migrate. Styles retain enchantments, names, charge and repair history. The separate deployed spawner/event release and physical KOTH keys are preserved.

Sabers now use netherite attributes (8 damage, 1.6 speed), native Sharpness and full-critical throw damage. Endurance/Recovery I–III are native books available from the approved table pool and Voting/KOTH crates. Charge constantly regenerates; Recovery increases the rate and Endurance reduces consumption. KOTH also awards Mending I, which stays outside tables. Fishing enchants are removed. All enchanted books have rarity/Enchantment texture badges and explanations. Operator `/enchant recovery 5`, `/enchant endurance 5`, vanilla names, optional player targeting and level-zero removal work without changing survival caps.

Verification: the full Java build passes (379 gameplay plus four access tests), 95 local tooling checks pass with six optional-NBT dependency skips, and the isolated integrated Paper regression passes 2,679 assertions. This includes 300 real table rolls, native anvil XP/input consumption, style preservation, recipe migration, admin permissions/actual level-V effects, 11-damage melee and actual 15-damage throw contacts with intact returns. The hosted Enchantment-badge pack is published and anonymously verified against both hashes. Development startup confirms the exact JAR, 403-source matching bundled M4-ND knowledge, the new workbench/enchantment markers, all eleven unrelated plugin JARs and the private credential unchanged. The old recipe-book warning is resolved; final startup has no errors. PR #72 contains the implementation and required checks; this status-only update does not change the deployed code. Production is unchanged.

Next action: client-playtest crafting, styling, book combinations, crate previews and `/enchant recovery 5` on development after loading the new pack.

## Spawners and gameplay feedback deployed to development (2026-11-17)

Development now runs the tested `f613fe2` build from draft PR #71 after a clean stop, full runtime backup, scoped deployment of the gameplay JAR and ten three-way-merged configurations, and a normal restart. Spawner shops/blocks, single-or-stack gray purchases, physical KOTH keys/global chat, the five-minute palace exit, actual decoration names, Durasteel enchanting-table crafting, filtered saber stonecutting and player melee/gun XP are ready for playtesting. The resource pack is unchanged.

The fresh stopped-world migration installed all 33,734 coal blocks: Hoth 2,125, Mandalore 12,503, Naboo 12,053 and Tatooine 7,053. Its strict audit again compared 217,448,448 block states across 2,212 changed chunks, preserved unrelated NBT and all 3,141 immutable original snapshots, and retained the separate coal restoration overlay. Full rollback backups and migration receipts remain private. The initial attempt safely rolled back because a preservation assertion treated Paper's rewritten properties timestamp comment as a setting change; the corrected deployment compares actual property values and completed successfully.

Live verification confirms the exact JAR, all ten installed config hashes, seven gray NPCs, physical KOTH mode, a 300-second palace exit, healthy gameplay startup and the exact clean-build M4-ND knowledge marker (398 approved sources). All 13 unrelated binaries, server property values and the private credential are unchanged; no verification plugin is installed. This follows 384 Java tests, 95 tooling/map checks, 252 native gameplay assertions and ten actual-restart assertions. Production was not modified. Client appearance and balance remain for owner review. Next action: playtest the new shops, spawners, event rewards, XP and saber choices on development.

## Spawners, XP and gameplay feedback verified locally (2026-11-17)

On `bilal/spawners-event-fixes`, the former Minerals gray Jawa is Spawners, ordered Massiff/Dewback/Bantha/Jawa at 100k/150k/200k/300k credits. Persistent themed spawners work in Wilderness, including a narrowly scoped Hoth spawn; pickaxes recover them and nearby caps bound population. Gray purchases buy one item or a shift-left-click stack without closing, with proportional prices and existing durable escrow. KOTH broadcasts victory and immediately delivers a physical key, retains full-inventory mail and preserves older virtual keys. Jabba removes mobs immediately and keeps occupants/caches/open gates for a scheduled five minutes before extraction/reset. Decoration messages use the saved name; enchanting tables accept Durasteel; saber stonecutting shows only compatible choices with identical client/server ordering. Player melee and actual WeaponMechanics gun kills award configured native XP; environmental kills/despawns do not.

Verification: 384 Java tests and all 95 tooling/map checks pass. The disposable Paper fixture passes 252 assertions covering real E-11 kills, all six saber families with packet round-trips, shopping failures, global KOTH chat, immediate/saved physical keys, Hoth spawn scoping, actual palace mobs/gates and its 6,000-tick cleanup task. An actual JVM restart passes 10 spawner persistence/tracking checks. Socket-free actors use destination-local instances for event eligibility and explicit observer login permissions; no live-player tests were performed. The unchanged pack builds with its existing SHA-1. Public handbook/acquisition/droid notes and the approved knowledge source area are updated; exact-build knowledge packaging checks pass.

The backed-up private coal migration adds 33,734 blocks across all four resource planets (Hoth 2,125; Mandalore 12,503; Naboo 12,053; Tatooine 7,053). A strict audit compares 217,448,448 block states in 2,212 changed chunks, proves every intended replacement and unrelated NBT preservation, and verifies all 3,141 frozen original files remain byte-identical. A separate immutable overlay preserves the new coal during restoration. Native relighting/startup passes after clearing the pinned Starlight light-state metadata together with its arrays. A completed migration is idempotent and every changed region is backed up.

No live server, production deployment or world migration was performed. The source and matching map migration are ready for development staging; client appearance, gameplay feel and prices remain for owner playtesting. See [feature](features/spawners-event-feedback.md). Next action: stage the tested branch and a fresh stopped-world coal migration on development.

## M4-ND specialist release uploaded to production; restart pending (2026-11-17)

The user requested production promotion after verification. PR #68 merged the tested dev release to main `a82b503`. Its main build, exact-release knowledge checks, versioned pack publication and pinned-SFTP upload succeeded. Independent readback verified all 131 managed files against the checked CI artifacts/source, the complete clean 387-source bundled knowledge against that exact commit, byte-identical native-tested gameplay classes, owner-only credential permissions and the anonymous pack download. Pack bytes remain unchanged from the previous production release. Managed-file rollback backups are retained; no player/world migrations were performed.

The staged release includes the offline gameplay encyclopedia, material/ingredient links, mob/weapon statistics, live own-balance/public-event answers, short supported follow-ups, and semantic MandoMC/Star Wars/Minecraft/droid-conversation boundaries. Unrelated requests redirect and invite in-domain context; mixed requests retain their supported part. Personal allowance is preserved for redirects/clarifications and maintained first-base guidance. `AGENTS.md` plus build/CI/upload checks require M4-ND knowledge freshness on every production push.

Verification includes 380 Java tests, complete CI tooling/pack checks, 59 full native scope assertions across 15 cases and 17 focused canon-data assertions. Production files are uploaded but not active: the exact new gameplay JAR is queued for the existing manual PebbleHost restart. No restart or reload was sent. Development remains on the native-tested `e341b0f` code. Next action: manually restart production, verify the exact-build bundled-knowledge startup marker and ask representative scope/gameplay questions before marking activation complete.

## M4-ND subject boundaries deployed to development (2026-11-17)

On `bilal/droid-topic-boundaries`, replaced unrestricted general knowledge with semantic MandoMC/Star Wars/relevant-Minecraft/conversation scope. Every generated reply uses a provider-enforced scope schema plus local validation. Outside or ambiguous payloads are discarded in favor of maintained redirect/clarification text; unclassified or malformed replies fail to existing written guidance. Mixed questions answer only their supported portion. Rejected topics clear follow-up context and refund the personal answer/cooldown while retaining actual shared token cost/global request spacing. Greetings, direct live answers and verified acquisition guidance remain quota-free.

The paired identity/menu text and current player/knowledge docs now describe the specialist boundary. All 380 Java tests pass; 92 tooling checks complete with the three existing optional-NBT dependency skips. The complete scope fixture passed 59 native assertions across 15 real-AI/player-delivery cases: Walmart/UW-Madison, fabricated-domain/instruction requests, lore without keyword hints, lore follow-ups, mixed requests, vanilla controls, droid humor, ambiguity and current server statistics. Another 17 focused native assertions verify the final canon-data correction. First-base questions use maintained beginner guidance, including unrelated university preambles, without consuming personal allowance. Development is running the native-tested `e341b0f` build after a clean stop, full runtime backup and scoped JAR/three-way-merged guide-config deployment. Its exact-build bundled knowledge and healthy startup are verified; all 13 unrelated binaries, server property values and the private AI credential remain unchanged. Production remains unchanged. Next action: client-playtest the specialist boundary on development using unrelated, lore, mixed and gameplay questions.

## Expanded M4-ND deployed to development (2026-11-17)

On `bilal/droid-expanded-knowledge`, added quota-free in-character greetings/farewells/thanks, general and Star Wars question routing, five-minute per-player follow-up context, and direct read-only own-balance/public-event answers. Builds now bundle hash-verified public knowledge for offline startup, including MythicMobs/WeaponMechanics sources. A generated encyclopedia preserves entity statistics and effective overrides, computes crate chances, links spawn rules to native encounter kinds, and improves material typos/acquisition links. Server mechanics still require verified release evidence.

`AGENTS.md` now requires knowledge upkeep on every production push. Packaged source/hash/coverage/commit checks run at build, in CI before retaining artifacts and immediately before upload, and in the local production CLI. Post-restart verification requires the matching bundled-knowledge startup marker. All 375 Java tests pass; 92 tooling checks complete with three existing optional-NBT dependency skips. Native Paper and real-AI outputs verify greetings without quota, own balance/public events, general knowledge, Star Wars lore, material typos, Massiff health/spawn/follow-up loot, E-11 base damage and Black Kyber probability. Native feedback fixed general-query false positives and raw biome identifiers; the final probability assertion was corrected to accept equivalent decimal percentages and Unicode spacing. Development is running the native-tested `aba84eb` build after a clean stop, full runtime backup and scoped deployment of the JAR plus one three-way-merged guide configuration. Startup confirms 386 approved sources, 4071 passages and 385 encyclopedia records bundled with that exact build, with no startup errors. All unrelated binaries, server property values and the private AI credential are unchanged. Production remains unchanged; client playtesting remains pending. Next action: playtest M4-ND on development using conversation, lore, material, mob and live-state questions.

## Full gameplay release verified live on production (2026-11-17)

The owner restarted PebbleHost after the approved PR #62 upload. Production is running the exact checked `8fad679` artifact: recipe search, the signed protocol-droid M4-ND with corrected beginner/acquisition guidance and build-pinned knowledge, KOTH equipment/Black Kyber, Jawa component trading and seven titled gray categories, staff-accessible Saber Forge, and Hoth vehicle placement/recall are active. Interplanetary vehicle travel remains deferred.

Active verification passed: healthy Java 25 / Paper 26.1.2-74 startup, gameplay/droid/readiness markers, the exact production JAR, all 131 installed managed hashes, the verified public resource pack, owner-only Groq credential and exact-build public knowledge cache (357 approved sources, 3813 passages). The release receipt is marked active. This follows 367 Java tests, 88 tooling checks, 70 native droid checks and 48 vehicle/restart checks, plus the earlier full gameplay/shop suites. Player-facing appearance and balance still need the owner's client playtest.

Startup deliberately added the seven missing fixed NPC category assignments and serialized `mobs/jawas.yml`. Review confirmed those seven additions were the only semantic differences. The original receipt, uploaded source and resulting configuration were backed up before recording the reviewed runtime hash; the running configuration was left unchanged. The same assignments are now explicit in source so future uploads do not trigger this rewrite. All seven categories are present exactly once, and the source matches production semantically. Managed rollback backups remain available; no player inventories or worlds were reset. Production history is synchronized into dev and hotfix through PRs #63–64; the separate vehicle-only draft #59 is superseded. Next action: client-playtest the released features on production, including M4-ND, gray-Jawa titles, staff forge and `/vehicle recall` on Hoth.

## Full production release uploaded; restart pending (2026-11-16)

The approved full dev promotion merged through PR #62 to production commit `8fad679`. Its checks, public resource-pack publication and checked upload passed. All 131 staged managed files match the deployment receipt; the production JAR differs from the native-tested dev JAR only in its exact-source knowledge manifest. The public pack download matches the checked artifact and retains SHA-1 `a3b671891cb225943edf916f2c5930926ac801eb`.

The existing Groq key is installed privately with owner-only permissions, and the exact production build's validated public knowledge cache contains 357 sources and 3813 passages. The previously unmanaged voting configuration was reviewed, backed up and adopted into drift tracking before the normal uploader applied the approved styling. Managed-file rollback backups are retained; no worlds or player records were changed by this release.

Verification: 367 Java tests, 88 tooling checks, 70 native droid checks and 48 vehicle/restart checks, plus the earlier full gameplay/shop suites. Upload and staged verification are complete; active startup verification is pending. The owner's approval includes restart, but the Mac is locked and the existing PebbleHost panel cannot be operated until it is unlocked. Next action: restart production through PebbleHost and verify the active JAR, startup markers and all installed managed hashes.

## Full production promotion approved (2026-11-16)

The owner explicitly approved pushing the full tested dev bundle to production and all necessary actions, including restart. This supersedes the earlier production hold. The release includes the gameplay upgrades, playtest fixes, M4-ND skin/guidance/build-pinned GitHub knowledge, staff forge access and Hoth vehicle recovery. The separate vehicle-only draft #59 becomes redundant after the full release.

Verification before promotion: 367 Java tests, 88 tooling checks, 70 latest native droid checks, 48 vehicle/restart checks and earlier complete gameplay/shops checks pass on dev. The only release-preparation code change updates the deployment verifier to recognize current and legacy travel-guide readiness messages; gameplay code is unchanged. Production activation is pending checked main upload, private credential/cache setup and an authorized normal restart. Next action: publish and activate the checked full production release.

## Build-pinned public droid knowledge deployed (2026-11-16)

On `bilal/droid-github-knowledge` (PR #60), M4-ND indexes 357 approved public GitHub files into 3813 bounded passages. Each clean JAR pins its exact commit and source hashes; only its own verified archive/cache is eligible. Modified builds, private/runtime paths, mismatched caches, unsafe redirects and oversized responses are rejected. Same-version caching works offline. Current handbook/configuration outrank historical notes; historical rollout sections are excluded. Exact acquisition, beginner, mining and death guidance stays deterministic, while broader questions use retrieved context with concise plain answers. Character, provider-free menus, quotas and FAQ fallback remain.

Verification: 367 Java tests, 87 tooling checks, unchanged resource-pack hashes and all 70 native assertions pass. Native checks include real GitHub retrieval/cache validation, version identity, off-topic refusal, exact coal/first-saber/beginner/mining/death answers, live AI answers about homes and repairs, the signed skin NPC and staff-forge inventory restoration. Development is running the exact tested artifact and prewarmed public cache after a full stopped-runtime backup and clean normal restart. All thirteen other binaries, server properties, the resource pack and Groq credential are unchanged. Production remains unchanged by the owner's explicit decision; vehicle-only hotfix #59 stays a draft. Next action: playtest M4-ND’s expanded gameplay answers on development.

## Droid, staff forge and Hoth vehicle feedback (2026-11-16)

On `bilal/droid-knowledge-skin`, removed provider branding from M4-ND’s menu, replaced his armor stand with a signed full-body protocol-droid mannequin, connected public recipe/acquisition data, added verified first-saber and beginner guidance, and allowed material-funded forge testing in Creative/Survival staff mode with normal inventory restoration. Added `/vehicle recall`, `/recallvehicle` and `/vrecall`, plus a scoped vehicle spawn on Hoth and rejection of cancelled bases before consuming the item. The reported lost speeder was on production; its owner already issued a replacement. No extra item was granted by this change.

Verification: 355 Java tests and 85 tooling checks pass. All 36 native droid/forge assertions and 48 native vehicle assertions pass, including the signed mannequin, exact coal/first-saber/beginner guidance, real AI identity, staff escrow restoration and an actual vehicle JVM restart. Development is running the exact tested JAR and three scoped config updates after a full stopped-runtime backup and clean normal restart. All thirteen unrelated binaries, every server property value and the Groq credential are unchanged. No probe is installed on shared dev. Production remains unchanged; a separate vehicle-only hotfix is being verified from current main. Next action: playtest the corrected droid and staff forge on development.

## Approved gameplay upgrades deployed to development (2026-11-16)

On `bilal/dev-gameplay-upgrades`, all five approved features are active: recipe output/ingredient search with preserved Back state; M4-ND’s private Groq explanations at Cassian’s former anchor; finished-gun/Jetpack/vehicle KOTH rewards with rare Black Kyber and a required Darksaber recipe; permanent per-entity brown component stock; seven titled gray supply categories with retained salvage trays; and a craftable six-point Saber Forge with real damage/speed/guard/throw effects. The tutorial, handbook, acquisition notes and droid knowledge are updated. Interplanetary vehicle travel remains deferred.

Verification: 354 Java tests and 85 tooling checks pass, along with 133 native gameplay assertions and 548 native Shops walkthrough assertions. A real Groq explanation is verified. The final recipe-guidance follow-up changes one JAR resource; every gameplay class is byte-identical to the native-tested release. GitHub checks passed for the feature build. Published pack `resource-pack-26.1.2-84bc24f720fb` was downloaded anonymously and verified against SHA-1 `a3b671891cb225943edf916f2c5930926ac801eb` and SHA-256. It preserves all 1,193 existing assets and adds only the Black Kyber item wrapper.

Development has full stopped-runtime rollback backups and a private deployment receipt. Normal startup is error-free; the active JAR/configuration/pack are verified. Live read-only checks confirm M4-ND’s body/title at Cassian’s exact anchor, seven gray Jawas and all seven category titles. All thirteen other binary hashes and unrelated server properties are preserved. The Groq key is Git-ignored, excluded from unpublished-commit scans, and installed with owner-only permissions; no probe or test actors are installed on shared dev. Production was not updated. Next action: reconnect to development and playtest the five features, especially droid appearance, title readability and initial loot/forge balance.

## Development playtest corrections verified (2026-11-16)

On `bilal/dev-feedback-fixes`, fixed operation-specific skull/helmet/sign messages, fall-only dropper retries, advancement chat suppression, styled voting broadcasts/reminders/commands, custom recipe-book discovery, separate color-grouped lightsabers, and normal enchanting with Bantha Hide leather compatibility. Dewbacks drop no hide while keeping saddles/food. All four existing ammo sources now average 10 rounds (20 independent 50% rolls); weapon/equipment/salvage chances remain unchanged.

Verification: 346 Java tests, 82 tooling tests and 4,288 native Paper assertions pass; three unrelated NBT tests require CI's nbtlib dependency. The pack builds byte-identically to the pinned release. Native checks include actual enchanting/XP/lapis, anvil books/robe repair, book crafting, herd deaths, mixed decoration custody, Ilum movement, exactly-once vote rewards and 1,000 ammo rolls per source. Current development JAR/config preflight matches the expected baseline; seven scoped files and 18 owned JAR entries will change. Development activation is pending. See [dev feedback](features/dev-feedback-fixes.md). Next action: merge the checked dev PR and deploy the verified scope with a stopped-runtime backup.

## Ilum damage resets corrected (2026-11-16)

On `bilal/ilum-damage-checkpoint`, environmental damage now reduces health normally at the start and
checkpoints 1, 2 and 4. Only death automatically returns those runners to their saved checkpoint;
checkpoint 3 (the dropper) retains immediate environmental-damage, fire and fall retries. The shared
territory exception uses the same rule and is restricted to active runners in Ilum. PvP protection,
manual compass retries, inventory escrow and checkpoint progression remain intact.

Verification: `./scripts/build.sh` passes all 342 Java tests. A disposable Java 25 / Paper 26.1.2 server
passes 51 native assertions covering every checkpoint, actual health loss, delayed teleport behavior,
fire and below-course movement, respawn destinations, PvP denial and lethal damage retaining the run,
controls and level. The existing development probe compiles with its corrected expectations.
Development is deployed after a full stopped-runtime backup and clean restart. The tested JAR is active;
all 12 other binaries and every server property value are unchanged (Paper refreshed its timestamp comment).
Production is live from PR #54 (`b6b3f53`), following passing GitHub build, pack publication and automatic
upload. The exact CI JAR matches every entry of the native-tested build; the public pack download matches
the checked artifact. Broadcast a 30-second restart warning, waited 53 seconds, then restarted through
PebbleHost. Startup is healthy, Ilum is ready, all 128 managed files match and the release is marked active.
Rollback backups are retained. Next action: playtest minor damage outside the dropper and instant retries
at checkpoint 3 on either server.

## Tutorial and balance release live on production (2026-11-16)

Promoted through PR #51 (`d328e85`); the owner started the verified production build through PebbleHost. Optional tutorial sections, $500 for each section’s first completion, direct scrap-to-ingot smelting, updated KOTH rewards, ten Beskar nodes, the owner's terrain-following shop route/private arrow and all gray-Jawa buyers are active. Massiff health is 30 HP and E-11 base damage is 2.0.

A completed 6.09 GB stopped-server backup precedes the cutover. The fresh sweep scanned 8 player files and converted 48 Agrinium sheets one-for-one in 1 file; the other player files remain byte-identical. Original player files and managed-file rollback copies are retained. No world or player reset occurred.

Verification: 342 Java tests, 84 tooling checks, 1,145 native combined tutorial/event assertions, five native balance checks and the production build/pack jobs pass. The automatic SFTP job stalled during its initial read-only check and was cancelled; the exact CI artifacts were uploaded through the pinned SFTP recovery path with the normal drift checks, backups and read-back verification. The exact CI gameplay artifact matches every entry of the native-tested build; the published pack is downloaded anonymously and verified. All 128 installed managed hashes match, startup is healthy with 268 custom items, and the release receipt is marked active. First login logged seven native cleanup messages for recipe-book entries deliberately removed by this release; subsequent logins did not repeat them. The client successfully loaded the pack. A keepalive timeout occurred once during the observation period; later logins succeeded and the console reported 20.0/19.8/19.8 TPS. Next action: reconnect to production and check the Shops lesson, E-11 and Massiff encounters.

## Tutorial and balance production promotion (2026-11-16)

The owner requested production deployment of the optional tutorial, simplified metals, final shop route, Massiff health 30 and E-11 base damage 2.0. The combined build passes 342 Java tests, 84 tooling checks, 1,145 native tutorial/event assertions and five loaded-balance checks. Production drift verification and the backed-up sheet conversion are in progress. Next action: promote the checked release, take a stopped backup and activate it through the production panel.

## Tutorial shop path and gray-Jawa follow-up (2026-11-16)

The owner accepted the tutorial except for shop guidance. The final trail follows the five block coordinates supplied in screenshots, with particle elevation measured from native collision surfaces. Nearest-segment guidance continues even when players miss a waypoint. An inward-pointing arrow remains visible inside the building. Removed the tutorial-only shop rectangle restriction that rejected a public gray Jawa; nearby gray buyers now consistently open salvage during the selling step.

Verification: 342 Java tests and 543 focused native shop checks pass, including exact slab/stair heights, emitted particles rising on the stairs, continued guidance after skipped waypoints, private interior arrow particles, all seven public gray Jawas and the sale. Development was backed up and restarted with the tested JAR and one merged config; startup is healthy and all fourteen other binaries and the pack are unchanged. See [tutorial hub](features/tutorial-hub-metals.md). Next action: recheck the centered trail, interior arrow and gray-Jawa salvage in the Shops lesson on development.

## Optional tutorial hub and simplified metals (2026-11-16)

Implemented five independently selectable lessons with saved completion and $500 once per section. Combat has one Gamorrean, one Quarren and one Twi'lek blaster target, then a real saber-hit exercise. Survival uses native mining, furnace smelting and pickaxe crafting. Shops guides each learner privately up the actual public Batuu stairs to a real gray Jawa. Clan and native X-wing lessons remain, with an optional exit and Naboo base guidance.

All eleven metal scraps now smelt directly into ingots in normal furnaces; sheets are removed from crafting and KOTH rewards. Ore drops are exactly one scrap, and Beskar Rush has ten nodes with old journal recovery retained. Sheet migration preserves quantities across inventories, ender chests, nested containers and saved escrow; the offline tool requires a stopped-world lock and backups. A read-only production audit found 60 Agrinium sheets across two players, queued for the production cutover; no production data has been changed.

Verification: 342 Java tests, 84 tooling checks, 605 native tutorial assertions, 52 actual JVM recovery checks and 43 native Beskar assertions pass. Development was stopped, fully backed up and restarted with the final tested gameplay JAR and seven merged configs. Its stopped playerdata sweep found no sheets. Startup is healthy with 268 custom items; all fourteen other binaries and the pinned pack are unchanged. See [tutorial hub and metals](features/tutorial-hub-metals.md). Next action: client-play `/tutorial` on development, including each section and the Batuu walking trail.
## E-11 damage buff (2026-11-16)

On `bilal/e11-damage-buff`, stacked on the Massiff health reduction, increased E-11 base damage from 0.5 to the owner's requested 2.0 per shot. All other weapon parameters remain unchanged. Updated the existing integration probe's expected damage value. The original development weapon config is backed up privately; only its base-damage field is deployed. Production promotion is pending.

Verification: `./scripts/build.sh` passes all 339 Java tests; YAML comparison verifies base damage is the sole semantic weapon-config change, and `git diff --check` passes. Development restarted cleanly with all 34 weapons loaded; runtime comparison confirms damage 2.0 and the prior Massiff health 30. The legacy integration probe was updated but not rerun. Next action: playtest the E-11 at 2.0 damage on development before production promotion.

## Massiff health reduced on development (2026-11-16)

On `bilal/massiff-health`, reduced fixed Massiff health from 50 to 30 HP (40%) so encounters take less damage to finish. The scoped development deployment changed only that health value after a clean stop and private configuration backup. The existing development pack remains pinned. Production promotion is pending.

Verification: `./scripts/build.sh` passes all 339 Java tests; YAML parsing, exact source/runtime change comparisons and `git diff --check` pass. Local Paper restarted successfully with MythicMobs loaded. In-game combat feel and existing-entity health migration are not verified. Next action: playtest a freshly spawned Massiff on development before promoting the change.

## Building signs and updated hub live on production (2026-11-16)

Promoted the tested sign update through PR #46 (`8100c78`) and activated the matching published resource pack. Imported the owner's saved SpawnWorld hub: 41 world files and five placed signs (Shops, Leaderboards, Crates and two Cantina signs). The previous stopped hub and decoration journal remain in a private rollback backup. Other worlds are untouched; 49 account/access files were verified unchanged during the cutover, with no player reset.

Verification: production CI passes, the exact CI gameplay JAR has identical entries to the native-tested candidate, and the anonymously downloaded pack matches CI. A private import and actual JVM restart both verify five exact sign items/facings and 19 owned collision cells; live production repeats those checks and starts without errors with 279 custom items. See [building signs](features/building-signs.md). Next action: reconnect to production and visually check the updated hub and signs with the new pack.

## Three building signs deployed to development (2026-11-15)

Added Shops (3×1), Leaderboards (5×1) and Cantina (1×4), available through `/mmc give shops_sign`, `/mmc give leaderboards_sign` and `/mmc give cantina_sign`. Every occupied cell shares the existing decoration protection and single-item recovery behavior. Journal schema 4 preserves schemas 1–3. The final source build has exactly the same JAR entries as the native-tested candidate and retains the latest staff/tutorial changes.

Verification: 339 Java tests, 81 tooling checks, resource-pack build and 668 native lifecycle/actual-restart assertions pass, including the existing Crates Sign. The pack adds nine files and preserves all 1,184 existing entries byte-for-byte. Published pack `resource-pack-26.1.2-8015fc5774c9` (SHA-1 `1aa7dbc57a8f587b5dca8ac94d06091181af3a77`) was anonymously downloaded and hash-verified. Development was stopped cleanly, fully backed up, and restarted with the exact tested candidate; all other binaries are unchanged, 279 custom items load, and startup has no errors. Production was not modified by this release. See [building signs](features/building-signs.md). Next action: reconnect to development and visually check all three signs in game.

## Production release live: staff mode and tutorial fixes (2026-11-15)

Promoted the owner-accepted dev fixes through PR #43 (`b9f0132`) and used the explicitly authorized PebbleHost console Restart action. Production is running the checked release: independent staff gamemode, normal X-wing flight with only lesson keys enabled, single-press W/S behavior, real block targets, Ilum/protection fixes, revised planet descriptions, Agrinium-ingot pickaxe and no Kyber crystal crafting recipes. AstuteFlamez's requested `mandostudios` membership was assigned through the native console command and verified in saved rank data.

Verification: 337 Java tests, 79 tooling tests, 264 native staff/protection checks, the final 1,226-assertion tutorial walkthrough, and actual JVM recovery checks (49 staff, 51 tutorial). Main CI, pack publication and verified SFTP upload passed. After restart, all 127 managed file hashes match the release receipt, startup has no errors, 276 custom items and the tutorial load, and the deployment is marked active. The previous managed bytes are retained in the remote rollback backup; no world/player reset or vendor replacement was performed. Next action: client-smoke-test staff Survival mode and the tutorial flight/target on production.

## Staff gamemode and normal tutorial flight feedback (2026-11-15)

Staff mode is independent of gamemode: `/gms` keeps staff privileges and the temporary inventory; `/staff off` explicitly restores survival state. Tutorial X-wing controls now filter only the current lesson key and preserve normal thrust, look direction, speed, banking and braking. W latches thrust, released W continues flight, and a single S press stops the ship and advances after braking. The target is a real 17-by-17 block bullseye hit through native cannon block collision, with block debris and the existing explosion delay. Expanded airspace and a temporary landing pad support normal flight beyond the walking scene.

Verification: 337 Java tests, 79 tooling tests, 264 native staff/protection checks, the full native tutorial walkthrough and actual JVM recovery checks (49 staff, 51 tutorial) pass. The exact tested gameplay JAR and two configs are deployed to development after a full stopped-runtime backup; other binaries and the pinned pack are unchanged. The owner accepted the dev playtest and authorized production promotion plus the console restart; see the release entry above.

## Dev playtest fixes deployed (2026-11-15)

Implemented isolated staff mode, staff-only `/back`, Ilum mechanisms and checkpoint-3 death recovery, Batuu interaction protection, spawn hunger protection and safezone mob target clearing. Tutorial guidance now includes zone-colored borders, directional particles, a fixed saber hologram, required Weapons category and a constrained sequential X-wing lesson. Warp lore explains planet roles, the Agrinium pickaxe uses ingots, and all seven Kyber crystal recipes are removed while saber recipes remain.

Verification: 335 Java tests, 79 tooling tests, 259 native staff/protection/circuit assertions, 834 full tutorial assertions and actual JVM recovery checks (49 staff, 51 tutorial) pass. Development was stopped, fully backed up and restarted with the exact tested gameplay JAR, matching circuit agent and six configurations. Other binaries and the pinned resource pack are unchanged; startup is healthy. Production remains untouched. See [behavior and all eleven owner checks](features/dev-playtest-fixes.md). Next action: complete the owner's eleven-item client acceptance checklist before production promotion.

## Blast furnace progression hotfix (2026-11-15)

Changed the blast furnace recipe to use five Agrinium ingots instead of sheets, removing the dependency on the furnace needed to make those sheets. Bundled defaults and managed server overrides match. Verification and rollout are in progress; next action: verify checks and activate the recipe on production and development.

## November 15 production promotion live (2026-11-15)

Promoted all recent development changes through PR #35 (`495bc11`): interactive tutorial/playtest refinements, compact prompts and the command-only Crates Sign. The exact placed SpawnWorld sign is imported, and the owner's production gameplay state is reset with private stopped-state backups. Other accounts and staff access are preserved. Native production verification confirms one sign/three owned cells and the account's fresh-player status; 276 custom items and five tutorial worlds load without errors. The earlier queued Naboo payload is active: 902 new originals, 2,126 existing files preserved and 3,017 prepared chunks.

The first activation uncovered stale retained update JARs being consumed by Paper. Those archives are preserved outside the scan folders and the exact CI artifact is restored. The uploader now stages temporaries/previous bytes under `.mandomc/transfers/`; all 79 tooling tests pass, including regression and rollback coverage. Gameplay remains the same 333-test build with prior 492 tutorial and 152 sign native assertions. See [production promotion](features/november-15-production.md). Next action: client-play the fresh production tutorial and visually verify the imported sign.

## Crates sign deployed to development (2026-11-15)

Added the supplied 3×1 Blockbench sign as `crates_sign`, available only through the permission-gated `/mmc give` path, with no recipe/reward/drop entry. One persistent model occupies three protected collision cells; all six placement faces, breaking any part, single-item return, full-inventory recovery and restart custody are covered. Journal schema 3 preserves old one-block helmet/skull records. The pack adds three files and preserves all 1,181 existing entries byte-for-byte. Current dev tutorial updates are retained.

Verification: 333 Java tests, 77 tooling checks, resource-pack build, 132 native Paper lifecycle assertions and 20 actual-restart assertions pass. Development was stopped cleanly, fully backed up, and restarted with the exact native-tested JAR and the verified published pack `resource-pack-26.1.2-07f26e6b02cb` (SHA-1 `fdf1f4ee0eaf7b7f3c3ba20e2516b0bb6435351f`). All twelve other binaries are unchanged. Startup has no errors, 276 custom items load, and the owner’s client reports MandoMC SUCCESSFULLY_LOADED. Production was not modified. See [Crates sign](features/crates-sign.md). Next action: use `/mmc give crates_sign` on development and visually check placement outside the crates building.

## Compact tutorial action bars (2026-11-15)

On `bilal/tutorial-actionbar-fit`, tutorial objectives and hints now use short single-action lines; longer explanations remain in holograms/chat. Event action bars contain only the event name and countdown, and flight shows separate boarding, takeoff and airborne-progress prompts. Tutorial vehicle notices and the starter-kit confirmation are also shortened. Template checks cover all tutorial action bars at maximum counters with a conservative standard-font width budget.

The reactor passes 331 Java tests and all 75 tooling checks. The complete native walkthrough passes 492 assertions, checking assembled action-bar width at each observed step plus separate boarding, takeoff and airborne progress. The verified JAR SHA-256 is `e69a733d7dbff6439ed0aec3a5dbed802dbd7a171c6c93fa3dcc2d4d8b56a41f`; development activation uses the scoped JAR/tutorial-config update with a full stopped-runtime backup and local deployment receipt. Next action: client-check the compact prompts with the preferred GUI scale.

## Tutorial playtest refinements deployed (2026-11-15)

Merged PR #30 into dev (`95b2218`). The tutorial now renders the normal Galaxy Map with only its central diamond enabled, uses normal territory-change titles during the clan lessons, returns players to the safezone starting point facing level before recipes, requires placing the supplied TIE fighter item before full-world flight, and shows automatic event-page countdowns in its boss bar and holograms. The saber must return and remain held for a full second before continuing; gray Jawas are identified as Batuu/spawn buyers. A bright 17-block bullseye replaces the small target. Real clans, vehicle ownership and inventory escrow remain isolated.

The reactor passes 330 Java tests and all 75 tooling checks. The expanded native walkthrough passes 412 assertions, and actual JVM restart recovery passes 51. GitHub checks pass. The exact checked JAR and tutorial configuration are deployed after a clean stop and full runtime backup; startup is error-free and five warm worlds load. The other twelve binary hashes and pinned resource pack are unchanged.

The requested full dev progression reset is complete for AstuteFlamez: native inventory/location/stats/advancements, credits/tutorial eligibility, clan membership, owned vehicles, pending auction delivery, trophy, Ilum times and weapon statistics were cleared. Staff access and other players’ records are preserved; the backup and reset receipt are retained locally. Next action: client-play the fresh first-join tutorial and verify the updated text, placement and larger target visually.

## Interactive tutorial deployed to development (2026-11-15)

Merged PR #28 into dev (`c0ea13d`), replacing the book-only `/tutorial` with sequential private practice: warp selection, real clan map, isolated clan create/claim/disband, three native Gamorrean kills, Vader saber throw, practice Jawa purchase/sale, recipes, ten airborne X-wing seconds, a cannon target and the three event explanations. New players enter after the complete resource-pack stack loads. `/tutorial end` restores normal inventory; first completion grants 5,000 credits and the existing once-only starter kit. Five warm private worlds expand to a bounded sixteen; unrelated commands, crates and inventories are blocked. Inventory escrow survives reconnects and reward receipts commit atomically with credits.

The reactor passes 329 Java tests and all 75 tooling checks; GitHub checks pass. The final native walkthrough passes 240 assertions, including real vendor combat/models/flight, separate players, preserved real clans, reload-exit cancellation and deferred physical crate keys. Actual JVM restart recovery passes 51 assertions, restoring inventory and reconciling a lost reward callback without duplicate credits.

The local dev server was stopped cleanly, fully backed up and restarted with the exact checked JAR and scoped configuration. Startup has no errors, `/tutorial` resolves and five warm worlds load. All twelve other binary hashes and the pinned resource-pack URL/hash remain unchanged; shared dev has no probe JAR. The backup and deployment receipt are retained in ignored local storage. Client layout and physical keyboard/mouse controls remain unverified. See [interactive tutorial](features/interactive-tutorial.md). Next action: client-play `/tutorial` on dev and check hologram readability, models and flight/shoot controls.

## Reconciled ready updates for both servers (2026-11-13)

Merged complete Naboo source/history and the Durasteel hand-pose fix into current dev without dropping the newer eco, leaderboard, voting, DevWorld or pack-compaction changes. Existing Boba equipment source matches its completed feature checkout. Combined reactor passes 322 Java tests and all 75 tooling checks; the compact pack includes all 1,181 assets. An isolated current-dev snapshot is checking the full Naboo terrain/map and cross-feature lifecycle. Production migration will add only the new Naboo dimension and 902 approved Naboo originals; all 2,115 existing frozen-scope entries, other worlds and player data remain preserved. Next action: finish the combined runtime check, merge the checked release, and stage Naboo's world migration before production restart.

## Durasteel hand orientation deployed to development (2026-11-12)

Published `resource-pack-26.1.2-90a420b3eb34` from the tested feature branch and anonymously verified ZIP/manifest SHA-1 `f3d9224251a21eb3123e07621619129643c3c98a`. Only Durasteel's two hand transforms differ from the latest hosted pack; its ten existing map/ore texture updates also reach the older development runtime. All 72 tooling checks pass. Normal development restart completed with zero startup errors, and the owner's client reports MandoMC SUCCESSFULLY_LOADED. All 14 installed binary/launcher hashes are unchanged; only pack URL/hash property values changed. Production runtime was not modified. Visual pose confirmation remains pending. Next action: client-check Durasteel in first person/offhand beside Beskar and Stormtrooper.

## Durasteel hand orientation staged (2026-11-12)

On `bilal/durasteel-hand-orientation`, Durasteel now uses the existing Beskar/Stormtrooper first- and third-person hand transforms, addressing its missing hand pose. All other Durasteel model data and all 1177 unrelated pack entries are unchanged. Resource-pack build, eight model checks and `./scripts/build.sh` pass. Publication and in-client verification remain pending. See [feature](features/durasteel-hand-orientation.md). Next action: apply the tested pack to development and check Durasteel in both hands beside the working helmets.


## Naboo native cave redesign live (2026-11-13)

On `bilal/naboo-dev`, replaced the shared-floor cave generator with real native Minecraft cave geometry from a bounded private 1,024-chunk reference. Naboo now has winding narrow passages, broad caverns, pillars, ledges, drops and separate systems, with 1,636,976 excavated cells across 175 systems and floors at 120 elevations. Added 12 mossy grottos, six dripstone areas, 18 fully contained shallow pools and 450 supported glow-lichen lights. The exact Agrinium/Durasteel/Electrum host budgets are retained; no new ore families, mobs, loot or foreign biomes/structures are imported. The surface, foundation margins, building recolor, island/warp, zones, 500×500 border, atlas and pinned resource pack are preserved.

Private and dev native checks each pass 3,806,771 assertions, including every changed block, 193 dry standing anchors, physical decoration support, pool containment, relighting and unchanged building collision/properties; map/pack checks pass 14 each. The 3,801,315-cell sparse replacement in 801 chunks round-trips 78,741,504 cells. All 801 prior originals and matching journals are archived; untouched originals and other plugin JARs remain identical. New scope `wilderness-naboo-vanilla-20261113` is complete at 3017/3017. Reactor passes 316 gameplay plus four access tests; all 74 Python checks pass. Dev is back on normal startup with temporary probes removed; production is untouched and code stays local. See [Naboo](features/naboo.md). Next action: explore the native caves and their lush/dripstone/pool landmarks on dev, using normal mining/climbing for vertical passages and separate systems.


## Naboo organic caves, protected district and UI repairs live (2026-11-13)

On `bilal/naboo-dev`, the island warp uses the user's exact captured position/facing; all 100 island chunks are Safezone. The 100-chunk building district is Warzone with PvP permitted and building/container/door interaction locked. The original 500×500 border stays unchanged. The final terrain has 94 irregular merged caverns, 124 winding passages, rolling natural floors, 450 native lights and Durasteel/Electrum/Agrinium veins. All main rooms connect on foot. Recolored 17,116 building blocks, including acacia/jungle timber and terracotta, preserving positions, properties and native collision geometry. The organic follow-up versions 702 originals with all older versions archived; current scope is complete at 3017/3017.

Fixed `/c map` to show actual border-intersecting rows/columns with clipped-edge hover ranges. A concurrent main release had dropped all Naboo pack entries; repaired its newer pack by adding only the three already-approved public Naboo files. The verified dev pack is explicitly pinned across restarts, with native 32×32 artwork and no resizing. Private and actual dev each pass 2,443,580 terrain/material checks plus 14 real-command/selected-pack checks; prior zone rollout passed 48,104 checks. 316 gameplay and 4 access tests, 74 Python checks and pack validation pass. All historical originals/journals and untouched active originals are verified; unrelated plugin JARs are unchanged. Final normal dev startup is ready with no errors or temporary probes. Code remains local; no production changes. See [Naboo](features/naboo.md). Next action: reconnect for the repaired pack and client-walk `/warp naboo`, the protected Warzone district and organic caves.


## Naboo island and icon refinement staged (2026-11-13)

The user moved the warp to their captured island position and approved whole-island safezone while explicitly retaining the existing border. The new footprint covers 100 chunks; the exact position/facing is preserved. Native scope changes from 3138 to 3117 active originals while retaining every archived original; one pristine original restores the former safe arrival to wilderness. Repainted Naboo directly at 32×32 with spherical lighting, forest/water detail and a Theed-style landmark to match active planets. Only the Naboo PNG changes in the prepared pack. 314 gameplay plus 4 access tests, 72 Python checks and pack build pass; private native checks and dev activation are in progress. Next action: finish the native island check and apply the backed-up update to dev.


## Naboo playable on development (2026-11-13)

On `bilal/naboo-dev`, added the selected legacy Naboo forest/lakeshore with a 500×500 border centered at (-13552,3440). `/warp naboo` and Galaxy Map slot 15 use the protected arrival (-13550.5,101,3359.5). Only chunk (-847,209) is safe at every height; all other locations are wilderness. The legacy icon is refined directly at native 32×32 with no resizing. Its approved versioned development pack is published, anonymously hash-verified and applied while preserving all 1178 prior entries. A stopped full-runtime backup precedes the scoped four-entry JAR/configuration/map rollout. All 2115 previous originals and frozen receipts, plus other plugin JARs, remain byte-identical; 1023 Naboo originals are added, total 3138/3138. Private restart and actual dev checks each pass 2392 assertions; 314 gameplay plus 4 access tests, 72 Python checks and pack build pass. Temporary probes are removed for normal play. Alderaan was cancelled and never deployed. Code is retained locally; the external branch push was blocked by approval review. Production is unaffected. See [Naboo](features/naboo.md). Next action: join development and walk `/warp naboo` to assess the forest/lakeshore and native icon in client.


## Development economy and voting sync deployed (2026-11-13)

Local development restarted automatically with /eco and /economy give/add, take/remove, set, reset-to-starting-balance and help. The sole native credit writer, admin permission, audit log and red italic admin feedback remain authoritative. NuVotifier/VotingPlugin and five reward/site entries now match production; the vote crate binding is mirrored while Kyber/KOTH placement, existing player state, worlds and the active Boba overlay are preserved. The listener binds only to loopback with its own identity; public website votes still target production.

Fixed leaderboards, global natural-spawn suppression, the DevWorld frozen-terrain exemption and the previously missing native trophy startup hook are active on local dev. The scoped candidate changes 20 JAR entries; every unrelated entry is byte-identical, and only the trophy startup call was added to the existing Jabba drop constructor. Full stopped-runtime rollback clone and checksum receipt are private. All 319 Java tests, 30 native economy command assertions and 827 DevWorld placement/recovery/spawn assertions pass. A real encrypted fixture vote awards exactly 500 credits and one key. Live startup, active JAR hash, eco help, native crates readiness, saved vote binding and private listener handshake are verified. No temporary probe is installed on dev. No production promotion or restart was performed for this addition. New features now deploy to dev with automatic restart; production remains explicit promotion/manual restart. Next action: reconnect to local dev and playtest /eco, the fixed boards, DevWorld helmet/skull placement and the Voting Crate.

## Fixed-height leaderboard style (2026-11-13)

Kills, balance and Ilum now use uppercase title/subtitle, a spacer, and ten permanent numbered positions; vacant slots contain only the rank. Red/green/purple text stays transparent and upright. A configurable 0.35-block lift preserves saved ground anchors while keeping the fixed panel clear of the ground. Ranking/stat/credit owners and Ilum chat output are unchanged. All 319 Java tests pass. The isolated Paper probe passes 72 assertions across all three boards and shuts down cleanly; production activation remains pending. See [feature](features/world-leaderboards.md). Deployed to local dev with automatic restart during the economy/voting sync. Next action: inspect all three fixed-height boards in the Minecraft client.

## Compact resource pack (2026-11-13)

Removed generator-specific artwork notes, prompts and unused high-resolution source export from the current resource-pack files. Kept the final texture and third-party credits/licenses. Build output minifies JSON, removes non-rendering PNG metadata and recompresses unchanged scanlines with level-nine DEFLATE. ZIP decreases from 2,626,531 to 2,525,650 bytes (100,881 bytes); 1,173,055 unused repository bytes removed. All 73 pack/tooling checks pass (one compiled-launcher check skipped in pack-only mode), including semantic equality for every JSON resource and unchanged decompressed texture data/color metadata. Published and uploaded from checked main ac0e925215f2. Anonymous download matches production SHA-1 6009a5c22fe29576e330f0813f3a870a4ca255db and passes ZIP integrity. Activation awaits the manual restart. Next action: restart PebbleHost and reconnect to apply the compact pack.



## DevWorld decorations and natural-spawn policy (2026-11-13)

DevWorld survival edits now bypass only the frozen planet-backup requirement; territory, clan and event cancellations remain authoritative. Reproduced placement failure on the old build, then verified all four helmets and the Rancor skull on six faces, exact item recovery, cancellation/refund handling, and custom/breeding/command spawn exemptions in an isolated full-stack server (827 assertions). The global natural-spawn switch now suppresses all living vanilla types through both spawn hooks and new-chunk handling. All 318 Java tests pass. Production activation remains pending its manual restart. Checked main ac0e925215f2 was uploaded successfully; the production receipt confirms restartRequired=true. No restart was sent. Next action: manually restart PebbleHost, then test helmet sneak-placement and skull placement in DevWorld.


## Scoreboard player-name hotfix (2026-11-12)

Production HUD overrides used unsupported `<sidebar-player>` in both normal and combat layouts, while PlayerHud and bundled defaults use `<player>`. Replaced both override tags with the supported placeholder. Added a regression test that renders the actual name row from bundled and production configurations in both layouts. `./scripts/build.sh` passes all 318 Java tests (314 gameplay, 4 access). Production upload/restart and in-client verification remain pending. Next action: promote the checked hotfix through hotfix into main, then manually restart PebbleHost and verify the name in both scoreboard layouts.


## Production live; automated upload validation (2026-11-12)

The rebuilt server is live on PebbleHost from checked main 55748b04ad5fa3750aa67248a60c7e1939656473. The executable-JAR launcher loads the required redstone agent before unchanged pinned Paper 26.1.2-74 on Java 25. Production logs show all gameplay readiness markers and zero startup errors; every managed file matches its checked source hash. Public Minecraft and NuVotifier endpoints respond at 142.4.206.185 ports 25565 and 19132, with play.mandomc.net resolving to the dedicated IP. Maintenance and whitelists are disabled while owner records stay private.

All five voting-site endpoints are saved. Each configured vote grants 500 native credits plus one virtual Voting Crate key; the encrypted disposable vote test verified both rewards exactly once. The crate is intentionally unplaced: look at a chest/barrel and run `/crates setblock vote`; location state is excluded from deployments. The unchanged gameplay CI baseline passes 317 Java tests; 72 tooling checks pass, including executable-agent packaging, Linux filename casing and IPv4/IPv6 listening. The standalone pack job explicitly skips only the compiled-Java packaging test; the server-build job still requires it.

The full old server remains recoverable in `.mandomc/legacy/20261113T021045Z`; its approximately 13 GB local download is accessible through PebbleHost-files. Production upload is now gated by the successful bootstrap receipt and enabled repository variable. main/dev/hotfix require checked PRs, disallow force-push/deletion, and preserve completed legacy tips as tags. GitHub secret scanning and push protection are enabled; full history scanning found no credentials after four reviewed false positives. Original worktrees remain intact. Routine main uploads never restart. Next action: place and playtest the Voting Crate in game.

## PebbleHost startup correction in verification (2026-11-12)

The main b2c6e07 runtime is activated on PebbleHost with the old server retained at `.mandomc/legacy/20261113T021045Z`; its approximately 13 GB local download is complete through the visible PebbleHost-files shortcut. Paper 26.1.2 / Java 25 and NuVotifier are externally reachable, but the host does not apply the configured custom Java-agent flag, so native gameplay correctly blocks player entry. A standard executable-JAR manifest launcher now loads the exact same redstone agent before unchanged pinned Paper; the disposable full-stack boot succeeds without any custom agent flags. Added canonical path spelling for Linux, IPv6 wildcard listener checks and launcher packaging validation. All 72 Python checks pass; gameplay code remains the prior passing 317-test baseline. All five voting-site endpoints are saved, including the user-completed Minecraft.Buzz CAPTCHA. Next action: promote the checked startup fix, replace the production launcher while stopped, verify complete gameplay startup and enable automatic uploads.

## Voting banner (2026-11-12)

Added `docs/assets/server-banner.png` beside the server icon on the main checkout. Original pixel art drawn directly at 468 × 60; copied byte-for-byte without scaling. Verified PNG dimensions and source equality. Uploaded and saved on all five voting listings on 2026-11-13: Minecraft-MP, Minecraft Server List, MinecraftServers.org, Minecraft.Buzz and Planet Minecraft. The JPG-only Minecraft Server List uses a high-quality format conversion at the same 468×60 size; the others use the original PNG. Public pages or save confirmations were verified. No unfinished banner work. Next action: observe listing traffic during alpha.

## Voting migration addition (2026-11-12)

Added hash-pinned NuVotifier 2.7.3 and VotingPlugin 7.1.1, five reviewed vote-site entries, and the native Voting Crate. A real encrypted V1 TCP vote against a disposable Java 25 / Paper 26.1.2 fixture awarded exactly 500 native credits and one virtual vote key. No live players or production balances were touched. The crate remains unplaced; `/crates setblock vote` saves its location outside the managed config. Five new Java location tests pass; full reactor has 313 gameplay plus 4 access tests, and all 67 Python checks pass. History scanning found no secrets after reviewing four exact false positives. Production preparation now explicitly supports public access and imports the existing private RSA identity without tracking it. Production cutover and external voting-site acknowledgements are pending. Next action: publish the tested integrated commit and stage the exact main CI build for migration.

## Full-source migration verification (2026-11-12)

Completed the additional independent wildlife/base-stat/reload checkouts and the already deployed staged leaderboard work without changing their original worktrees. The rebuilt JAR now contains every class in the currently deployed gameplay JAR. A disposable Java 25 / Paper 26.1.2-74 runtime boots the full ten-plugin stack, final-world destinations, native clans/crates/Ilum, redstone agent, scenery and travel guides without startup errors; all managed files remain byte-identical after startup. Full reactor: 308 gameplay plus 4 access tests pass. All 67 Python/tooling/asset tests pass; the pack has 1178 entries. Ten pack entries advance from the older active cache to the existing committed map/ore refinements; no new artwork is authored. Production uses the dedicated port 25565. Automatic uploads use the exact CI artifacts, publish the matching pack first, preserve existing agent versions, and send no power commands. The old server download is resuming around inaccessible generated cache files. Next action: complete GitHub checks and stage the checked main build for the controlled cutover after the concurrent voting verification releases the server.

## Integrated production baseline (2026-11-12)

Merged every completed active local branch history into the dedicated production integration branch, preserving the existing worktrees and their uncommitted work. Resolved renamed configuration paths, combined Boba equipment and Jawa salvage drops, retained helmet decoration custody and recruit storage protection, preserved Ilum plus KOTH crates, and carried the latest final-world destinations and current runtime settings into reviewed configuration. The updated Alpha MOTD is included. The integrated reactor passes 308 gameplay tests plus 4 access tests; 64 Python tests and the 1173-file pack build pass. Production deployment now covers both plugin modules, the redstone startup agent, its manual-start launcher, the jetpack datapack, reviewed configuration and model definitions. SFTP replacement retains prior bytes before using the host-supported non-overwriting rename path. The private old-server download is ongoing. Next action: boot the integrated build on an isolated runtime before the stopped PebbleHost cutover.

## Production workflow setup (2026-11-12)

User selected GitHub main as the rebuilt production source, automatic file upload after checks, and manual PebbleHost restart. Added dev/hotfix integration paths, CI with the public hash-pinned ModelEngine compile API, a bounded SFTP uploader, private recursive downloads, and stopped-runtime preparation/staging/cutover tools. Production credentials remain in owner-only ignored local settings and the encrypted production environment secret. Seventeen legacy remote tips were archived as tags before branch removal; existing local feature worktrees and uncommitted work are preserved. Verified locally: 174 Java tests, 42 Python tooling tests, and the 1089-file resource pack build pass. The old PebbleHost setup is still active while its private local download runs. Production upload remains gated until a stopped migration and real PebbleHost startup are verified; main still does not reproduce every local scoped overlay. Next action: complete the private download, prepare and stage the intended rebuilt runtime, then perform the stopped cutover and manual first start.

## JustTimm integration history (2026-11-12)

Merged the remaining `bilal/justtimm-saber-pack` commit dcbfca4 by full-history merge after the user approved its integration. All 78 catalog entries, item wrappers and pinned official upstream model references were already present on `main`. Preserved the exact current font JSON bytes: the merge's only proposed content change was equivalent Unicode escaping. All other existing pack assets, GUI art, fonts, credits and gameplay remain byte-identical to the previously verified integration. The JustTimm branch name and its dirty worktree are retained. No upstream artwork was downloaded, copied or rehosted; no pack publication or server deployment/restart is part of this follow-up. Verification: all 32 Python tooling tests and pack build pass; gameplay/build inputs are unchanged from the prior 174-test Java build. Next action: reconcile remaining deployed feature overlays before any full-JAR deployment.


## Completed branch integration (2026-11-12)

Merged the full histories of `bilal/vehicles-and-config` (939c2c4), `bilal/native-hud-ranks` (f11976d) and `bilal/e11-ammo-recipes` (6f0f223) into `main`, with explicit merge commits. The latter already includes the earlier branches; the final integrated tree retains its current implementations. Restored the green-bolt animation metadata's exact recorded upstream bytes from the SHA-256-verified legacy pack archive; parsed animation settings are identical. Verification: `./scripts/build.sh` passes all 174 Java tests; all 32 Python tooling tests pass; resource-pack validation/build passes (1089 files). No server restart, deployment, runtime/world edits or live integration probes were performed. Other feature branches and uncommitted work remain independent: this integration does not establish a complete source baseline for the currently deployed scoped overlays. `bilal/justtimm-saber-pack` remains untouched at dcbfca4; it records official model dependencies and asset wrappers for 78 named sabers. Next action: reconcile the remaining deployed feature overlays before any future full-JAR deployment.

Updated: 2026-11-11

## Jabba reset investigation: admin mob removal (2026-11-11)
Read-only live review on1707e1dc confirms /mm mobs killall at21:39:37 immediately precedes the missing-owned-mob error at the same second. The existing lifecycle deliberately resets when a registered dungeon mob disappears without a counted death; this incident is explained by the admin removal, not spontaneous despawn or the palace transform. Current JabbaEvent.class is byte-identical to the tested migrated release; palace-run.yml still targets minecraft:tatooine_review. Read-only /event status at21:41:54 reports no active event and KOTH queued. No event start/stop, restart, terrain or configuration changes were performed; coordinator informed. No fix is required for this incident. Next action: continue ordinary client playtesting; if a disappearance recurs without an admin removal command, collect the new timestamp and entity evidence.

## Hoth caves, official planets and Jabba migration deployed (2026-11-11)
Shared rollout completed and window explicitly released to the coordinator. Current scoped JAR is cd39f3f872a64327f179a5c359799205084efc7eec075d41c2445d5b55b408d8: exactly7owned entries differ from latest pre-rollout combatHUD72269ba5, every unrelated clan/role/HUD/API/event/NPC entry is byte-identical. All other plugin JARs are unchanged. Full coherent stopped-runtime backup and deployment receipts are private. Final normal startup completed in57.771seconds (launcher55second wait timed out safely, leaving the process running; ready state was verified without another restart). All temporary checkers are removed. User rejoined and all three packs successfully loaded.

Hoth is live with15connected major chambers,1,253Electrum hosts,260lichen light patches and the reviewed464,595cell/263chunk sparse delta. All original ore family counts, base/KOTH columns, bedrock, surface and outside-map data are preserved. Its full-height atlas is87base-safe/256SW-war/681wilderness, with centered512border and finite claims. Authoritative Hoth-specific preflight found the player inside the base and nobody outside the new border; nobody was forcibly relocated. Live native relight/smoke passed883,651assertions. New capture wilderness-hoth-20261111 completed2115/2115scope:1434old originals preserved plus681final-terrain Hoth originals. The new snapshots match66,945,024native saved cells; every1436pre-existing baseline file and original1434journal/scope receipt is byte-identical.

Public Tatooine/Mandalore aliases and /warp tatooine now use the authored worlds while retaining their stable Review internal keys, hidden compatibility aliases and old-Tatooine legacy data. User's later captured Tatooine warp is applied exactly: xyz(-122.95567934671374,70,-118.82338196932402),yaw5.0999756,pitch-0.90000015. Original warp settings are backed up. Six native assertions verify the actual WarpService destination, exact camera, canonical arrival agreement, native body/support/hazard safety and safezone. This public arrival change does not alter Jabba's interior event coordinates.

Jabba is active on the new Tatooine: live20:41:43console confirms start/status, and palace-run.yml checkpoints minecraft:tatooine_review. All9rooms/22caches/274gate cells and movement/clear/reset/facing coordinates use the verified original paste transform. Old-world operation cleaned through its existing owner and old data is retained.199Java tests,865private full-operation assertions and1100restart/recovery assertions passed. The launcher also selected the concurrently published, explicitly confirmed intended credit-glyph/skull asset pack d38d5b8f3714 (SHA1a322e992c3fc40f09454125a5a3f977fa8620e3b); it was retained with unchanged pack UUID/prompt/required setting, not mistaken for an unauthorized rollback trigger. No map-owned pack changes.

Ready: /warp tatooine and /c map; /warp hoth and /c map. Staff may inspect Hoth ice caves at161,83,-172 or deeper caves at109,12,-191 after entering Hoth. See [feature brief](features/hoth-and-official-planets.md). Next action: client-walk the new Hoth caves and the official Tatooine/Jabba route; other chats own subsequent serialized releases.

## Hoth and official planets staged; live rollout not started (2026-11-11)
On bilal/hoth-caves, all15 main Hoth chambers now connect by ordinary walking; first-pass vertical routing was replaced before staging. The final sparse cave delta changes464,595cells/263chunks, creates1,253 Electrum hosts in220 deep stone veins, and preserves all original ore family counts, base/KOTH columns, bedrock and the protected surface. A25,853,952-voxel round trip preserves unrelated cells, block entities, biomes and heightmaps. Hoth atlas is87safe/256southwest-war/681wilderness chunks, with bounded claim eligibility and centered512border; outside data is retained. No expanded safezone beyond the original approved base footprint is assumed.

Official Tatooine/Mandalore aliases and /warp tatooine are staged with stable existing Review dimension keys, hidden compatibility aliases and hidden old-Tatooine legacy entry. Jabba uses the actual -90degree palace paste transform; all274 gate states match current geometry. All9 rooms/22 caches and movement/facing/reset cells transform correctly. One obstructed legacy guard point moves onto nearby existing clear floor; no building or user terrain changes. The tracked transform reproduces both private migration files.199Java tests pass. Native private rehearsal passes883,352Hoth/alias/warp assertions,865full-nine-room Jabba assertions, and1,100restart assertions covering old-world cleanup/new-world interruption/exact reset/fresh run. The scoped candidate changes7entries on combatHUD72269ba5, preserving every unrelated current clan/HUD/API/event/NPC entry. Private frozen capture passed for2115union scope (1434preserved scoped originals plus681finalHoth originals). All681new snapshots match66,945,024native saved voxels; every1436pre-existing baseline file and the old journal/scope receipts are byte-identical. The private server is stopped and temporary probe JARs are removed. Shared frozen journal/config has not changed.

Nothing from this release is live. The shared server has not been stopped/restarted by this chat. Automatic approval review twice rejected status messages to the coordinator because it could not verify trusted direct human authorization to send from this chat; no workaround was used. Live rollout additionally needs a coordinated window, fresh live-JAR/config CAS and backups, authoritative outside-border player/NPC preflight, exact sparse conflict checks, native relight/live smoke and final Hoth original capture. Existing manual palace/road/cantina edits and old frozen originals must remain untouched. See [feature brief](features/hoth-and-official-planets.md). Next action: obtain direct authorization to message the coordinator and reserve a shared rollout window; all private rehearsal checks are complete.

## Removed non-event Beskar samples (2026-11-11)
User requested Beskar ore only during its event. Removed exactly16 original decorative ancient-debris samples via backed-up conditional cell replacements to matching deepslate, without restart/eventstop. Saved native survey finds zero non-event ore across the retained mine (ancient-debris/nether-gold aliases), while25 active registered nodes remain. Current Beskar Rush/mining receipts were byte-identical; all targets WARZONE and frozen scope overlap0. No crafted storage, other ores or surrounding geometry changed. Historical decorative-sample exports are archival, not deployable defaults. No live window owned. New human restart hold applies during the latest placement round. Hoth safezone extent is held pending user clarification; official planet promotion/Jabba coordinate audit is also requested, preserving stable underlying keys/data. Next action: audit official world mappings and transformed Jabba geometry while continuing private Hoth navigation QA; no restart until hold released.

## Beskar Rush live; Hoth terrain follow-up in survey (2026-11-11)
On bilal/beskar-event, implemented the final25-node event in the original mine (not reverted wilderness caves), shared1–5scrap quantity, actual `/events` remaining X/25, precise host restoration and generation-aware crash recovery. EventManager remains sole schedule/menu owner; manual-first weight0 and existing3300sec/hourly end defaults. Native territory/clan exceptions apply only to valid active event nodes; no wilderness baseline edits. A native body/ray-validated25-host layout uses1352 witness tiles. 199Java tests and final190native stageA assertions plus31restart assertions pass, including all25 real breaks/drop quantities, cancellation/tools, menus, cleanup and replay of22ore+3mined disk state. Deployed in the coordinated window on current shared quantity/HUD/frozen/Jawa/travel code. Live read-only smoke passed183 assertions; clean normal restart restored KOTH, removed smoke, and preserved pack/other plugins/all unrelated JAR entries. Event remains manual-first and smoke made no live terrain/ore changes. Window released. See [feature brief](features/mandalore-beskar-event.md). Additional user Hoth request is preserved: enclosed mountain ice caves, deeper Electrum-level normal caves, KOTH-quadrant warzone and edited-base-only safezone; survey/proposal precedes live edits and new Hoth baseline capture. Hoth survey confirms original central512 map, bedrockY0, terrainY25..232 and no existing Electrum; user confirmed SWwarzone and new deeper Electrum. Base-only safe footprint proposal87chunks/256war/681wilderness protects all138blockentities. No Hoth writes/capture yet. Next action: generate and validate fully enclosed Hoth cave networks while preserving surface/base/KOTH, then coordinate final Hoth scope capture.

## Native clans / KOTH / Tatooine combined release deployed (2026-11-10)
User-authorized deployment completed; shared window released. Normal server restarted at 18:59:53 America/Chicago with JAR SHA-256 `07636182f76597df288b72a216a44f6ef3ad62bd759c7b4a702826802da54e50`, rebased on final Ilum `0ec9524b7835223a83f346b133af707db6960e10d3c382bce2aaf783f5f792d5`. Scoped overlay changes 34 entries; MandoPlugin bootstrap, final Kyber crate engine, IlumFeature, Jawas, recipes and every unrelated entry remain byte-identical. All other plugin JARs and all resource-pack properties are unchanged. Stopped full-runtime/dimension backups and receipts are private. Both checkers were archived and removed before normal restart; no temporary actors or clans were created on live.

194 Java tests, 48 feature assertions and 1,081 full-runtime rehearsal assertions pass. Live read-only clan/integration smoke passes 1,049 assertions; the map owner's live check passes 42,303 assertions. Final restart has no startup errors, one Ilum-owned shared crate service, all clan commands, five-member/four-chunk limits, +10/fixed-hour pairwise raids, native friendly fire prevention, KOTH present-member crate delivery and persistent gradual land restoration. Static zones also suppress pending restoration, and Ilum inventory escrow retains checkpoint respawn. KOTH started automatically at 19:00 on Hoth.

The map owner's frozen source is integrated: Tatooine town/shortest road safezone (79 chunks), palace warzone (169), remaining 776 wilderness; normal difficulty/PvP; ambient sandy encounters target TatooineReview wilderness while event mobs remain allowed in warzone. The fresh stopped patch changed exactly 929 reviewed road blocks across 103 chunks, preserving manual palace terrain/entities/block entities/biomes/heightmaps and checking about 10.1 million voxels. Native relight covered 146 road/fixture chunks. After normal restart, the map owner independently verified every planned road state and all 45 saved light levels 15.

Ready to test: `/c create <name>`, `/c invite <player>`, `/c join <clan>`, `/c claim` in eligible wilderness, `/c map`; `/crates preview koth`; Survival `/warp hoth` for the active clan KOTH. First edit/claim in an uncaptured chunk asks for one retry while its original terrain is saved. No resource-pack update was needed for KOTH. **Next action:** two-player Survival playtest of claims, friendly fire and KOTH reward/announcement, followed by rival kills/raiding.

## Native clans, one-hour raids and KOTH crate (2026-11-10)
Implemented on `bilal/native-clans` in the existing clan-map worktree; **not deployed to the shared server**. Native clans have five members/four claims, a full empty chunk between rivals or static safezones/warzones (including diagonals), invitations/leadership, protected containers and edits, homes/respawn and map claim overlays. +10 net pairwise kills unlocks a breach; the first successful explosive breach resets that pair to zero and freezes scoring for a fixed hour. Further blasts cannot extend it; other rivalries continue scoring. Clan friendly fire is disabled through Paper and pinned WeaponMechanics hooks. Cross-boundary double chests and mobile hopper siphoning are denied.

Seven days with no online member starts an irreversible public 24-hour loot announcement with all claim coordinates. Returning players cannot save the clan. After the window, claims/membership are removed and forced gradual terrain restoration cannot be postponed by new edits. Wilderness resets 24 elapsed hours after the latest Survival edit per chunk. Compressed pre-edit baselines preserve imported terrain; replaced block states cover first placement. No inventory/loot copies or seed regeneration. Only loaded chunks animate; a global scan budget and block budget bound each step, and solid restoration waits for living entities. Original terrain, deadlines, forced cleanup, staff exclusions and progress survive restart; completed baselines remain on disk rather than in memory. Edits from before an area's first snapshot cannot be reconstructed.

KOTH now captures for stable clan IDs and continues while a clanmate remains, including with enemies present. A random eligible winning member currently inside the hill gets one saved virtual KOTH Crate Key; public chat names clan and recipient. Its shared Kyber crate engine is byte-identical to the concurrent Ilum worktree. Material rewards are configured with exact 35/30/20/10/5 weights. Startup adds missing KOTH definitions beside existing Kyber crates; a versioned one-time migration enables the previously deferred reward. See [feature brief](features/native-clans.md).

194 Java tests, 48 disposable feature assertions and 1,076 full-runtime combined native assertions pass, including actual explosion filtering, zero-score raid persistence, public loot/inactivity, friendly fire, double-chest/hopper protection, KOTH holder continuity and single present-member key delivery, first-placement baseline repair, latest-edit deadlines, gradual blocks and restart/disband persistence. The disposable loopback server is shut down; no shared live server files or restart window were used. Client playtesting and combined deployment remain unfinished. **Next action:** wait for the frozen Ilum live handoff, rebase the scoped overlay (shared bootstrap/engine preserved), apply the map chat's reviewed road patch during the backed-up stop, verify native smoke checks and reopen for two-clan testing. Deployment and direct Ilum/map messaging are explicitly user-authorized. CommandBindings/ClanFeature now share one crate owner and preserve Ilum escrow/respawn. The Tatooine atlas and ambient-only encounter restrictions are merged; native event mobs remain allowed in palace warzone.

## Tatooine roads, zones and sandy encounters (2026-11-10)
On bilal/tatooine-access, deployed with the coordinated clans release: spawn town plus shortest existing road are safezone, palace footprint is warzone, remaining chunks wilderness (79/169/776) in TatooineReview. Existing sandy encounters now target that world and require wilderness; general warzone event spawning remains allowed. Difficulty NORMAL and PvP are enabled with native safezone enforcement. Repaired 929 road-floor blocks in 103 chunks, using directional low-face clearance and real half-block collision heights. No manual palace wall/terrain changes or entity-region replacement.

178 Java tests and three stair-rule tests pass. The sparse roundtrip checks 10,125,312 voxels while preserving unrelated blocks, block entities, biome palettes and heightmaps. Every sampled road route passes native collision connectivity. Rehearsal passed 42,309 native assertions; fresh live patch passed 42,303, including all five sandy mob types, territory/map agreement, encounter restrictions and all 45 original lights. The combined clans smoke test separately passed 1,049 live assertions. Normal server restart is ready without temporary checkers; saved readback confirms all 929 road states and all 45 light levels (15). Full runtime and current dimension backups are retained privately. The clans chat owns the merged policy/commands; do not deploy this older whole JAR over that release. See [feature brief](features/tatooine-access.md). Next action: client-walk the new TatooineReview roads and use /c map to review the chunk-rounded town, shortest route and palace boundaries.

## Native protection and corrected zones (2026-11-10)
On bilal/clan-chunk-map, user corrections are deployed: only Mandalore's full spawn outpost/terrace/gateway is safezone (16 chunks); central caves/approaches are 127 warzone chunks; the remaining 881 chunks are wilderness. The initial fenced-shelter-only boundary missed terrace/gateway blocks; the final footprint is X -42..6, Z -211..-173, checked across all 1,911 columns. All of Batuu is safezone, including outside the nearby map window. `/c map` now uses orange Safezone (#FFAA00) and dark red Warzone (#AA0000). Category changes show matching Safezone/Warzone/Wilderness titles, with join/teleport/respawn coverage and deduplication.

WorldGuard is removed from runtime, catalog/lock, Maven dependencies and active adapters. Native TerritoryPolicy/TerritoryService and action listeners own classification/protection; existing saber, vehicle, mob and arrival adapters query the same authority via Bukkit services. Native WeaponMechanics pre-shoot/damage hooks cover blasters. Hoth's exact safe/war cuboid and the retired landing are preserved. Creative staff edit permission is explicit; combat never bypasses safezones. Mandalore PvP is enabled outside native safezones. WorldEdit remains installed. WorldGuard JAR/data are privately archived; shared templates are under archive/worldguard. Membership/claims remain deferred.

175 Java tests and 5,179 focused native Paper assertions pass. Normal server restarts without WorldGuard or test plugins; KOTH is restored. The scoped JAR overlay preserves every unrelated deployed entry, including the current travel/menu/pack content. Full source deployment still requires integrating the Mandalore refinement source branch. See [feature brief](features/clan-chunk-map.md). Next action: client-walk Mandalore's spawn/cave/wilderness boundaries and visit Batuu to check title presentation and non-op protection.

## Native clan chunk map (2026-11-10)
On `bilal/clan-chunk-map`, the user superseded the FactionsUUID plan: vendor removed from catalog/lock and active runtime, local JAR/data archived for rollback. MandoMC now owns the native clan direction; membership, claims and migration remain deferred. `/c map` with `/clan map` and `/cl map` displays every chunk intersecting the 500×500 Mandalore review map: 32×32 cells, 198 safezone, 117 warzone and 709 wilderness. Surface dome cities/ruins/camp and causeway/gateway footprints are safezone; carved central caves and both approaches are warzone; safezone wins overlapping full-height chunk columns. Grid includes north orientation, legend, hover chunk/block bounds and a yellow current-chunk marker. Labels are visualization only; WorldGuard enforcement is unchanged. Static configuration is validated once at startup, and the command loads no terrain.

All 170 Java tests and 2,102 focused native Paper assertions pass. The normal server restarted cleanly with matching tested JAR, no startup errors, no FactionsUUID and no temporary checker. A scoped overlay changes only command registration/metadata and the new atlas/classes/language; every unrelated deployed JAR entry is byte-identical, preserving concurrent world/pack work. Source branch builds on planet-wilderness; integrate the Mandalore refinement branch before general whole-JAR deployment. See [feature brief](features/clan-chunk-map.md). Next action: `/warp mandalore` then `/c map` in a real client to review the chunk boundaries before enforcement or native clan state.

Mob leveling removal deployed (2026-11-12), `bilal/remove-mob-levels`: eight affected sandy/Jabba types now use configured base stats and plain names. No random encounter levels, room-based stat multipliers or NPC rifle level scaling. Existing entities normalize in place with current health clamped only above the new maximum; age/lock, tame owner, UUID, AI, target, movement and scale are preserved. 107 build tests, initial 34 native assertions and 41 genuine save/restart assertions pass. One normal restart; server ready 00:00:56 America/Chicago, current Jabba / next None restored. Startup read-only audit found zero pre-existing affected mobs loaded; three actual restored guards subsequently show level-one metadata, plain names and base health 25. Unrelated vanilla attribute modifiers remain preserved. Four classes and bundled spawn config changed, one listener added, 458 unrelated JAR entries byte-identical. Live SHA-256 `bfd76d8a7194447b6907b1dd3fa7f2b1d9f76782f219635e59f8e594b6665c4c`. Latest-file config surgery preserves pending animal edits; no pack change, startup errors, live test entities or second restart. Entity/JAR/config backups retained; own disabled audit JAR removed and window released. Next action: client-check names during normal play and integrate this source slice before later full builds. See [mob base stats](features/mob-base-stats.md).

## Milestone

Bantha/Dewback first slice staged (2026-11-11), `bilal/bantha-dewback-babies`: native persistent baby age/growth, uniform half-size visuals and real collision, zero baby custom/native death items and XP, plus configurable 1–3 ordinary brown wool alongside adult Bantha hide. Natural spawns remain adults; level health and spawn budgets are unchanged. Native food-goal/pathfinding attracts both ages to held Hay Bales (Bantha) or Cactus (Dewback), in either hand, yielding to configured float/panic and ordinary wandering. All 191 Java tests and 47 disposable Paper/Mythic/ModelEngine assertions pass, including actual collision, player/environmental deaths, unrelated animals, food path start/stop and real restart persistence. No shared runtime or resource pack source was changed. True native saddle UI needs a horse-family base; current pig-backed rigs have no saddle/seat assets. Taming, mating, owner/equipment rules and riding remain explicitly unimplemented, with a concrete native authority/migration plan in [herd feature](features/bantha-dewback-herds.md). This checkout starts at chat checkpoint cc9c9f6; do not deploy its full JAR over newer concurrent changes. Next action: coordinate the shared runtime window and integrate current source before deploying the staged slice.
Mandalore review world installed (2026-11-10): imported the original Ashen Reach landscape/caves as a separate minecraft:mandalore_review dimension, with runtime-only alias MandaloreReview and arrival (-17.5, 70, -191.5). Visit with /mvtp MandaloreReview; /tppos 0 8 -45 reaches the hall entrance after changing world. A complete stopped-runtime backup is retained privately. Native Paper readback passes 79,557 assertions across all 1,024 chunks, all sixteen Beskar samples and key standing locations; 24,576 section encodings also passed offline round-trip checks. Main MandoMC JAR, resource-pack URL/hash and existing world entries are preserved. Temporary checker archived and normal server restarted cleanly; review dimension persists across restart. Prior Jabba event restored. Review world has peaceful difficulty, no PvP, fixed daytime and a 500-block border; final safezone/warzone/claims/event configuration remains deferred. Existing worlds were not replaced. Next action: user reviews the build in Minecraft.

Recipe acquisition context deployed (2026-11-12): all 106 visible guide ingredient IDs now explain their actual crafting/mob/planet/shop/event routes. Tatooine/Hoth cave ores, named brown Jawa stock categories, Mandalore active Beskar Rush, Ilum/Kyber and Hoth/KOTH crate routes were audited against live config and terrain feature evidence. RecipeGuide appends source lines only to cloned clickable previews and preserves preferred crafting/Back navigation; recipes/counts/categories and normal item lore are untouched. Build: 174 tests; focused isolated Paper: 1,357 assertions. One normal restart completed at 13:45:23 local using the unchanged required redstone-agent launcher. Only RecipeGuide.class and items/recipes.yml differ from the incoming live JAR; final SHA-256 `2fac77b269be20e90fa1f4caad7e03a8cd4e5edcc7d9219b9286fde4003bb152`. KOTH/Next None restored; arrival, decor9, two gray7 snapshots and frozen-land 2115/2115 healthy. Frozen-land receipt checksums unchanged; complete stopped-runtime clone retained privately. Window released. See [feature](features/recipe-acquisition.md). Next action: client-check the source notes and crafting links in `/recipes`.


Bantha Hide Utilities deployed (2026-11-11), `bilal/bantha-hide-utilities`: added twenty native-equivalent Utilities entries (books, item frames, bundles, sixteen colored harnesses, rabbit-hide conversion) with canonical Bantha Hide previews; saddle remains Utilities, robes remain Armor, vanilla armor crafting policy unchanged. Shapes/counts/modes and every unrelated live JAR entry are preserved by a recipe-only overlay. All 174 Java tests and 199 isolated Paper assertions pass. Recipe-only deployment completed in the assigned window; normal startup at 23:24 local, protected Batuu arrival ready and Jabba restored. Live JAR SHA-256 `7c050b6f360d734bd0e492e97c9cfc10ea7ac54d8ecc6a7c1cd1c4efe9b1124b`; only `items/recipes.yml` differs from the incoming live JAR, preserving welcome/DevWorld and all concurrent code. See [feature](features/bantha-hide-utilities.md). Next action: open `/recipes` → Utilities and client-check the new native utility entries.

Original sell GUI with matching controls staged (2026-11-11): the user's latest direction supersedes the earlier27-column/four-row proposals. Returned to the original256×256 Pawn Shop artwork and21 centered sell cells, removing the extra far-left/right columns. Every original roof/sign/slot/gold-info/lower-inventory/hotbar pixel is unchanged; only the supplied artwork's native18px checkmark and X are added symmetrically. Original info stays centered at49; confirm46 and return52 keep existing quote/sale/return behavior through invisible control items and real tooltips. The native six-row container/input mapping is compiled from the current Jawa owner source with a reviewable layout-only diff. The final disposable Paper probe passed136 assertions, including full21-cell capacity, overflow conservation, all decorative/removed cells protected, actual checkmark/X actions, payouts, cursor safety and saved recovery. Staging verifies only the two control regions differ in artwork and all unrelated pack/JAR entries are retained. No publication, live write or shared restart occurred. No extra source asset is needed. See [current feature details](features/sell-gui-overlay.md). Next action: review the clean original-art preview before publication.

Sell GUI visual correction staged (2026-11-11): user rejected the missing gold “i” and changed slot artwork in the initial review. Restored the exact original gold info symbol at the current info cell27, retained its full hover tooltip through an empty item model, and preserved the original lower inventory/hotbar pixels verbatim. Removed green hitbox guides from the review image. The current 27-input/36-slot layout and sell31/return35 remain unchanged. Updated the private staging builder and native info-presentation check; all 84 native assertions passed, and all payout/custody/return methods remain byte-identical. No publication/live write/restart occurred. The earlier visual proposal is superseded. Next action: review the restored-art comparison before publication.

Legacy sell GUI staged for review (2026-11-11), `bilal/e11-ammo-recipes`: recovered original Pawn Shop 256×256 art/font offsets and old 21-slot/54-container source. Inspected the user-supplied Dark Sci-Fi base archive safely; no additional asset is needed. User explicitly chose to KEEP the current 36-slot layout (27 inputs; info27/sell31/return35), superseding the initial six-row proposal. Revised 256×238 artwork uses exact 18px tiles, height238/ascent66 and advance−48 with original roof/sign/frame, correctly aligned to current 26.1.2 chest coordinates. Separate font `mandomc:gui/sell` adds no default-font conflicts. The private staging tool edits only title key and decorative pane-fill call, asserts all custody/credit/cursor/return methods byte-identical, and preserves every pre-existing pack entry including credit glyph/skull. Final GUI-only disposable Paper check: 83 assertions passed (broader first pass89); tracked builder exactly reproduces tested output. No live writes, GUI publication or shared restart performed. Jawa owner confirmed no sell-service conflict; chat-decoration coordination sent after human messaging authorization. Decoration owner has the next shared restart window; do not overlap or publish packs during it. Revised visual is awaiting human review. See [sell GUI details](features/sell-gui-overlay.md). Next action: obtain feedback on the four-row comparison before publication.

Materials, stonecutter, planet badges and Ilum timer deployed (2026-11-11), `bilal/e11-ammo-recipes`: ordinary leather now shares the existing native-backed Bantha Hide identity, with quantity-preserving drop/loot/inventory/crafting migration and safe handling of customized or third-party items. Jawa supply stock uses that identity; all seven NPC locations and prices are preserved. Rebalanced 26 material IDs by actual acquisition (craftable Tibanna vial Uncommon; Beskar Epic); recognized badge-only refresh preserves other metadata. Fixed destructive canonicalization of named owned ingots. Real recipe packet roundtrip reproduced the stonecutter client/server index mismatch; material-matched registration plus exact selection/take guards now delivers the displayed compatible style and clears incompatible/damaged choices. Mandalore and Ilum are Epic; Hoth Uncommon. Ilum messages display tenths with correct minute rollover; record precision is unchanged. 174 Java tests and 921 isolated native assertions pass, including real take packets, stale output, full inventory, repeated shifts, native leather recipes and vanilla stonecutting. Scoped rollout over the latest TerritoryService repair `9f6166f8` changed only 17 declared JAR entries and six configs; every unrelated entry is byte-identical, including the Beskar/ore/HUD/frozen/handbook/Ilum APIs. Live JAR SHA-256 `6c5b6616bf5d0c001c5ef3df4a8311acb4b8a87d30b9d6ca972fd6d88503ee18`. Full stopped-runtime backup retained; normal startup and all three vendor recipes confirmed, queued KOTH restored, no verification plugin installed. Published language-only pack `resource-pack-26.1.2-9dd0230a951a` is anonymously hash-verified and active; exactly the leather translation changed, all prior gray-Jawa assets retained. Source remains local; no new public source push is assumed. Restart window released. Next action: reconnect and review the corrected stonecutter output, planet badges and Ilum timer in game. See [feature details](features/materials-and-stonecutter.md).

Final 1–5 ore quantities deployed (2026-11-11), `bilal/e11-ammo-recipes`: eight current Agrinium/Electrum/Durasteel/Beskar ore aliases produce one final uniform 1–5 matching scrap roll, independent of Fortune or split native entities. Shared pure API `OreDropQuantity.roll(RandomGenerator)` is the only quantity owner and is ready for Beskar integration. Native tools, Silk Touch (including breaking-tool snapshot), XP, Creative, cancelled/protected breaks, no-drop/event-owned breaks and unrelated ordinary ores are preserved. `/recipes` scrap-source notes describe the new rule. 173 Java tests and 2,436 isolated native assertions pass, including 512 real ore breaks and explicit split-drop anti-duplication. The human location-collection hold was released after all six buyers were captured. Deployed after Jawa and HUD/frozen explicitly released their windows, rebasing on HUD JAR `839988a01fbf6b2aaad8e648a947fcdada7cb9c0c7b134c8f1ce124612f1ca3e`. Final JAR `57864b2271f1eb345f49e951783ffcff77bba4b6a2c6d6b1465a4ef3df198884` changes only OreDrops, the new shared OreDropQuantity API and bundled source notes. Runtime config differs only in the four scrap-source explanations. All unrelated JAR entries, all seven buyer locations, the prior lore cleanup, handbook and Ilum are retained byte-for-byte. Full stopped-runtime backup retained, normal startup and API bytecode verified, queued KOTH restored, pack unchanged. Frozen capture resumed at 300/1434; no terrain was edited. Restart window released; no more live operations pending. Source is committed locally (`f370ab2` plus final notes); no public ore-source publication is assumed. Next action: after the relevant frozen-baseline chunk is ready, mine a themed ore in allowed wilderness to see one final 1–5 scrap stack.

Facility-attribution cleanup deployed (2026-11-11), `bilal/e11-ammo-recipes`: removed obsolete facility/Tatooine lore and trailing separator from Basic Power Cell (`basic_power_cell`), Durable Mid-Grade Power Core (`durable_mid_grade_power_core`), Batteries (`batteries`) and Switch (`switch`). Added narrowly scoped safe refresh for these catalog IDs, preserving player names, enchantments, PDC, amounts, model data and custom lore; unknown/material-mismatched stacks remain untouched. Existing wrench/food/vehicle refresh retained. All 171 Java tests and 40 isolated Paper assertions pass, including new catalog items, recipe preview clones, customized old-stack equality, join/open refresh and cancelled/allowed pickup. Scoped candidate changes only the legacy item definitions plus refresher/helper classes. No recipes, acquisition mechanics, assets, handbook or Ilum changes. Source cleanup `c85dc61` is pushed with explicit user publication approval. Deployed at 15:45 local in the short window released by the Jawa chat; live JAR SHA-256 `c5419c922f7c71a29c0f1f15b25f8e6631f418d90ce6ebd9d471b3d71ce4e7ed` retains all unrelated handbook/Ilum/recipe/gameplay entries from baseline `c6dc725a9524d851955697a804ef1e06d1c3169fbdb33919704184a54d9819de`. Actual runtime definitions differ only in the four lore arrays; all other item fields/IDs match the backup. Full stopped-runtime backup retained, pack unchanged, KOTH restored, normal arrival startup verified. Restart window released back to Jawa, no further runtime actions pending. Next action: reconnect or open an inventory holding one of the four affected items to see the cleaned lore.

Ionized cells and Jawa dry-fire wording deployed (2026-11-10), `bilal/e11-ammo-recipes`: retained catalog `ionized_energy_cells` / vendor `Ionized_Energy_Cells`; added guide-visible ` A ` / `EWE` -> 32 recipe (Agrinium Sheet, two Electrum, Wiring Coil), using existing survival/source routes. Only the Jawa blaster empty-ammo chat changes to “Out of ionized cells!”; all other parsed weapon settings and all ammo definitions match the stopped-runtime backup. All 167 Java tests and 23 isolated Paper assertions pass, including actual native crafting, consumption and captured empty-reload/dry-fire packets. After Ilum completed its rollout, normal server startup registered three vendor recipes; Jabba restored, existing pack retained, no verification plugin installed. Live JAR SHA-256 `c464b5d2ec1dea987810944a2c4d46e8f545ae4353aeba9f4d5c7159ddbb1278` changes only the bundled recipes resource from the accepted baseline; full stopped-runtime backup retained. Restart window released, no further runtime operations pending. Next action: `/recipes ionized_energy_cells`, craft a batch, then empty the Jawa blaster and check its chat message.

Recipe ingredient source help deployed (2026-11-10), `bilal/e11-ammo-recipes`: all currently visible recipe ingredients without their own guide recipe now explain how to obtain them when clicked in `/recipes`. Added/completed 29 gathering/native crafting/smelting/Jawa source notes, including glass bottles and gunpowder; existing custom scrap and Bantha Hide descriptions remain. A coverage test prevents missing or unavailable source text on any visible acquisition leaf. All 167 Java tests pass. Normal startup verified at 18:19 local after the map chat released the restart window; the only JAR entry changed from the accepted prior deployment is `items/recipes.yml`, and only source descriptions were merged into runtime config. Live JAR SHA-256 `fca03bb6fabd6f047514f7626196d328ad1476fcb3f39f39e7033ae32aa52fb1`; stopped-runtime backup retained, queued KOTH restored. Startup also selected the latest published resource pack through the existing workflow; no artwork was authored here. Restart window released. Next action: click glass bottles, gunpowder or a dye ingredient in `/recipes` to read its source.

E-11/ammo crafting and accepted saber tuning (2026-11-10), `bilal/e11-ammo-recipes`: user accepted sabers as complete and selected throws requiring/consuming 51 of 100 charge. Added E-11 plus Standard Plasma Cells (32), craftable Tibanna Gas Vial (1), vial-based Tibanna Gas Cells (32), and Proton Torpedo (4) recipes. Every ingredient has a survival route and every recipe is guide-visible. Genuine vendor-output recipes wait for asynchronous WeaponMechanics templates; no counterfeit ammo/weapon definitions. Fixed fractional drain exhaustion at exactly 51 charge. All 166 Java tests and 74 isolated Paper assertions pass. Source commit `33e420d` is pushed. Scoped rollout completed at 18:12 local after the Jawa chat released the restart window: deployed JAR SHA-256 `9f715679c840709e7a1974fd08ebcc3f2952f866751464aea1874600c6da2008` preserves all unrelated entries of the final Jawa baseline `9ea7b74bb524f716c2cb2ae83e3a324936459c9482d736f7681c1e6a41593f5e`. Complete stopped-runtime backup retained; normal startup and both genuine vendor recipe registrations verified, no verification plugin installed, existing pack unchanged and queued KOTH restored. Sabers are accepted as complete. Integrate this branch before future full builds so crafting/vendor-startup and 51-charge changes are retained. See docs/features/e11-ammo-crafting.md. Next action: open `/recipes e11` and craft replacement equipment/ammo in the client.

Progression and shading follow-up deployed (2026-11-09). All active queue items through 36 are implemented and verified; only blaster/ammo recipes and final-world generation remain explicitly deferred. Gameplay checkpoint `cdea2c31e174303427f652db948d9c8924e41039` was deployed at 22:00 with a full stopped runtime backup. Verification: 166 Java tests, 32 current script tests, 1,721 native progression/mining/storage/placement/shift assertions, 33 native auction/quantity assertions and 29 patrol assertions. Paired native patrol trials: 35 -> 88 patrols, wildlife 84 -> 84. `/ah` is inside MandoMC, with no additional auction plugin; `/mmc give` supports bounded quantities. All themed ores drop scraps; storage/raw/ore tooltips and reciprocal storage recipes, 26 sheet-based utility recipes, all 78 saber routes, HUD styling and varied ore patterns are included. Latest lighter-shadow pack `resource-pack-26.1.2-bc1d5c9d474a` is published, anonymously byte-verified and active with SHA-1 `c2969c0df635574f85e777c7adba4b3ba1c9253e`. Exactly eight requested texture aliases changed from the preceding pack; all other entries are byte-identical. Deepslate pixels have a visible gray luminance floor of 80, Electrum stone ore 96. A concurrent travel update restarted the server during the asset handoff; the immutable-JAR guard prevented overwriting it. Current JAR `5bf6fe56487639ba2189206e5bdaa9948d23d52f9f5788c3f465aefdd7ab817b` preserves every progression/auction/quantity class byte-for-byte, plus required command/message fields. Managed server PID 62898 is running with the new pack, no probe/external auction JAR and successful MandoMC status. The queued KOTH round whose hour crossed rollout was restored. Source commits remain local; authorized pack-only publication succeeded. Next action: reconnect and playtest the updated recipes, ore visuals, native auction house and patrol behavior. See [ordered queue](features/progression-crafting.md).

Stone ore shading correction (2026-11-09): softened only the mineral recesses in stone Durasteel and stone Beskar ore by lifting low luminance toward the surrounding stone ambient gray. Highlight colors, ore shape/alpha and every background pixel are preserved. Both deepslate ores and all other distributed pack entries are byte-identical; exactly two stone textures plus their two native aliases differ. Regeneration assertions and all 26 pack checks pass. Published and anonymously verified resource-pack-26.1.2-a95445d0ba87, SHA-1 9299614f2f8f61fcabc49dcfc3c2662e353a3916. Clean asset-only restart at 18:06 applied the matching pack hash with no startup errors and the installed plugin preserved. Next action: reconnect and review the softer stone shading in game.

Faithful stack and metal block preview (2026-11-09): first-pass Durasteel diamond block/stone/deepslate ores, Beskar netherite block and user-selected nether-gold/ancient-debris stone/deepslate replacements. Block-only artwork/names; no item/armor reskin or generation/drop changes. Eight older-style scraps also adopt modern 32px geometry and original palettes. Official Faithful 32x 26.1-june-2026 is pinned from Modrinth beneath unchanged JustTimm and top-priority MandoMC. 137 Java tests, 26 pack checks and 13 isolated Paper stack assertions pass. Candidate changes only the deployed pack-loader class/config resource, preserving all unrelated current gameplay classes. See docs/features/faithful-metal-blocks.md. Published and anonymously verified resource-pack-26.1.2-d772599bf5de (1064 entries, SHA-1 0245e2984db2875b4aa2ad7a0b12aee6ad80896c). Clean deployment at 18:02 retained all unrelated gameplay classes; JAR SHA-256 2be26b956dd9f449e906408ea011053a3f27cdd731293f1a66582b8bc64dd4e7. At 18:03 the actual client accepted, downloaded and successfully loaded all three packs. Its resource manager lists bottom-to-top Faithful UUID c7431f86-b798-586f-819f-e863f0c9e1e9, JustTimm UUID 20a340e6-9abc-481d-8878-312e26ca08e8, MandoMC UUID a3feb494-6a5c-5495-8f33-efdd5783633f; no MandoMC missing-resource warnings remain. No probes are deployed. Next action: user reviews the six metal block candidates in game before extending other block families.

Metal palette upgrade (2026-11-09): replaced only the sixteen remaining 16px ingot/sheet textures across agrinium, aurodium, cortosis, lommite, Mandalorian iron, neuranium, phrik and songsteel. User explicitly selected exact pixel recoloring. Existing 32px Durasteel templates supply geometry/alpha and shading positions; original 16px colors supply luminance-ordered palette ramps. Preserved all seventeen already-32px ingot/sheet/scrap files byte-for-byte. Originals and the reproducible color recipe are retained in resource-pack/artwork/metals and scripts/recolor-metal-textures.py. Pixel/alpha reproduction verification and all 26 pack/script checks pass. Exactly sixteen distributed PNG entries differ; all others are identical. Published and anonymously verified resource-pack-26.1.2-8e342e3b0623, SHA-1 036381c0c05e5697c65b9de67347dce712b955fd. Clean asset-only restart at 17:46 applied the matching server hash with no startup errors and the installed plugin JAR preserved. Next action: reconnect and inspect the upgraded metals in game.

Helmet upward-pitch correction (2026-11-09): reversed GUI X rotation to -23 degrees on Plastoid, Durasteel and Beskar and -18 on the Robes hood. Horizontal tilt, roll, translation/scale, worn/held transforms, geometry and every other ZIP entry are unchanged; archive comparison proves only the four pitch values differ. All 26 pack/script checks pass. Published and anonymously verified resource-pack-26.1.2-f8c22776900b, SHA-1 cbe1101e25ef913fb7f060ce918a4cda79a9873c. Server selected the verified corrected hash during the clean asset-only restart. Next action: reconnect and inspect the upward angle in game.

Texture/helmet correction published as `resource-pack-26.1.2-88cc6784f426` (1043 files, SHA-1 `2d69ab18f51b79f42be87df13d5304771f438b5a`). All 125 client-reported legacy sprite misses are moved byte-for-byte to `item/legacy`; 22 particle aliases are explicit. Four helmet GUI poses tilt on both axes and all three 3D helmets face forward. Combined release retains the newer 78-saber catalog and current vehicle ammunition/sounds, avoiding the simultaneous saber publication's stale armor paths. The pack builder validates atlas inclusion and inherited/cyclic texture aliases; 26 script checks pass. Public anonymous ZIP/manifest hashes verify. Clean asset-only restart at 17:38 preserved the installed JAR; the client loaded the exact corrected hash with no remaining MandoMC missing sprites/aliases and no server startup errors. Next action: visually inspect the helmet inventory angles.

Texture atlas and helmet GUI correction (2026-11-09): client log confirmed missing sprites under mandomc:custom because the 26.1.2 item atlas only discovers item/ by default. Moved 125 recovered PNGs unchanged into item/legacy and corrected model references. Added 22 missing 3D particle aliases. Pack builder now rejects existing-but-unstitched model textures and unresolved/cyclic/inherited aliases; 24 script checks pass. All four helmet GUI icons now tilt horizontally and vertically; the three 3D helmets explicitly face forward, correcting the backwards blue Durasteel icon. Worn/held transforms and geometry are preserved. Current active vehicle ammunition/sound assets are retained. Next action: publish the corrected pack, restart with the matching hash and check a client reload.

JustTimm saber catalog deployed (2026-11-09), `bilal/justtimm-sabers`: all 78 named sabers/variants (optional recolors excluded), explicit non-bold titles and character-coolness rarity; Vader is legendary. Existing five recovered IDs are retained without catalog duplicates. No new recipes. All variants share existing guard/reflection/charge/throw ownership, with model-specific fixed centers/short/double blade bounds and variant-safe login/death normalization. 140 combined Java tests, 21 pack/tooling tests and 791 live Paper assertions pass; all 231 external models verified in the pinned official ZIP. Pack `resource-pack-26.1.2-dcbfca467fe1` (1034 entries, SHA-1 `218e3d1f82b36e01e645bb604fd831c4b6e23dcb`) published and anonymously byte-verified. Development-server release uses `scripts/build-saber-overlay.py` against prior deployed SHA-256 cbf9f2a00d713408fb87edb90169b78629d8257cc8dc109757ea65dae13a4951; every unrelated class/resource stays byte-identical. Final JAR SHA-256 24946ddd18ef2a476e6e2fd107694dc46959631ad5a8e94a4a9069772df9bf55. Temporary probe removed; normal startup completed at 17:37:09 local with no errors, matching tested JAR/pack and the previous Jabba event restored. Full stopped-runtime backup is retained privately. Future builds/releases must integrate the saber branch and pack-only `bilal/justtimm-saber-pack` branch so other feature checkouts cannot revert the catalog/wrappers. Client rendering remains unverified. Next action: reconnect, open `/mmc items` Weapons and playtest standard, short, double and crossguard sabers.

Legacy armor/items/crafting (2026-11-09): added all missing recovered catalog items and five pack-only tools (145 additions), requested diamond-tier blue Durasteel plus chainmail Plastoid and netherite Beskar, supplied 3D HEAD-slot helmets, 51 table recipes and 11 legacy blast-refining recipes. `/recipes` now has category cards, pagination, real grids, nested ingredients and furnace duration. Repaired missing legacy IDs/textures and the identical left/right X-wing wing recipe. Existing vehicles, robes, palace loot, HUD/ranks/credits and current saber tuning are preserved. Five recovered sabers share native current saber behavior; retired fuel/crate/note/keycard systems remain catalog items only. 135 feature-branch Java tests, 137 final combined Java tests, 19 script checks and 462 isolated Paper assertions pass. Published pack resource-pack-26.1.2-4f8f6f4d77fc (952 entries, SHA-1 c932a8ad4a96e3ccb085e74f920472983ed33363); anonymous hashes verified. Normal server restarted cleanly at 17:21 with the immutable tested combined JAR, 174 catalog items and no probes; catalog reload succeeds and the previously active Jabba event was restarted. Client appearance remains unverified. See docs/features/legacy-items-and-armor.md. Next action: reconnect after rollout and inspect `/recipes`, all three worn sets and helmet fit.

Native HUD/ranks/credits deployed (2026-11-09): restored original TAB layout/animations, all eight rank pairs, native permissions/UUID memberships and atomic credits/payments. Combat replaces the kills row with the shared deadline to one decimal; `/sb` preserves combat state. Warp descriptions restore Common/Rare + Planet badges. Includes the final vehicle controls/gunner/pickup follow-up. All 132 Java tests, 19 script tests, 51 focused Paper assertions and 81 combat regressions pass; the final combined JAR passed the focused checks again. Supported WEPIF bridge preserves native WorldEdit/WorldGuard grants and groups. Following explicit user approval, published `resource-pack-26.1.2-01630112d11a` (515 files, SHA-1 `35cf1c86d95121e47d1a5daab3ec4be97557152d`) and anonymously verified exact bytes. Normal server restarted cleanly at 16:40 local with no startup errors; deployed JAR SHA-256 `f6009b5e8244bd27c6783daf4db53234024a2137e152d6be1b4b83258af64d9f` matches the tested build, no probes remain, and KOTH was restored. User-requested fresh accounts are verified live: only AstuteFlamez explicitly MandoStudios, everyone else defaults to Default, all balances zero. No legacy account import was deployed. Backup retained in the feature worktree's ignored `.local/rollout-backup`; existing world/inventory/home/vehicle data preserved. Implementation source is `0163011` on `bilal/native-hud-ranks`; see docs/features/native-hud-ranks-credits.md. Next action: client-check tab/nameplate badges, the combat sidebar and `/warps` lore, then try `/balance` and `/pay`.

Vehicle playtest follow-up (2026-11-09), `bilal/vehicles-and-config`: restored the original VEHICLE badge, hid absent seat roles, restored native one-block stepping, fixed stale virtual seat entries after dismount and prevented duplicate occupancy. The U-wing's `seatone` is now Gunner, with held-blaster firing restricted to that role; real passenger seats remain deferred. Existing configs/items migrate while preserving vehicle identity and health. All 119 Java tests, 17 pack/tooling tests and 38 focused Paper assertions pass, including real ledge/wall collision, the reproduced stale-seat defect and successful pickup. The 497-file pack changes only the font mapping and adds the recovered badge bitmap, SHA-1 `d3f5cb6557242c65cc45078e182604055957a3f8`. Published `resource-pack-26.1.2-b27b0f118ade` and deployed source `b27b0f1`; normal server restarted cleanly at 16:36:05 local with no startup errors. Fresh stopped-runtime backup retained, deployed JAR matches the tested build, hosted pack bytes verified anonymously, and the prior KOTH event restored. Only the expected catalog/U-wing configs migrated; existing vehicle identities, owners, tokens, states and health survived, including the stuck U-wing at 180 health. No probes are installed in the live runtime. Next action: reconnect and client-check the U-wing Gunner seat/pickup and speeder one-block steps.

Legacy vehicles/configuration deployment completed at 16:16 local on 2026-11-09 from `65fb620` on `bilal/vehicles-and-config`, combined with integrated Jabba main (`83aea72`) and the deployed Rancor close-follow tuning. Speederbike, X-wing, TIE fighter and U-wing use original models/icons/sounds, placer-only pilots, native hit detection/health, damage-preserving packing and one explosion on permanent destruction. Fuel/refilling and vehicle skins are absent. Global native/WeaponMechanics blast holes use the accepted radius four, cap 64 and 60-second restoration, preserving protection and valuables. Runtime identities/restoration use durable journals. All 28 old config paths migrated into feature folders. See [feature brief](features/vehicles-and-explosions.md) and [configuration layout](../server/config/common/README.md).

Initial combined deployment verification: 119 Java tests, 17 pack/tooling tests, 205 vehicle/blast assertions, five restart assertions and 62 Jabba assertions pass. The published 496-file pack (`resource-pack-26.1.2-65fb6206381d`, SHA-1 `e1607fa4e27326d34b43b1b9a3290dbcf429c43e`) preserved all 425 prior assets apart from additive sound mappings. The owner supplied ModelEngine Premium R4.1.1 to remove the free edition's 12-model cap; its private JAR hash is pinned in the plugin lock. A full stopped-runtime backup was retained; startup was clean, all 307 generated ModelEngine assets matched pack sources, and the previously active KOTH event was restored. Earlier isolated utility/arrival checks also passed (168/54). The user's active Jabba checkout remains separate and preserves its working changes; build future deployed changes from or integrate this feature branch so vehicles are retained.

Jabba integration (2026-11-09): consolidated the completed guards, Bossk, Boba Fett, Rancor, Tatooine, native nine-room operation, resource-pack assets and final event countdown into main. Preserved newer robe and native utility work and published pack ancestry. Legacy Jabba recovery history is retained as reference only; its raw payload is not active code. Local maps, gate checkpoints and runtime data remain private. Combined build passes all 107 Java tests and 14 script/pack tests. The generated pack is byte-identical to the deployed 425-file release (SHA-1 3ffb9eb5e6115aac5067b3958e791720330596d5). Eight Jabba-related branch tips are retained in main ancestry; their local/remote names can be removed after the verified push. No server restart or map changes are needed. Next action: playtest the complete palace route and final ten-second event titles in game.

Event-ending titles (2026-11-09): final-ten-second titles show `Event ending in 10` through `1`, with the active event name below. Recipients are palace/entrance occupants for Jabba and Hoth players for KOTH, including spectators/staff; unrelated areas/planets receive nothing. The existing event scheduler owns closure; countdown uses the earlier of scheduled closure or a known event timeout (including KOTH's maximum duration). Per-recipient deduplication prevents half-second tick spam, late arrivals receive the current number, and lag does not replay missed numbers. Immediate admin stops/capture victories are not predicted or delayed. Configurable in events.yml ending-countdown. All 107 Java tests and 38 live Paper audience/title-API assertions pass; the probe sends no titles to real players and edits no world data. Temporary probe removed; normal server restarted cleanly at 15:06:29 local with no startup errors and a deployed JAR matching the tested build. The previously active KOTH event was restored. No pack change. Next action: client-check the final ten seconds of an automatic event ending while in the relevant event area.

Jabba first playable operation and Rancor refinements (2026-11-09): latest user flow is authoritative—all 22 caches spawn at event start; only the last owned room enemy opens the next door; one-click looting never gates progression. Nine rooms/51 enemies, bosses in rooms 4/7/9, original seven-item component pool and native sliding/lifting doors replace keycards and BigDoors. Completing Rancor leaves the palace open until scheduled end; end/reset clears remaining caches/mobs and restores doors. Nearby players receive the exact `Room [x] unlocked » blast doors opening` message; cache deployment is announced at start. Private gate panels are recovered from legacy map/DB into ignored runtime data, with atomic retained reset checkpoints and stale-mob cleanup. Rancor swings are now 60%; animated-hand crescents and directional connected-hit knockback, heavier foot-focused stomp fissures, and an approved forward-only damaging rubble line replace its radial slam. All 102 Java tests, 14 pack tests, 62 revised-flow dungeon assertions and 59 Rancor assertions pass. Published pack resource-pack-26.1.2-5ce4bfd2dde0, SHA-1 3ffb9eb5e6115aac5067b3958e791720330596d5 (425 files, 1064624 bytes); all 404 previous files are byte-identical. Temporary probes removed; normal server restarted cleanly at 14:45:28 local, with matching tested JAR/configs, no startup errors and verified hosted pack bytes. See docs/features/jabba-dungeon.md and docs/features/rancor.md. Next action: reconnect and `/event start jabba` to walk the nine-room palace route, verify caches/door presentation and playtest the refined Rancor.

Native worlds/admin/travel deployed (2026-11-09): removed EssentialsX Core and Multiverse-Core from the active runtime and plugin catalog/lock. MandoMC loads all five existing dimensions, preserving exact world arrivals, aliases, PvP/weather policy, first join and bed/Batuu respawn. Implemented /flyspeed, /mvtp, all four game-mode shortcuts, /heal, /back, direct admin teleports, player teleport requests, homes, /fly, /speed, /feed, /god, /vanish, /invsee, /enderchest, /time and /weather. Homes/death-return and all extra admin commands were explicitly approved; credits remain deferred with old Essentials userdata/balances retained. Creative public travel is immediate (including accepted requests); other modes retain the three-second stationary warmup. Consent, combat, safe destinations and normal cancellation remain enforced. Existing dungeon extraction now uses the same MandoMC world registry. Preserved concurrent source updates and resolved the WorldEdit /heal label collision. All 99 Java tests, 170 focused Paper utility assertions and 54 arrival/WorldGuard regression assertions pass. Final isolated checks used the exact deployed JAR (SHA-256 1f57c47782eff043db33e17b86463d5fab5cb31dd4575474c40ce28164fcab98). Full runtime backup retained under ignored .local/native-utilities-runtime-20261109-142454; removed vendor JARs are archived there. Normal server restarted at 14:25:06 local with ten plugins, no startup errors and both protected arrivals ready; no test plugins remain installed. Scoped diff checks pass. See docs/features/native-utilities.md and docs/commands.md. Next action: reconnect and client-check instant Creative /warp plus /sethome, /home and /back; inventory views support left-click edits with guarded transfer modes.

Rancor first pass deployed (2026-11-09): recovered original 750-health pig boss, scale-2 rig/large hitbox, six voices, swing/stomp patterns and damage/throw values. Added shared pre-attack facing; original animation-relative impact cues are preserved. Slam now triggers an expanding floor-matched rubble ring to its fourteen-block damage radius: hopping/spinning native block displays plus matching dust, no terrain edits, drops, physical falling blocks or extra damage. One wave per Rancor, four-wave/256-fragment global budgets, short expiry and source/plugin cleanup are configured in rancor.yml. All 88 Java tests, 14 pack checks and 44 live assertions pass, including the real spawn command, legacy model/attacks, ring timing/radius/materials, concurrency limits and unchanged terrain. Published resource-pack-26.1.2-e2dea8c86e0b (404 files, 1050623 bytes), SHA-1 ed8b2732f3df99e955a7d5184cbfe805d41d202b; previous assets/sound mappings preserved. Temporary probe removed; normal server restarted cleanly at 13:39:10 local with no startup errors, matching tested JAR/configs and anonymously verified new pack bytes. See docs/features/rancor.md. Next action: reconnect and summon `/mm mobs spawn Rancor` inside the intended room; client-check the rubble slam and legacy attack/throw balance before refinement.

Shared hostile facing deployed (2026-11-09): Boba turns before all three attack clips and follows the target through wind-up/launch; removed the flame-tick look toward its own projectile origins. Shared native/ModelEngine body/head rotation now covers Boba, Bossk, Gamorrean, Quarren, Twi'lek, ranged/melee Tusken and Massiff. Scripted attacks get a six-tick pre-turn while preserving animation-relative hit/projectile cues; ranged plant auras cover 52 ticks and yield facing to explicit tracking. Native melee faces before its attack state; Bossk retains its existing pre-turn/timings through the same rotation boundary. The user’s rule is recorded in docs/style-guide.md for future hostile imports. All 86 Java tests, 92 focused live facing assertions (13 attack cases/eight types) and 43 Boba regressions pass. Runtime configuration uses the existing mandomc file names with one shared hostile-facing file; no pack changes. Temporary probes removed; normal server restarted cleanly at 13:23:42 local with no startup errors and matching tested JAR/config bytes. See docs/features/hostile-facing.md. Next action: playtest a fresh Boba in his room and client-check turning before each attack; the other hostile mobs use the same facing standard.

Tatooine spawn-command unblock (2026-11-09): initial global mob-spawning deny blocked the real Mythic spawn command despite the earlier API-based encounter checks passing. Per user request, backed up and removed all Tatooine regions live; region list confirms no entries. Tracked Tatooine template is now empty so it cannot reintroduce the deny. Hoth protection is unchanged; user deferred Tatooine/Hoth WorldGuard setup. Native spawn_mobs remains false; no restart required. Next action: retry `/mm mobs spawn BobaFett` in the dungeon room and playtest the recovered legacy boss.

Boba legacy baseline and palace warp ready (2026-11-09): imported original Boba Fett model/voices/500-health stats, dodge, ground burst, jetpack jump shot, flamethrower and EE-3 player weapon without redesigning the boss. Shared catalog death loot preserves the 50% EE-3 chance and three independent 50% single-cell rolls. Current vendor schema, namespaced IDs, model reload attachment/native collision and finishing attack clips are compatibility adaptations. Captured AstuteFlamez's live Tatooine position outside Jabba’s Palace: 1711.845046707056, 100, 2201.7401780545574, yaw 81.4468, pitch -11.09995. Multiverse owns the exact Location; warp validation now accepts the pressure plate/slab-edge landing while retaining obstacle/hazard/support checks. Tatooine's original custom planet icon is restored at slot 43. All 86 Java tests, 14 pack checks and 43 focused live assertions pass, including actual attacks, movement, loot and exact warp facing. Published resource-pack-26.1.2-b81c58441b03 (367 files, 890606 bytes), anonymous startup verification SHA-1 677a03e713f44870ac87bf40a3160645036d15c0; all previous assets/sound mappings preserved. Temporary probe removed; normal server restarted cleanly at 13:05:30 local with no startup errors, source/runtime skills matching and deployed JAR matching the tested build. See docs/features/boba-fett.md and docs/features/tatooine-import.md. Next action: reconnect, `/warp tatooine`, summon `/mm mobs spawn BobaFett` in his room and playtest the legacy baseline before AI/balance refinement.

Tatooine imported for dungeon testing (2026-11-09): restored a clean local copy of the supplied legacy Tatooine terrain/POI data, excluding legacy entities/player/plugin state. Multiverse auto-loads `minecraft:tatooine`; `/warp tatooine` and Galaxy Map slot 43 use its spawn, initially the legacy warp near 2451.5, 32, 1539.5. WorldGuard protects terrain while permitting dungeon combat; map-preserving gamerules, disabled portals/weather and SpawnWorld respawn fallback are applied. Adventure arrival validates standing space without requiring a PvP safe zone. All 86 Java tests pass; 31 focused live assertions include persisted world loading, safe warp resolution and Bossk shooting. Temporary probes removed; normal server restarted cleanly at 12:48:53 local with no startup errors and a deployed JAR matching the tested build. No resource-pack change; native sand menu icon. See docs/features/tatooine-import.md. Next action: player uses `/warp tatooine`, reaches Boba's room and signals readiness; read live position/rotation/dimension and move Multiverse spawn there before starting Boba.

Bossk shot/gas follow-up (2026-11-09): single attack4 deals six health points (three hearts), all three attack2 hits total eight (four hearts), configured as Bossk-only final damage budgets; player Relby base damage remains one. Projectile profile snapshots preserve intent through animation changes. Gas uses native CAMPFIRE_COSY_SMOKE plus green dust at radius two. Fixed swipe executor's parent damage-event cast after observing real poison tick errors. All 86 Java tests and focused live tests pass, measuring exact six/eight health loss in full netherite without resetting immunity between burst hits and verifying one/three projectiles. The broader staged movement probe had intermittent fixture failures; no new full AI regression is claimed. See docs/features/bossk.md.

Bossk aim/facing/cloud polish deployed (2026-11-09): attack4 uses zero-spread, movement-led upper-body aiming with fresh LOS/range/protection validation, retaining damage 1. Added bounded turning before attack animations and ongoing native/model body tracking; live tests cover a moving target and a swipe target switching sides. Replaced guessed grenade offset with an empty rifle muzzle locator and current-pose transform resolution, including untracked models; release now matches attack3 recoil at tick 17. Shared cloud radius reduced from four to two blocks and green gas is mixed with actual CLOUD particles, not white dust. Gas locks now cancel movement without creating teleport corrections, avoiding false combat teleport warnings. All 84 Java tests, 14 pack checks and 81 live assertions pass. Model generation produces exactly the same published pack/hash; no pack update needed. Temporary probe removed; normal server restarted cleanly with tested JAR, matching skill/rig sources and two-block runtime cloud radius. Deployed/build SHA-256 match (`09f1c679497c33de216ba1b892d99713bb8aba7195a7afdc8ed7e0a2482b3780`). See docs/features/bossk.md. Next action: client-check smooth facing, aimed shots, launch appearance and smaller cloud on a fresh Bossk.

Bossk animation flow and usable dioxis deployed (2026-11-09): attack3 launches from the animated Relby barrel tip with launcher sound, attack2 fires exactly three shots, and attack4 fires once. After grenade release Bossk relocates rapidly, lets the cloud act for about 1.5 seconds, then plants for the single aimed shot; a separate combo gate prevents interruption. Health increased to 800. Confirmed damaging swipes launch players backward/upward; cancelled hits do not. Added right-click consumable `dioxis_grenade` using original legacy hand/inventory art; Bossk drops 1–3 on every death. One-second item cooldown, no consumption on rejected throws, Creative exemption, thrower immunity, protected-zone checks and attacker/victim combat tags use the shared gas implementation. Relby damage nerf is preserved. All 81 Java tests, 14 pack checks and 73 live assertions pass. Published `resource-pack-26.1.2-83d73a492448`; anonymous download verified SHA-1 `945cf77a2879961b3f9a56bbc2c11c7678e59b9d`; every prior pack file unchanged. Temporary probe removed; normal server restarted cleanly with 17 catalog items, expected pack/hash, no startup errors and a deployed JAR matching the tested build. See docs/features/bossk.md. Next action: reconnect for the pack, test a fresh Bossk and right-click a grenade from `/mmc give dioxis_grenade`.

Bossk swipe/timing/Relby tuning deployed (2026-11-09): opening combo now uses a short free-movement action gate, physically lunges toward the target at tick 5, checks its nine-damage swipe at tick 10, then plants for grenade/shooting. Live dash closed 2.76 blocks and hit from the old 5.5-block miss range. Grenade flight is 16 ticks with configurable 0.65-block arc lift (previously 25 ticks / three blocks). Both grenade patterns begin shooting about two ticks after landing instead of waiting through the old long gap. Relby base damage reduced from 14 to 1, armor wear from 4 to 1, falloff reduced proportionally, and Bossk uses body aiming/spread 2 instead of forced headshots. Six real head-height hits on full netherite left 14.60/20 health (2.7 hearts lost). All 81 Java tests and 64 live assertions pass; temporary probe removed, normal server restarted cleanly; deployed JAR and both vendor configs match the tested build/source. Pack assets/hash are unchanged. Next action: test a fresh Bossk and check lunge, grenade flow and reduced gun damage in the client.

Bossk first pass deployed (2026-11-09): recovered original rig/animations/voices, 400 health/8 armor, player Relby V-10 and boss bar. Mythic owns range-based navigation, varied ranged attacks and the close swipe → grenade → six-shot combo. Dioxis uses a visible dodgeable arc, green six-second player-only cloud, 1.5-second position lock with cosmetic hurt feedback, five-second poison and five-second re-stun immunity; it cannot damage/poison Bossk. Protection, combat tagging, expiry, teleport/logout/death and source-removal cleanup are included. Legacy fractional gun fire-rate schema repaired with a supported 17-tick semi-auto delay. All 81 Java tests, 14 pack checks and 42 live Bossk assertions pass. Published `resource-pack-26.1.2-86553bc82717`; anonymous download/startup cache verified SHA-1 `4aae3f9b827b8e4be2690101759af5c7187a986d`. Temporary probe removed; normal server restarted cleanly with 16 catalog items and no startup errors; deployed/build JAR SHA-256 match (`e7101d330227e6b935664221b3a48929fbd9727ec37b98817b16679878eb29a5`). See docs/features/bossk.md. Next action: reconnect for the pack, summon a fresh Bossk and playtest before refinement.

Jabba ranged AI follow-up (2026-11-09): Quarren/Twilek guards independently roll 2.5–4.5-second firing cooldowns with a 5–35-tick initial stagger. Native AI approaches firing range, retreats from nearby players and chooses nearby surface positions between bursts. A named 46-tick aiming aura plants the shooter through its animation, blocks reposition requests and automatically restores AI. Losing combat clears tactical movement. Six-shot patterns, damage and pack assets are preserved. All 79 Java tests and 71 live AI checks pass, including eight-guard cadence variation and real navigation/planted-shot/recovery checks for both types. Temporary probe removed; normal server restarted cleanly, and both deployed Mythic files match the reviewed source. Next action: spawn fresh Quarren/Twilek guards and playtest their combat movement.

Jabba pack published and deployed (2026-11-08): user explicitly approved updating/publishing the resource pack and grants ongoing permission for these updates. Published `resource-pack-26.1.2-b04bf65559e3` to the existing AstuteFlamez/MandoMC public release host. Anonymous download verified (611,964 bytes, SHA-1 `01c65419d774e7326b36bbeaecb3189bfc0b7dee`); startup selected this exact release and checksum. The prior approval block is resolved. Next action: reconnect and client-check the three guards and their weapons before tuning.

Jabba generic guards recovered (2026-11-08) on `bilal/jabba-generic-mobs`: original Gamorrean/Quarren/Twilek models, animations, voices, stats and attack patterns; SE-14C/A280 player weapons and normal iron-axe Gamorrean Axe; original weapon/ammo odds through catalog-backed Mythic death loot. Compatibility fixes include namespaced/current references, working 6/10/12 Gamorrean damage syntax, delayed-target checks, finishing attack clips and model attachment on load. Bosses, natural spawning and dungeon placement remain deferred. All 79 Java tests, 14 pack/tooling tests and 91 live Paper assertions pass. Temporary probe removed; normal server restarted cleanly at 22:58:40 local time with all 15 items and the three guard models; deployed/build JAR SHA-256 match (`d32d996ee65c81d2fdd19bb78104ffb62b20b3f658b015ae24c8ea70f2f966c2`). Verified 294-file pack SHA-1 `01c65419d774e7326b36bbeaecb3189bfc0b7dee`; pack-only commit `b04bf65559e32ab038fb15963216e255fb8337f4` is local on `bilal/jabba-pack`. Automatic approval review rejected the GitHub push for missing explicit public-destination/publication authorization. No push or release occurred; the server retains the prior hosted pack. See docs/features/jabba-generic-mobs.md. Next action: approve public pack delivery to AstuteFlamez/MandoMC, then client-check the three guards.

KOTH canyon wording/todo update (2026-11-08): user clarified the arena is a canyon; event name stays KOTH. Bundled, common and runtime event messages now say canyon, with matching Hoth warzone greeting. Added a small KOTH build/platform to late pre-release work. No terrain or capture rules changed. The current round finished normally before applying the event-only config reload. Hoth greeting was also reloaded through WorldGuard. All 75 Java tests pass. User requested no restart for at least two minutes; no restart is needed or performed for this pass. Next action: client-check the canyon wording; the small platform/build remains a late pre-release todo.

KOTH/events/warps port on `bilal/koth-events` (2026-11-08): adapted the legacy hourly framework, current/next/chances menu and admin lifecycle, plus three-minute continuous solo KOTH on the recovered Hoth map. Removing the holder resets capture; enemy presence alone does not. User chose rewards later: no chest, currency, key or item is awarded. Clans/group capture and pairwise scoring remain deferred. `/warp` (`/warps`, `/travel`) lists only Black Spire Outpost, Earth and Hoth; direct aliases and event-menu travel use the existing protected arrivals, three-second warmup and combat/movement/damage restrictions. Hoth terrain hashes matched its untouched legacy source before Paper migration; WorldGuard protects the map and safe arrival while allowing warzone PvP/weapon damage. Normal bed/spawn fallback is preserved. All 75 Java tests and 63 live Paper assertions pass; temporary probe removed; normal server restarted cleanly and deployed/build SHA-256 match (`b7fc372ee04897893268137c52fa25780e4f5fa418a0166cf279f00ccade990d`). The saved five-second saber recharge delay is now active. See docs/features/koth-and-warps.md. Next action: client-check `/warp`, `/events` and a round with `/event start koth`.

Build-order update (2026-11-08): user selected KOTH next. Remaining order is KOTH → Jabba → vehicles → crafting/progression → shops. Resource selling, basic blaster/ammo shops and vehicle purchases stay in Shops. Updated build-order.md and the player-experience summary; documentation diff checks pass. Clans and raids remain deferred; Tusken skirt polish remains at the end before release. Next action: begin the KOTH playable slice.

Saber durability follow-up (2026-11-08): replaced the repeated heat message with the native durability bar. Blocking/reflection spends one guard point per incoming damage point (1% with capacity 100), including WeaponMechanics hit-location/armor modifiers and Tusken level scaling; cancelled hits spend nothing. Throwing spends 75% gradually over 20 ticks, reaching 25% from full. Both repair at 0.5 points/tick after 30 idle ticks; exhaustion retains the 80-tick lockout without an instant refill. Native saber wear cannot break the item. Existing throw path, empty hand, metadata and once-only return remain. All 58 Java tests and 140 live Paper assertions pass; temporary probe removed, normal server restarted, and deployed/build SHA-256 match (`63e77c88a829f1cd2cc178b85de3ee18f3618c8b854f0ff6f90bc822592aac85`). See docs/features/vader-lightsaber.md. Next action: client-check the durability bar against ranged Tuskens and during throw recovery.

## Next action
Playtest a fresh Bossk for smooth pre-attack facing, accurate single shots, proper grenade launch and the smaller mixed CLOUD/green gas; confirm stun no longer emits teleport warnings.

Restored legacy Massiff skills, 50 HP/fixed scripted bite, movement multipliers, sounds and model options; retained level labels and current targeting safeguards. Original blueprint geometry/animations/embedded textures were already identical to legacy and remain unchanged. Added catalog Massiff Ribs with original food texture, native cooked-mutton behavior and configurable 75% single-item death drop. See [Massiff details](features/massiff.md). Plugin tests/build, pack build, YAML parse and semantic legacy comparisons passed. No runtime deployment or pack publication from this side conversation; the main thread's running server was left undisturbed. Next action: coordinated deployment and in-game Massiff movement/bite/food-drop verification.

### Side-conversation guard nerf (2026-11-09)
Applied the requested Quarren and Twilek damage reduction using separate NPC-only WeaponMechanics profiles: base damage 1, three torso-aimed shots per burst, spread 2 and armor wear 1. Player guns/drop identities and guard movement/cooldowns are unchanged. Added `se14c_guard.yml` and `a280_guard.yml`, patched only Jabba ranged skill references/repeat counts, and deployed matching runtime configs. WeaponMechanics loaded both profiles; the dependent Mythic reload was completed after its hook re-registration. Config/source matching and three-shot/max-multiplier budget verified; no server restart or test plugin was initiated by this side conversation. Actual netherite client damage remains to be playtested. Next action: summon fresh Quarren/Twilek guards and check the new damage in full netherite.

### Side-conversation guard damage retune (2026-11-09)
User found both guards too weak after the base-1 nerf. Raised only `QuarrenSE14C` and `TwilekA280` to 3.5 base damage; preserved three-shot torso bursts, spread 2, varied cadence and movement. Nominal full-netherite body-shot budget is about 2.1 hearts if all three connect. Config reload completed in dependency order and source/runtime profiles match. No source JAR replacement, server restart or probe installation from this side conversation. Live client balance is pending; unrelated BosskCombat poison-event cast errors were observed in the current log and were left to the main task. Next action: playtest full bursts against netherite before further adjustment.

### Guard damage balance reversal (2026-11-09)
User clarified Quarren felt harder-hitting and requested reversing the damage balance. Lowered only the Quarren NPC profile from 3.5 to 2.5 base damage and raised only the Twilek NPC profile from 3.5 to 4.5. Three-shot body aiming, cadence, movement, armor wear and player guns are unchanged. Updated source/runtime files match; WeaponMechanics accepted all 32 weapons and re-established its Mythic hook before the dependent Mythic reload. No restart or source JAR replacement. Next action: client-check the reversed guard damage balance in the same netherite gear.


Merged-branch cleanup (2026-11-09): deleted 15 local completed-feature branches and 11 GitHub feature branches after verifying every tip is an ancestor of main. Confirmed remote deletion and unchanged main/Jabba-related/legacy branch tips. The two clean robe worktrees are detached at their existing commits, preserving their files. Active Jabba development, uncommitted changes, release tags and published packs are preserved. No gameplay code or runtime changes; no new tests required. Next action remains completing and validating the excluded Jabba slice before integration.

Completed-feature integration (2026-11-09): main now combines the completed arrival/travel, E-11, robes and original icons, Vader saber, combat barriers/rules, sandy mobs/food/crafting presentation, galaxy warp assets, KOTH, native world/admin/personal-travel commands, saber durability tuning, global natural-slime restriction and server-list settings. Historical feature and pack branches are merged with their history preserved. KOTH/native utilities/saber follow-ups were extracted from a snapshot of the shared development checkout because those completed changes were still uncommitted there.

Jabba-specific work is excluded: generic guards and dungeon operation, Bossk/Boba/Rancor/dioxis assets and gameplay, Tatooine access and the shared facing implementation developed with those mobs. All legacy recovery branches remain reference-only. Main has exactly Batuu, Earth and Hoth public warps, four configured existing dimensions and KOTH as its only registered event. The separate active Jabba checkout and its uncommitted files are preserved. Its old branch tip shares the already-completed Tusken history; no Jabba-specific commits are merged.

Integration verification: 81 Java tests and 14 pack/tooling tests pass. The rebuilt 220-file resource pack matches the previously published pre-Jabba galaxy pack byte-for-byte (SHA-1 cc3e6022cadcfa690b04530a81f32f982af61587). An isolated Paper copy passes 168 native-utility assertions, 67 KOTH assertions and 54 arrival/WorldGuard assertions; the development server is not restarted or redeployed. The same JAR also passes 162 isolated saber assertions, for 451 live integration assertions total. The test server was stopped cleanly; the verified JAR SHA-256 is 0f1a60051815ae9638b69d61c2ad07fafd25568d1aef4bfed61ffe5a7413cb6a. This integration intentionally skips automatic pack publication so the active Jabba development server keeps its newer pack.

## Next action
Integrate this verified vehicle/config branch with the completed Jabba slice, then deploy their combined pack for a client vehicle playtest.

## Earlier development record (historical)
Client check accepted: user confirmed the latest robe icons/worn textures, gray one-space menu panes with empty recipe cells, food behavior and drops pass. These presentation/food checks are closed for this iteration. Next: balance saber blocking/reflection against ranged Tuskens, then add a substantial saber-throw stamina cost. Clans and both Tusken skirt fixes remain deferred.

Food integration complete: Dewback Leg restores 8 hunger points (four icons) and drops once per Dewback death; Massiff Ribs restore 4 points (two icons), retaining their existing drop chance. Existing owned stacks refresh food metadata without losing quantity. Combined build passes 52 Java tests and 1,921 live assertions, including actual native eating and one real collectible Dewback death drop. The currently published 211-file pack already includes all food textures and the accepted robe/icon fixes; its verified hash is unchanged. Temporary FoodProbe removed; normal server restarted successfully at 17:37:52 with no startup errors. Deployed plugin hash matches the combined verified build. Next: client-check the combined food behavior and presentation.

Gray panes/original icons correction: use GRAY_STAINED_GLASS_PANE with exactly one space as its name and hidden tooltip. Restore all four original robe inventory PNGs from e22f7a2; accepted worn armor textures remain intact. 52 Java tests and 350 live checks pass. Published `resource-pack-26.1.2-abb69968e525`; server restarted at 17:34:14 with verified SHA-1 `47e92a5e8b5642a0dca25e6d234fb6d202e4c2a2` and the probe removed. Next: verify the original icons in the client.

Presentation repair: consolidated accepted robe artwork, ribs texture/consumable glyph and recovered material badge into one pack. Menus use blank light-gray panes, with real air in unused recipe-grid cells. Existing owned hides/ribs refresh presentation on login/open while retaining quantity and other metadata. 51 Java tests, nine pack tests and 350 live assertions pass. Published `resource-pack-26.1.2-2eadee3b660d`; normal server restarted at 17:28:58 with verified SHA-1 `429bc11cc30658120c6c5ef4fc2379b113554b7f`, no startup errors and the temporary probe removed. Next: reconnect and confirm all four client presentation fixes. See docs/features/presentation-repair.md.

Bantha Hide texture follow-up: recover the legacy CMD-155 ronto_hide texture unchanged, rename it to bantha_hide, and use the namespaced model on the existing Bantha Hide catalog definition. Preserve its item ID, echo-shard base, drops and recipes. Pack validation passed (205 files); published `resource-pack-26.1.2-319b83a00799`. Startup verified SHA-1 `04826f64b6a8b9704fd3a99988b8488cec184c3d`; normal server restarted at 17:19:19. Client texture check remains.

Gaffi size/grip follow-up: increase physical item display scales by 25% and raise both third-person hand poses by one model pixel. Inventory pose and geometry preserved. Pack validation passed (202 files), published as `resource-pack-26.1.2-f9ae0dc250e4`. Normal server restarted at 17:07:49 with verified SHA-1 `f35822c1224a788ea4234bac82e0d93b9c8ff84f`. Client size/grip alignment awaits confirmation.

Tusken weapons/sounds: added catalog `gaffi_stick` using native iron-sword damage, attack speed and durability, with the existing melee Tusken stick geometry. Melee/ranged death events roll one matching weapon at configurable 10% chance; wildlife/despawns do not get these weapons. Both variants use a shared voice skill with the same volume/pitch and eight-second cooldown during combat and ambient calls. 47 Java tests, nine pack tests and ten live assertions pass, including native attributes, survival exemption and 6,000 vendor death-event samples (199 gaffi, 205 cycler, zero wildlife weapons). Pack `resource-pack-26.1.2-3ae092e179b0` is published and startup verified SHA-1 `48164cd2a40414238ff47ca7175780a0ab15c081`. Normal server started at 17:05:03 with the probe removed and no startup errors. Next: client-check gaffi poses, drops and ranged voice frequency; other drops and skirt work remain deferred.

Tusken rifle grip follow-up: user isolated the visual problem to accelerated combat animation. Preserve original keyframes and all Override flags; keep 1.3x combat navigation, restore normal 1x walk playback during combat, and remove repeated combat-timer walk-state writes. All 58 live checks pass, including unchanged shot timing/facing and faster navigation with normal playback. Temporary probe removed and server restarted. Next: confirm the rifle grip during combat movement in the client.

Tusken speed/animation feedback: ranged combat navigation and walk playback reduced from 1.5x to 1.3x. Every animation on both Tusken variants now has Override enabled; keyframes and deferred skirt work remain untouched. All 58 focused live checks pass, including the loaded flags, faster-than-idle movement, shot timing/facing, repositioning and return to calm. Pack validation passes with identical bytes; temporary probe removed and normal server restarted. Next: confirm animation blending and reduced combat speed in the client.

Ranged Tusken combat movement follow-up implemented: 1.5x combat navigation and walk playback, pursue into 16-block firing range, retreat from players within eight blocks, and choose nearby 3–5-block surface positions between shots (one new destination per second). The named aiming aura prevents combat movement throughout the existing 46-tick planted shot pose; the real projectile still fires at tick 18. Mythic threat tables remain the combat-state owner; dropping combat clears the fast path and restores normal walk playback/wandering. All 47 Java tests and 48 focused live Paper assertions pass, including real native AI pursuing faster than calm movement, automatic repositioning, no sliding while firing, movement resuming afterward, and return to calm on target loss. The previous timing, visible facing, cancellation and walking checks still pass. No model/pack/keyframe changes; both skirt fixes stay deferred. Temporary probe removed; the normal server restarted successfully at 16:46:28 with all five mob types ready and no skill-configuration errors.

Tusken aiming/timing/locomotion follow-up implemented: plant feet for the 2.3-second firing pose, track the target through an 18-tick (0.9-second) wind-up, then fire the real CyclerRifle projectile at recoil onset with fresh health/range/LOS checks. Both Tusken attack clips finish instead of holding, allowing automatic walk animation to resume. All 47 Java tests, nine pack tests and 33 focused live Paper assertions pass, including actual visible-model orientation toward a moved target at firing time, exactly one shot at tick 18 with none earlier, late range/cover/death cancellation, AI restoration, and automatic walking before/after attacks for both variants. Rig, texture, geometry and all keyframes are unchanged; the regenerated client pack is byte-identical to the deployed release. Skirt animation fixes for both variants are recorded as late pre-release polish in docs/build-order.md and remain deferred. The temporary probe is removed; the normal server restarted successfully at 16:36:13 with all five sandy mob types ready and no skill-configuration errors.

Ranged Tusken animation follow-up: user requested the original model with attack Override enabled. Restored the legacy rig (removed the added collision-box cube), preserved all original geometry/keyframes, and set only `attack.override=true`. Spawn/load model mechanics retain the native zombie hitbox with `h=false`. Updated embedded-texture Blockbench export is ready. All 47 Java tests and nine focused live Paper assertions pass: ModelEngine loads attack Override, the restored rig attaches, native 0.6 x 1.95 collision remains, the vanilla base stays hidden, and attack playback starts. Regenerated pack validates and is byte-identical to the deployed pack (`48f69ed9ccc1a06f550d953451a8b3248212832c`), so no pack release is needed. Temporary probe removed; normal server restarted successfully. Client animation appearance awaits confirmation. ModelEngine reports the expected missing model-hitbox warning; `h=false` deliberately retains the tested native collision.

Cycler client feedback follow-up: corrected the reversed normal/scoped/sprinting first-person display transforms and explicitly supplied both hands. Ground display rotates onto its side, uses uniform 0.85 scale (about 1.38 blocks long), and offsets the model toward the ground. Visible geometry, UVs and mob animations are preserved. The later animation follow-up above supersedes the original external-edit handoff; embedded-texture blueprint and rifle-only exports are available. Pack validation passed (200 files). Published `resource-pack-26.1.2-c97da575febb`; the anonymous download matched SHA-1 `48f69ed9ccc1a06f550d953451a8b3248212832c`. Automatic server restart completed at 16:14:10 with that URL/hash and all five sandy mob types ready. Both embedded-texture Blockbench exports are ready for the user. Revised client rendering awaits confirmation.

Current mob slice on `bilal/tusken-mobs` (includes the completed combat-barrier commit): preserve game mode on login/world change by disabling Multiverse enforcement; implement levelled sandy encounters with both Tusken variants, the actual CyclerRifle, banthas, dewbacks and massiffs. Desert, Badlands and Eroded Badlands replace natural vanilla spawning. Patrols have 2–4 mixed raiders plus 0–2 banthas and 0–2 massiffs, capped at six; independent wildlife groups are 1–3 of a single species. Levels roll randomly 1–5 with members within one level of the leader. Shared population budgets prevent overlapping players multiplying the allowance. Drops remain deferred. Details: docs/features/sandy-biome-mobs.md and docs/features/preserve-game-mode.md.

47 Java tests, nine pack tests and 76 live Paper assertions pass. Live checks cover biome replacement, protected placement, real group spawning, all five attached models, authoritative levels, health/speed behavior, CyclerRifle catalog generation, actual level-scaled player damage and combat tags, safe-zone denial, Creative/Spectator preservation through both Multiverse event handlers, and Mythic firing a real vendor projectile. An NPC projectile has no inventory stack; saber reflection now obtains a vendor weapon template instead of throwing a null-pointer error. Model appearances, item poses, encounter density and multiplayer combat feel still need client playtesting. Pack `resource-pack-26.1.2-8e3136fd1d49` is published; its anonymous download matched SHA-1 `37aa12d9942fb1569742a3f60946227582c87fde` (200 files). The normal 12-plugin server started automatically at 16:06:41 with the tested JAR, all five mob types, eight catalog items and the new required pack. The temporary MobProbe is removed. The normal project checkout is now on `bilal/tusken-mobs`; the preceding queued-bug notes were preserved in a Git stash before being superseded by this completed status.

Current slice on `bilal/combat-barriers`: added client-only red stained-glass walls at nearby effective WorldGuard safe-zone edges while the existing 15-second tag is active. Untagged players see normal terrain. Full movement segments are checked, including vertical/fast entry; boats and living mounts cannot carry tagged riders inside. WorldGuard priorities remain authoritative. Expiry, death, logout, moving away and shutdown clear the visuals without editing real blocks. All 42 Java tests and 42 live Paper assertions pass; the temporary probe is removed. Normal 12-plugin startup, MandoMC status and identical build/deployed hashes verified after automatic restart at 15:51 local time. Client appearance/feel remains a playtest check. See docs/features/combat-barriers.md. Current gameplay build SHA-256: d2e940876b7adb11b10d98dc5ef6ea62c973b3c340eaa97fc7433c9e401a7f56.

Requested first-join reset completed during a clean stop. The native player data, old copy, statistics and advancements were backed up with verified hashes before reset; Essentials/MythicMobs files were backed up but retained. Backup manifest: `.local/backups/player-reset-20261108T213507Z/manifest.json`. The account rejoined at 15:39 and its new saved data confirms the starter-kit/tutorial flags and the E-11 plus 64 standard plasma cells. Do not reset it again automatically; the user has already started this test.

Previous slice on `bilal/combat-basics`: implemented explicit survival restrictions (elytra, enchanting, potions, vanilla weapons, Nether/End), retained native repairs, one 15-second mob/PvP combat timer with decimal sidebar and travel denial, full-loss combat logout, and a once-only first-join kit: four stone tools, 64 steak, four Desert Robes pieces, E-11 and 64 standard plasma cells. Previous accepted saber work is checkpointed as `1ca5b6c`. All 33 Java tests and 80 live Paper assertions pass, including real E11 player damage/tagging, first-join delivery, kit ownership/capacity, restrictions/repairs, unloaded dimensions, timer expiry/scoreboard restoration, preserved team rules and exactly one native logout death/drop pipeline including the airborne saber. A cancelled-teleport interaction with Essentials was fixed by denying travel at LOWEST priority before it can grant teleport invulnerability. Survival keep_inventory is confirmed false. The temporary probe is removed and the tested build installed. See docs/features/combat-basics.md.
Robe icon correction (2026-11-08): the user accepted the new worn/entity robes and clarified that the original inventory icons must stay. Restored all four inventory PNGs byte-for-byte from `4b41b45`; the accepted worn textures and equipment JSON are unchanged. Removed the superseded icon crop recipes and restored their legacy provenance. Verified that the built ZIP differs from the previous live pack in exactly the four original icon PNGs; all other pack entries are unchanged. Nine pack checks pass. Published `resource-pack-26.1.2-e22f7a2ac17d` with SHA-1 `4267d55bbb53c8fdb66555c170eacc7c534598d7`; the anonymous download and active server cache/properties match. Paper restarted cleanly at 16:04 America/Chicago with this release. Next action: reconnect to confirm the restored inventory icons.

Robe artwork replacement on `bilal/robes-texture` (2026-11-08): the supplied 128×64 sheet is now the worn outer texture, with matching pants and four inventory icons cut from the same artwork. Removed the old overlays and changed the undyed equipment color to white. Original artwork/crop coordinates are recorded under `resource-pack/artwork/`. Pixel checks and front/back preview inspection pass; the pack builds with 49 files (SHA-1 `dd9a439301907ebf36f11cc332c0c0e1a91ba3f9`), all nine pack tests pass, and `./scripts/build.sh -o` passes all 33 Java tests. Changes are isolated from ongoing mob work. The identical ZIP was published as `resource-pack-26.1.2-e6e6d89e49e1` from the asset-only `bilal/robes-pack-release` branch. Anonymous download hashes match. The existing server restarted cleanly at 15:59 America/Chicago and selected this URL/hash; actual client appearance remains unverified. **Next action for this branch:** reconnect in Minecraft 26.1.2 and check the four worn pieces, inventory icons and explicit dyeing. See docs/features/desert-robes.md.

Current slice on `bilal/combat-basics`: implemented explicit survival restrictions (elytra, enchanting, potions, vanilla weapons, Nether/End), retained native repairs, one 15-second mob/PvP combat timer with decimal sidebar and travel denial, full-loss combat logout, and a once-only first-join kit: four stone tools, 64 steak, four Desert Robes pieces, E-11 and 64 standard plasma cells. Previous accepted saber work is checkpointed as `1ca5b6c`. All 33 Java tests and 80 live Paper assertions pass, including real E11 player damage/tagging, first-join delivery, kit ownership/capacity, restrictions/repairs, unloaded dimensions, timer expiry/scoreboard restoration, preserved team rules and exactly one native logout death/drop pipeline including the airborne saber. A cancelled-teleport interaction with Essentials was fixed by denying travel at LOWEST priority before it can grant teleport invulnerability. Survival keep_inventory is confirmed false. The temporary probe is removed and the tested build installed. See docs/features/combat-basics.md.

User sequencing supersedes earlier recommendations: **blocking, reflection and throw stamina work wait until the first mobs that shoot blasters exist**. Added accepted todo: existing Tusken Raiders, banthas, dewbacks and massiffs spawning in sandy SurvivalWorld biomes without a Tatooine location; see docs/features/sandy-biome-mobs.md. No mobs/spawn rules implemented in this slice. WeaponMechanics continues to own ammo consumption. Clan/FactionsUUID work stays deferred.

Vader single-oval follow-up on bilal/vader-lightsaber: user rejected the latest crossing path as a figure-eight and asked for rounder/circular pathing. Replaced the waypoint spline with one analytic oval, modestly fuller ends, and whole-loop aiming through the selected mob. There is no crossing waypoint or separate turn segment. Accepted reach, spin, tilt, variation, damage and empty-hand ownership remain. All 28 Java tests pass, including 300 styles checked for convexity and one circulation; all 68 live Paper assertions pass. The tested build is installed, the temporary probe removed, and the controlled test server stopped cleanly. The user restarted the existing console; normal 12-plugin startup completed at 12:11:43 with the saber enabled. The user accepted the current saber throw as done on November 8. Throw path, variation, hit response and empty-hand behavior are closed for this iteration. Blocking and throw-stamina work remain deferred. Recommended next action: draft one hostile ranged mob to enable the planned blocking playtests.

User sequencing: defer blocking gameplay tests until intended hostile mobs exist; after implementing/validating blocking, make saber throws consume a large amount of stamina. No stamina amount chosen and no throw stamina charge added in this pass.

Vader’s Lightsaber is implemented on bilal/vader-lightsaber: `/mmc give vader`, native melee attributes, original JustTimm blade/hilt/blocking models, directional E11/arrow reflection, player-owned guard heat and a bounded returning throw with persisted ownership while the hand is empty. JustTimm credits/thanks/links are inside credits.txt in the pack. The unchanged upstream pack is sent from the official CDN; no JustTimm artwork is rehosted. Details: docs/features/vader-lightsaber.md. The user confirmed robe icons now work.

Desert Robes and `/mandomc give` are implemented on `bilal/desert-robes`. `/mmc` is the root alias. The admin browser groups all six current custom items into categories with 45 entries per page; click gives one and shift-click gives native maximum stack. `mandomc.items.give` and `mandomc.items.reload` default to operators. Four legacy robe names/descriptions, Uncommon/Armor badges and the accepted blank line are preserved. Native leather behavior remains intact; item/equipment assets are namespaced. See docs/features/desert-robes.md. Crafting is deferred.

Accepted item-tooltip standard is recorded in docs/style-guide.md: rarity/category badges, blank line, gray description, compact yellow keybind controls only where applicable. Ammo now has matching spacing. Unused drop/reload bitmap providers and textures are removed; common/weapon/ammo badges remain.

Server control (2026-11-08): the user requires automated starts/restarts with no manual Enter requests. Use `./scripts/server-control.py start|stop|restart|status` and `command '…'`. It starts detached with a persistent FIFO console, verifies process identity/runtime before stopping, waits for clean shutdown/startup and refuses duplicate/unrelated listeners. `server/start.command` now opens a persistent optional console view that survives these restarts. No Terminal UI access is needed; do not revert to asking the user for a restart. This is on-demand control, not boot autostart or a crash restart loop. Automatic detached startup, idempotent duplicate start, console commands and clean stop/restart are verified. The normal 12-plugin server is running with the temporary probe removed; five controller safety tests pass. Gameplay build SHA-256: 5b7e8258436e44941ffa67dd1762557f9765e4f6e2e779f32184ebfa7d70b8d9.

E-11 tooltip trial: replaced the drop/arrow/reload image row with yellow `[<key:key.drop>] Reload` in the tracked and live weapon config. The keybind component follows the client’s drop-key binding. `wm reload` succeeded with all 26 weapons loaded; existing items need a fresh `/wm get E11`. Added a blank line between the Common/Weapon badges and description; the subsequent `wm reload` also succeeded. Next visual check: tooltip spacing and compact yellow reload hint.

E-11 feedback follow-up: restored the exact legacy name/lore and five original image glyphs, moved glyph textures into mandomc/textures/font/item_labels, and added a safe-zone shooting-denial message. Survival protection now covers only chunk (-9,-9), x/z -144..-129, with a safe middle-block arrival at (-135.5,73,-135.5). WorldGuard and Multiverse remain the authorities; no new production Java.

Current E-11 work: `bilal/e11-blaster` adds only the recovered E11 and its plasma-cell/red-bolt dependencies, explicit pose models and four original sounds. No MandoMC production Java or vendor versions changed. Legacy tuning is preserved; optional Cosmetics/Plus binaries are absent from the supplied backup. See docs/features/e11.md for installation, differences and client checks.

Previous milestone: `bilal/spawn-teleport` extends the arrival branch with `/spawn` -> SpawnWorld and temporary `/survival` -> SurvivalWorld (Multiverse alias of the existing dev_world). Both use one configurable three-second countdown with colored titles, rising sounds, position-only cancellation and a double-helix arrival effect. Six unit tests and 53 live-world/simulated-player assertions pass. The feature is deployed locally; visual/audio feel awaits a client walkthrough. The future tutorial library is recorded in docs/commands.md and remains deferred.

## Accepted direction
Laptop development, selective recovery, and the public/custom division in architecture.md. Design player experience, choose playable feature order, build parameterized systems, then configure content. Merge features after validation and satisfaction.

New arrivals start in the existing SpawnWorld map, receive a short tutorial, and go to survival to establish a base. Death loses carried equipment; group stockpiles support re-equipping. The first friends playtest should combine the discussed systems in a rough integrated version; individual development slices build toward it.

Survival has a fixed protected landing zone. Solo players can create a group and claim a starter base outside protected spawn without a credit requirement. Respawn priority: group home, valid bed, SpawnWorld. A possible three-hour group creation cooldown remains tentative.

Clans is the accepted player-facing name. `/clan` and `/cl` remain proposed commands. The user deferred FactionsUUID-dependent clan membership, claims, homes and related integrations on 2026-11-08; do not start those next.

Combat blocks voluntary teleports; logging out in combat causes death. First join grants a basic blaster, vanilla tools and food once. Starting credits remain undecided.

Lost equipment is reacquired through its original acquisition route if no stockpile is available. Credits come from both resource selling and activity rewards. Resource planets are deferred, alongside force powers.

Accepted acquisition loop: sell survival resources to buy basic blasters/ammo; craft basic armor from survival materials; earn credits and rare components through KOTH/Jabba; craft lightsabers and advanced equipment with those components. Prices, recipes and quantities are still open.

The user wants a large power gap between basic and top-tier equipment. Their existing saber approach uses shield models/blocking, reflection and a returning throw. Keep configurable guard/overheat limits. Updated 2026-11-08: enchanting, potions, elytras and Nether/End are disabled. Remove ordinary swords, bows, crossbows and shields; recognized custom sabers remain exempt. Normal repair remains available; new enchantments are denied.

Jabba is a scheduled shared PvP dungeon with open loot. KOTH victory/capture belongs to groups, with solo participation allowed. Both events allow players to re-equip and return after death. Under the user's delegation to conventional KOTH rules, use continuous group capture, reset when all holders are cleared out, and a configurable three-minute initial timer. Enemy presence alone does not reset it; this differs from the recovered implementation.

Warpoints are pairwise net-kill scores, starting at zero. One opposing-group kill is +1 for the killer's side and -1 in the reverse view; unrelated pairs are unchanged. KOTH/Jabba PvP counts. A configurable net-kill lead gives only the leading group breach rights against that rival, including while defenders are offline. The numeric threshold is undecided. Approved explosive breaches and accessible chest looting are allowed; defenders retain ownership. Passive time-based regeneration is not part of this model.

When an active attacker's lead drops below the threshold, that score drop starts a configurable continuation window for the same pair. Unrelated groups can enter a breach and pick up dropped items, but cannot break blocks or open the owner's chests. Timer duration, active-raid detection and retrigger behavior remain feature-brief details.

Aircraft are transport-only initially; aerial combat is deferred. Vehicles start as credit purchases; all equipment, including blasters and vehicles, eventually moves toward crafting. Only the placing player may pilot; anyone may occupy passenger seats, with the same permission intended for future gunner seats. Enemies may destroy vehicles outside protected areas but cannot pilot them. Destruction permanently loses the vehicle. The placer can pack it into an inventory item only while stationary, empty and out of combat.

Research-backed travel recommendation is recorded in docs/player-experience.md as a proposal, not accepted policy: free commands/menu plus optional themed terminals, fixed public arrivals, group home, and a proposed five-second warmup. Published server guides support this as a comparable design; player preference remains a prediction to test.

## Implementation
Repository layout is `plugin/` for Java source, `server/runtime/` for the ignored runnable server, and `resource-pack/` for the new pack source. Paper 26.1.2 build 74 / Java 25 is the newest documented common baseline verified for the selected plugin stack; 26.3 is newer but is not the validated dependency target. Exact artifacts are pinned in server/paper.lock.json and server/plugins.lock.json.

All selected public vendors are installed fresh: WeaponMechanics, MechanicsCore, PacketEvents, ModelEngine free edition, MythicMobs, FactionsUUID, WorldEdit, WorldGuard, Multiverse-Core, EssentialsX Core and Vault. With MandoMC, all 12 plugins enable together. FactionsUUID uses the complete official Maven 4.6.0 artifact. MythicMobs is the official 5.14.0 release whose descriptor reports 5.14.0-SNAPSHOT-local.

MandoMC validates both arrival destinations and WorldGuard protection. A shared TeleportService owns request deduplication, three-second warmups, movement/damage/logout/death/world-change cleanup, titles/sounds and bounded arrival spirals. Looking around does not count as movement. Both commands are usable from either world; destination resolution runs again at completion. CombatService now owns a shared 15-second mob/PvP tag, decimal sidebar, travel refusal and logout death. The provisional travel-only tag has been removed. The existing tutorial text and first-pack persistent marker remain temporary.

`ArrivalCommands` registers feature commands; handlers select destinations and delegate rather than adding timers or a central command switch. See docs/commands.md for permissions, extension steps, configuration/migration, lifecycle and integration boundaries. `teleport.yml` replaces the removed arrival.warmup-seconds key; messages use MiniMessage templates with additive bundled defaults.

Multiverse loads the copied BlackSpireOutpost as `minecraft:spawnworld` (SpawnWorld) and owns first-join placement, world spawn coordinates and adventure/survival game modes. The restored entrance comes from the old Essentials spawn near (-0.25, 93, -16.25); the old world default (0, 4, 0) was unsafe. Paper migrated the map into the ignored dev_world dimension container. The original supplied backup is unchanged and its old playerdata/statistics were not imported.

WorldGuard protects all SpawnWorld and a survival landing at x/z -144..-129 inclusive (chunk -9,-9), y -64..319, around the existing dev_world spawn. Boundaries show greeting/farewell messages. Both areas deny edits/PvP/destructive actions and make players invulnerable. SpawnWorld is adventure mode, with natural mob spawning/random ticks/day advance disabled; survival retains normal day progression and random ticks. Bed/anchor-aware SpawnWorld respawn fallback is configured; group-home priority remains next. Starter kit and combat basics are implemented in the current slice; raids, events, vehicles and group branding remain unimplemented.

The server binds to localhost:25565. Launch with `./scripts/start-server.sh` or `server/start.command`; type `stop` to save and exit. See server/README.md for exact setup and restoration instructions. WeaponMechanics automatic pack sending is disabled. Pack changes on main publish a versioned GitHub release through Actions. Startup verifies the newest release matching the pinned Minecraft version and applies the URL/hash/UUID/required prompt together, with a verified local cache for temporary network failures.

The new pack builds from `resource-pack/src/` with `./scripts/build-resource-pack.py`, targeting resource format 84.0. It includes the E-11 model, aim/sprint variants and texture recovered from the pinned MandoPack commit. Its item_model keys now drive the recovered E-11 normal/aim/sprint poses; ammo, projectile and sound assets are also included. Remaining assets and ModelEngine blueprints must be recovered feature by feature. Client visual verification is pending.

The player experience, FigJam diagrams and proposed feature order remain recorded: arrival/protection, group base/travel, combat, supplies/progression, KOTH, Jabba, vehicles, raids. Pairwise kill recording lands with combat. See docs/features/arrival-and-protection.md for the first slice and docs/recovery.md for legacy code.

## Verification
Vader model follow-up: active Lunar client log showed all three workshop models missing and no upstream pack download. The initial server-pack load happens before the play-phase callback used by our delivery hook. Upstream delivery now runs on join and deduplicates the callback fallback; statuses are logged. No model files changed. Deployed build matches the compiled JAR; real client reconnect reported ACCEPTED, DOWNLOADED and SUCCESSFULLY_LOADED for the upstream pack at 10:32. The active Lunar client log no longer reports missing Vader models on that reload.

Vader: 14 Java tests and nine pack tests pass. Final live Paper probe passed 33 assertions for native item attributes, reflection ownership/aim/speed, safe-zone policy, inventory reservation, automatic return without duplication, logout cleanup and overheat. Required upstream-pack delivery, no pack resend loop and denied offhand use also pass. Original upstream archive checksum and all five referenced/parent models plus textures resolve. Published pack resource-pack-26.1.2-38f01c0a482b, SHA-1 5100e15ea29538fd5085b48e6f695b0a4382e822, was downloaded anonymously and verified including credits.txt. The temporary probe was removed for the final same-console restart. Client visuals and authenticated multiplayer combat remain unverified.

Robe-only GUI invisibility diagnosed in the 26.1.2 client code: RGB-only dye defaults retained zero alpha. Corrected all four inventory defaults to opaque white (-1), added pack-builder validation and regression tests. Prior overlay/tint correction was incomplete. Worn armor is unchanged. Nine pack tests pass. Published and anonymously verified resource-pack-26.1.2-b243d773864e, SHA-1 63d3024a6e2f81bf2badf86ec7695114d76ae18a. Requested a clean restart through the verified existing console launcher; startup selected the corrected URL/hash. Client confirmation remains pending.

User confirmed worn robe textures look good, but reported funky inventory icons. Corrected their extra brown tint and removed mismatched icon overlays; worn equipment remains unchanged. Published and anonymously verified pack resource-pack-26.1.2-7bb73aa1974e (42 files; SHA-1 f1fff0814dac1137a467be18cf5a44f9aecf5ff5). The user authorized a new Terminal tab; startup selected the corrected pack URL and hash through the reusable launcher. Client icon check remains pending.

Desert Robes: ten Maven tests and six pack deployment tests pass. The live Paper item probe passed 80 assertions using isolated simulated-player inventories: native armor slots/equip sounds/durability, model/PDC identity, dye/enchantment serialization, pristine templates, vendor generation, rejected reload preservation, duplicate IDs, 47-item pagination, permissions, recipient delivery, max stacks, blocked menu transfers and full/offline recipients. Pack build: 45 files, SHA-1 f4b7de9b26576e97f3dd8923e800f8deca293613. Client rendering and real mouse interactions remain unverified. The temporary probe was removed after passing. Pack resource-pack-26.1.2-10bb628856d3 is published, its anonymous download checksum matches, and startup selected that URL/hash.

Item-standard deployment: pack `resource-pack-26.1.2-59e8bdb76485` is published; startup selected SHA-1 `ce4dba773808913f13d0a32b2b3a2020128f5392`. The previous agent-console process was stopped cleanly and server/start.command was opened in Terminal for the user’s console access. New ammo items show the accepted blank-line spacing; existing item lore is not rewritten.

Item-standard cleanup: the pack builds with 23 files, all remaining font texture references resolve, and no active config references the removed drop/reload glyphs. Ammo spacing is deployed; WeaponMechanics reload succeeded. The next gameplay slice in docs/build-order.md is one basic armor set, then the first shield-based saber; remaining E-11 client checks stay on the combat checklist.

Latest deployment: `0fcd2b0` is pushed, and pack `resource-pack-26.1.2-0fcd2b06f238` is published and selected by server startup with verified SHA-1 `b49b10dc2094688fbb2e0ec9e711f9176f26d21a`. The ordinary 12-plugin server restarted cleanly with arrival enabled and both test plugins removed. Reconnect for the pack; obtain a fresh E11 to replace any item carrying the previous stored lore. Client glyph rendering remains to be checked.

Glyph/safe-zone follow-up: six Maven tests and six pack-deployment tests pass. The pack builds with 25 files; exact legacy Name/Lore text and all five glyph image bytes match the supplied source. The E-11 probe passes 56 assertions including restored glyph lore and both region denial messages. The new centered landing required removing one natural short-grass tuft; surrounding terrain is unchanged. The updated arrival probe passed 54 assertions, including safe footing, the new chunk edges and central landing. Both temporary test plugins are removed before normal play.

E-11 deployment: feature commit `e5071d2` is pushed on `bilal/e11-blaster`; main remains unchanged. Pack release `resource-pack-26.1.2-e5071d26fb33` is published. Startup downloaded and validated SHA-1 `0ac45a70fa62d64c409adf07e3168720d4195d4c` and applied the matching URL/hash. GitHub public listing briefly cached the previous release; the next restart selected the new one. All added media were verified against the original already-public MandoPack archive; no purchased binaries were published.

E-11: six Maven tests and six pack synchronization tests pass; the 19-file pack builds and all configured model/sound references resolve. Missing custom sounds are rejected. The temporary Paper probe passed 52 assertions: generated item identities/CMD, normal/aim/sprint transitions, plasma ammo and empty-magazine handling, red-bolt model, safe-zone boundaries and real entity hits (incoming hit blocked inside the landing, damage applied outside). All 12 ordinary plugins load with 26 weapons (25 untouched vendor samples plus E11), two ammo definitions and 11 projectiles, without configuration errors. The probe is removed after testing. Client rendering/audio, complete inventory reload and multiplayer combat-tag behavior remain manual checks.

Spawn travel: six unit tests pass (world configuration and camera/position movement rules). The updated temporary Paper probe passed 53 assertions, including exact 3/2/1 title text, no teleport before 60 ticks, both destinations, command ownership, sound/title emission, duplicate prevention, movement/logout/mount/world-change cancellation, combat refusal, stale/missing destinations and cancelled teleport handling. It also reruns the existing WorldGuard/tutorial checks. These use simulated players with live worlds/vendor APIs, not rendered Minecraft-client observations. The test JAR is removed before ordinary play.

Arrival: `./scripts/build.sh` passes with four configuration tests. A temporary integration plugin ran 43 passing assertions against actual loaded worlds/WorldGuard plus simulated non-op player callbacks: safe footing; block/PvP policy at all four landing boundaries; building permitted outside; unprotected/missing destinations rejected; public command ownership; pack-gated tutorial and serialized persistence marker; replay; duplicate departure handling; move/logout/mounted/world-change cancellation. This is API/callback coverage, not an authenticated multiplayer gameplay test. The probe is removed from the ordinary runtime. Multiple clean stops/restarts retained the imported map, spawn settings and regions. Live pack rendering, map appearance, actual new-player placement and non-op interactions await the client walkthrough.

Git: reviewed runtime YAML configuration and sanitized secret-bearing config templates are now tracked; all world files and installed plugin folders under server remain ignored; top-level `plugin/` source remains tracked. No map payloads or installed plugin files are tracked. The original 64x64 server icon is tracked in `docs/assets/server-icon.png`, shown in the GitHub README, and copied to the runtime by startup. Config templates contain only sanitized settings. The original map is an external backup, not a Git asset.

Maven verify passed with the pinned 26.1.2 API and produced the deployed MandoMC.jar. All 12 plugins enabled together; the plugin list, `/mandomc`, FactionsUUID list and Vault's EssentialsX economy bridge were checked. A Minecraft status handshake returned Paper 26.1.2 at 127.0.0.1:25565. Clean stop/restart and loading the existing test world were verified. This establishes boot compatibility, not gameplay correctness. The user confirmed a successful client join before this arrival deployment; the new route still needs a real-client walkthrough.

The pack builds without downloads, has root pack.mcmeta, and validates JSON plus local item-model/model/texture references. Two builds produced the same ZIP hash; missing referenced assets fail the build. Six deployment tests pass: compatible release selection, property preservation, checksum rejection, network failure cache fallback, incompatible cache rejection and running-server protection. The first GitHub Actions run succeeded (42136788904); the public release ZIP downloaded without authentication and matched both hashes. Paper stopped cleanly, synchronized the release settings, restarted with all 12 plugins, and is listening on localhost:25565. Runtime server.properties contains the versioned URL, SHA-1, stable UUID and require-resource-pack=true. Resource-pack rendering and gameplay integration await a client test. Generated packs, downloaded JARs, worlds and local tools are ignored by Git. Documentation, JSON and shell syntax were checked.

Earlier recovery verification remains valid: all 294 legacy feature files matched their original Git blobs across 16 recovery branches; the full snapshot preserves obsolete docs and old main. FigJam diagrams were reviewed during the design checkpoint.

## Historical next action before integration
Balance saber blocking/reflection against the ranged Tuskens, then implement the planned saber-throw stamina cost. Both Tusken skirt fixes remain deferred until late pre-release polish.

## Open
Clan command aliases, starting credits, later travel, sandy-biome spawn/combat tuning and loot tables, defense and throw stamina after that mob, group creation cooldown, claim capacity, warpoint threshold/edge cases, raid-window duration/refresh and active-raid detection, explosive/block limits, KOTH reward delivery, event schedules, recipes/prices, vehicle redeployment details and content depth for the integrated playtest. Resource planets, aerial combat and themed replacement swords/bows are deferred. Continue through concrete player scenarios and the proposed playable slices. The arrival slice is deployed; the remaining gameplay systems are unimplemented.

Temporary interface note (2026-11-07): `/tutorial` and `/survival` are development-only commands. Their behavior is available for testing; the final onboarding/travel interface is undecided.

Repository configuration follow-up: `WORLD_SOURCES.txt` inventories active and archived maps with source-link placeholders, installation paths and fallback options. Runtime uses a file allowlist; logs, caches, credentials and player data remain excluded. No live gameplay settings were changed in this follow-up.

Tutorial direction: much later `/tutorial` will show short text and send players to a library in SpawnWorld, where they can take feature-specific guidebooks. Current text is temporary; library coordinates and book content remain unimplemented.

2026-11-08 planning update: Clans accepted; faction-plugin-dependent work moved later. The next recommendation is one working E-11, using the existing visual asset. No gameplay code or runtime settings changed in this planning update.
