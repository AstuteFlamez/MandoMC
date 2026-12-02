# Tactical Guide

Status — implemented on `bilal/tactical-guide`

## Player experience

`/tacticalguide` or `/tg` opens the guide. Browse by planet and group, filter by biome, or select **All Mobs** to see every entry in one list. Entries stay in the same order as you discover them. Each section shows your progress.

An undiscovered slot shows a location hint, such as “Found on Tatooine in the Dune Sea and nearby badlands”. A discovered slot shows a scaled head portrait, the mob’s name, encounter tier, location and a short description. Mob and biome tooltips begin with their rarity and type badges. Discovered mobs also show the quantity range and chance of getting each drop. Adult and wilderness requirements appear on the applicable rows.

Click the Twi’lek Guard card at any time to track its Color Variants gallery. Each encounter reveals that color’s portrait. Collect Original Mint, Cerulean Blue, Lagoon Teal, Amber Orange, Gold and Rust, Lavender, and Warm Sand to unlock the main entry and its loot information. The old single guard discovery did not record a color, so individual encounters count from this update onward.

The first encounter with each color announces “Found [color] Twilek Guard” in that palette’s color. The seventh also announces that the main guard entry is discovered.

Boss-tier entries show a single Mob badge. The Mob and Biome badges reuse the Weapon frame and letter pixels from the legacy item labels.

## Rules

- Right-click a mob or its ModelEngine hitbox, deal damage to it or take damage from it to discover it. WeaponMechanics hits count.
- Discoveries belong to individual players and use Minecraft player data. A new entry announces once. Other players unlock it through their own encounters.
- Survival and Adventure encounters count. Menu cards and controls cannot be removed.

## Initial roster

The guide has 16 entries. Tatooine has Creatures, Tusken Raiders, Wanderers, Hutt Clan and Bounty Hunters. Rancor appears under Creatures. Boba Fett and Bossk appear under Bounty Hunters. Mandalore’s Mandalorians section covers Din Djarin and the two Beskar Breakout guards.

Roaming Gamorreans appear in groups of two to four in Jundland Canyons. Roaming Twi’leks appear in groups of two to three in Mesa Outliers. Roaming Quarren appear in groups of two to three in Red Sand Basin. The same three guard types still appear during Jabba’s Palace. Gamorreans are less frequent in the wilderness than Twi’leks and Quarren.

Each MythicMobs Twi’lek Guard independently rolls one of the seven palettes at equal odds. The guard saves its palette with its entity and reapplies it when ModelEngine restores the model. The decorative Tatooine Twi’lek and the Original Mint guards use the same original appearance.

Gray Jawa wanderers appear in groups of two to four in Mandalore Wastelands. They buy salvage and share the brown wanderer’s combat and loot rules. The guide counts only the wilderness gray variant. Beskar Caves covers the mine below the central Mandalore plateau.

## Ownership and configuration

`mobs/tactical-guide.yml` maps stable entry IDs to MythicMobs types and defines each planet, group, location hint and encounter tier. Tiers are editorial, based on the configured ways to encounter the mobs. Sorting runs Common, Uncommon, Rare and Boss, then alphabetically within each tier. Keep entry IDs stable when changing player-facing labels or moving spawn locations. Language is in `language/tactical-guide.yml`. Configuration changes apply on restart. The regional encounter cadence, odds and group sizes live in `mobs/biome-encounters.yml`. Mandalore’s datapack registers `mandalore:wastelands` and `mandalore:beskar_caves`. On load, eligible existing chunks adopt those biome keys in small batches. The Hyperdrive and warp menus show the same biome names as the guide.

MandoMC owns the catalogue, menu and discovery state. MythicMobs owns mob identity and lifecycle. ModelEngine supplies interactions with the visible mob models. The resource pack uses the existing head geometry and textures, with centered inventory transforms sized independently from the world rigs.

The guard palette changes the head, torso and arm item models on the existing `twilek_guard` rig. Original Mint reuses the original rig textures and head portrait. The six recolored portraits inherit the guide’s existing geometry and inventory transform. The recolor pixel ramps and canon references are recorded in `resource-pack/twilek-palettes.json`. Regenerate the recolored atlases and model aliases with `python scripts/build-twilek-palettes.py` using Pillow.

## Verification

The Java reactor, resource-pack build and deployment manifest checks pass. The loopback Paper fixture passed 35 checks covering menu routes, transfer cancellation, player isolation, one-time discovery, a native hit, a ModelEngine click, a Jawa click and an E-11 hit. A second JVM passed six checks that reopen the guide from saved player data. The portraits still need an in-client visual check.
