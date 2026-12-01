# Tactical Guide

Status — implemented on `bilal/tactical-guide`

## Player experience

`/tacticalguide` or `/tg` opens the guide. Browse by planet and group or select **All Mobs** to see every entry in one list. Entries stay in the same order as you discover them. Each section shows your progress.

An undiscovered slot shows a location hint, such as “Found on Tatooine in the Dune Sea and surrounding wilderness”. A discovered slot shows a scaled head portrait, the mob’s name, encounter tier, location and a short description.

## Rules

- Right-click a mob or its ModelEngine hitbox, deal damage to it or take damage from it to discover it. WeaponMechanics hits count.
- Discoveries belong to individual players and use Minecraft player data. A new entry announces once. Other players unlock it through their own encounters.
- Survival and Adventure encounters count. Menu cards and controls cannot be removed.

## Initial roster

The guide covers the 16 MythicMobs types in MandoMC's checked-in mob roster. Batuu starts with the salvage buyer at Black Spire Outpost. Tatooine covers wildlife, Jawa Traders, both Tusken variants and the guards and bosses at Jabba’s Palace. Mandalore covers Din Djarin and the two guards at the Beskar Breakout mine. For a quick check, right-click a salvage buyer or a roaming Jawa and reopen its entry.

## Ownership and configuration

`mobs/tactical-guide.yml` maps stable entry IDs to MythicMobs types and defines each planet, group, location hint and encounter tier. Tiers are editorial, based on the configured ways to encounter the mobs. Sorting runs Common, Uncommon, Rare and Boss, then alphabetically within each tier. Keep entry IDs stable when changing player-facing labels or moving spawn locations. Language is in `language/tactical-guide.yml`. Configuration changes apply on restart.

MandoMC owns the catalogue, menu and discovery state. MythicMobs owns mob identity and lifecycle. ModelEngine supplies interactions with the visible mob models. The resource pack uses the existing head geometry and textures, with centered inventory transforms sized independently from the world rigs.

## Verification

The Java reactor, resource-pack build and deployment manifest checks pass. The loopback Paper fixture passed 35 checks covering menu routes, transfer cancellation, player isolation, one-time discovery, a native hit, a ModelEngine click, a Jawa click and an E-11 hit. A second JVM passed six checks that reopen the guide from saved player data. The portraits still need an in-client visual check.
