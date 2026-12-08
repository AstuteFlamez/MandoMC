# Camtono and Imperial crate models

Status is a playable implementation on `bilal/crate-models`.

## Player experience

The Camtono is the crate associated with voting. Its square ivory shell has a shallow lid with a narrow lip, a bridge handle, and three doors that swing down around the cargo tray. The Imperial crate is the crate associated with KOTH. Its low orange shell has straight stacking rails, dark cargo grilles, a striped front panel, and a recessed cargo bed. Each model uses ten axis-aligned cuboids.

The hand-painted 256×128 atlases use 32× density, with two texels per model unit. The Camtono uses matte ivory with an ivory grip, a black three-switch recess, and graphite door markings. The Imperial crate uses orange latches and end braces, recessed charcoal grilles, diagonal warning stripes, and a small cargo stencil. Both interiors use restrained shading on steel and trim. Visual references include [the Camtono in the Star Wars Databank](https://www.starwars.com/databank/camtono-case), [the licensed Imperial cargo crate replica](https://marco-tedeschi.com/en/death-star-ultimate-collector-set/black-titanium-central-tourbillon), and the [Blockbench Minecraft Style Guide](https://blockbench.net/wiki/guides/minecraft-style-guide/).

## Preview

The closed Camtono measures 15×15×15 model units. The closed Imperial crate measures 32×15×15 model units, exactly two blocks wide. Both are centered on X=8, sit at Y=0, and face north. The Imperial geometry spans X=-8 to X=24, with its root at the midpoint for rotation and placement. To inspect them in a Minecraft 26.3 client, enable the built `MandoMC.zip` and use these operator commands.

```mcfunction
/minecraft:give @s minecraft:paper[minecraft:item_model="mandomc:crates/camtono_crate"]
/minecraft:give @s minecraft:paper[minecraft:item_model="mandomc:crates/imperial_crate"]
```

## Animation source

The editable Blockbench projects embed their hand-drawn PNG atlases. The loose PNG copies are under `resource-pack/src/assets/mandomc/textures/item/crates/`. Each interior has its own floor and inward-facing wall and lid UVs. The root pivot is at the bottom center in both projects.

- [Camtono](../../resource-pack/artwork/crates/camtono_crate.bbmodel) has independent `front_flap`, `left_flap`, `right_flap`, and `cap` groups. The front flap rotates around X and the two side flaps rotate around Z in opposite directions. The cap can stay on the cage during the standard open pose and has a separate rear pivot.
- [Imperial](../../resource-pack/artwork/crates/imperial_crate.bbmodel) has a rear-hinged `lid` and independent `left_latch` and `right_latch` groups.

## Verification

The paint review covered prop markings, material shading and wear, and pixel cleanup. The diagonal touch-up refined the two Camtono door stencils and the Imperial end braces and hazard panel. The Imperial stripes and orange panel now share directional shading. The lid has one offset service cover and subtle wear near its rails. Minecraft 26.3 baked all 120 faces from the built pack. Both closed models were inspected at the same scale, and the edited texture areas were compared at pixel scale. The interiors were checked in open poses. The geometry pass previously passed 471 Maven tests. The sections below describe the placement and animation built on these models.

## Placement and opening

Administrators use `/setcrate camtono` or `/setcrate imperial`. Use staff mode when placing in protected terrain. Aim at the top of a block and turn to orient the private hologram. Blue indicates a supported, editable footprint. Red indicates an obstruction or missing support. Right-click to place, or left-click to exit. The Camtono needs one block of floor space and the Imperial crate needs two adjacent blocks.

A placed crate shows its required key, with left-click to preview and right-click to open. The crate shakes while five spaced reward icons scroll under a fixed arrow. The row faces the opener as they move around the crate. The roll slows to the saved winner, the flaps or lid open, and a visual copy of the reward arcs toward the opener. The opener receives the real item and the crate closes.

Voting grants a physical Camtono Crate Key, and King of the Hill grants a physical Imperial Crate Key. Opening either crate consumes one matching item from your inventory. Older virtual balances convert to physical keys on join or with /crates claim as inventory space allows. The commands also accept the older `vote` and `koth` arguments. Each placed crate handles one opening at a time. The crate can deliver a pending reward through `/crates claim` after a disconnect or if inventory space disappears.

## Ownership

The first modeled location for a crate type replaces its old container bindings and leaves those containers and their contents in the world. Further modeled placements add locations. Location and facing save in the server-owned binding file. Camtono and Imperial reuse the standard blue and red placement previews. The existing crate service owns the saved key and prize, while display entities carry the opening visuals.

The roll runs for 76 ticks, the reveal for 15, the prize flight for 18, and the close for 11 at the server tick rate. `scripts/build-crate-model-assets.py` exports hinge-centered models from the editable rigs. The existing placement-preview script generates the two colored variants.

The Paper 26.3 probe passed 55 play assertions and eight restart assertions. The roulette checks cover spacing from the front and side and the final winner position. It exercised staff placement, cancellation, the two-block footprint, the preview and roulette, exact reward delivery, and disconnect recovery. The resource pack passed the two crate asset tests and baked all 240 closed and articulated faces with the Minecraft client.
