# Feature: Tutorial handbook
Status: ten-page handbook
Branch: bilal/tutorial-handbook

## Historical November 11 revision
User removed Armor & Repairs, moved the unchanged Jawa body to page three as Jawa Shops, and combined KOTH/Jabba into one concise Events page in the former KOTH slot. The result is eleven pages, with all other content and relative order unchanged. Native font bounds pass. 199 Java tests and 340 isolated native assertions pass, including refreshing a marked existing thirteen-page book via the actual command into eleven pages with Jawa Shops third. This revision changes only configuration; the current constructor loads it at startup. Coordinator owns the next restart and config application, preserving every live JAR change.

## Player experience
New players receive a signed MandoMC Handbook in their starter kit. Each topic occupies one page, in this order: Travel, Combat & Weapons, Jawa Shops, Mining & Materials, Crafting, Credits & Auctions, Clans & Claims, Events, Vehicles, and Ilum & Crates. Open the book to read it. Use `/tutorial` to choose a practical lesson.

The handbook delivery helper reuses an existing handbook, including one in the offhand or a stack of matching books; book counts are preserved. With full storage, it opens a preview without adding/dropping/replacing items and tells the player to free a slot for a physical copy. A held cursor item or crafting ingredients defer the request without closing that inventory, because vanilla closure could drop those items. Ordinary owned items, armor and offhand gear remain untouched. Console receives a players-only response. Books are normal droppable inventory items and can be requested again for free.

## Rules and scope
First-join pack-success messaging, the original tutorial-seen PDC flag, spawn locations, beds and respawn behavior are unchanged. When interactive tutorials are enabled, the tutorial command lists lessons. The later [starter-kit handbook](starter-handbook.md) change also includes the same book in the existing once-only first-join kit; pack-success callbacks still do not deliver one.

Book pages contain plain text and verified controls/commands, not arbitrary MiniMessage actions. Action names such as Use/Drop are used rather than assuming a player's custom keybindings. No resource pack or new assets are needed. The default 26.1.2 ASCII font advances are derived from the locally installed client bitmap; artwork is not included in source. Wrapping respects 114 pixels and fourteen text lines, including a title and blank separator. Oversized pages/words and invalid schema/topic counts fail validation instead of silently truncating. Custom client fonts are outside this layout check.

The Events page points players to the palace on Tatooine and Beskar Breakout on Mandalore.

## Ownership
ArrivalListener retains arrival and first-join state. Its explicit tutorial method delegates to TutorialHandbook, which owns only the written-book template and safe delivery. HandbookDefinition and BookPageLayout validate immutable content/layout. `language/handbook.yml` schema 1 stores the title, author, messages, page count and ordered feature texts; sanitized defaults are also in server/config/common/mandomc/language. After updating the configuration and restarting, existing marked handbooks receive the current pages when the player joins, opens their inventory container or picks up a dropped copy. The marker is mandomc:tutorial_handbook and does not claim an item-catalog identity.

The scoped overlay replaces only ArrivalListener, new gameplay/tutorial classes and handbook language resource. It preserves the live bootstrap, /spawn handler, WarpService, CrateService, ParkourService, recipes and every unrelated byte. No installed language/messages.yml tutorial text is changed. Rebase from the exact current live JAR before deployment.

## Verification
199 Java tests pass, including confirmed topic order, the combined combat subjects, every page's font/line bounds, word-preserving command wrapping and invalid/oversized configurations. The final full disposable Paper run passes 361 assertions: native written-book metadata/pages; actual /tutorial dispatch; repeated requests; existing/offhand stacks; exact forty-one-slot preservation on full-inventory preview; cursor/crafting safety; and unchanged first-join welcome marker/book delivery behavior.

The native probe's full suite is restricted to a disposable localhost:25590 runtime; production mode only inspects metadata and binding. No fixture actors are created on the shared server. Client rendering still needs ordinary in-game feedback; font widths/serialized pages are checked natively.

## Deployment
The scoped release preserves every unrelated entry of the latest recipe/Ilum baseline (c464b5d2ec1dea987810944a2c4d46e8f545ae4353aeba9f4d5c7159ddbb1278). Deployed handbook JAR: c6dc725a9524d851955697a804ef1e06d1c3169fbdb33919704184a54d9819de. Live read-only verification passes 203 metadata, layout and command-binding assertions; inventory/first-join behavior was exercised only in the isolated 361-assertion suite. Full stopped backup and rollout receipt are private. The temporary checker is removed, normal startup completed, and the previously active Jabba event is restored. Other plugin JARs, server settings and first-join language are preserved.

## Next action
Read a previously issued handbook in game and check that Events follows Clans & Claims.
