# Mob faction combat

Hostile Tuskens and massiffs, Hutt guards and the Rancor, bounty hunters, and the Mandalorian defenders of Beskar Breakout fight nearby rivals when they can see them. Boba Fett and Bossk fight on the Hutts' side. Jawa traders, banthas and dewbacks stay neutral.

Hostile mobs can still attack players. Safezones still protect both sides of a fight. Same-side mobs ignore one another and take no damage from friendly melee, scripted attacks or blaster fire.

MythicMobs owns faction membership and target selection for Tuskens, Hutts and bounty hunters. The Beskar Breakout combat controller also looks for rival mobs when it has no visible player to engage. Jabba's guards and the Rancor can hit rivals with their area attacks.

The mob definitions under `server/config/common/mythicmobs` assign factions and select rivals within each mob's follow range. Changes take effect when Paper starts. The Paper integration probe checks unprompted damage against rivals and verifies that Boba Fett, Bossk and a Hutt guard can share an area with a Jawa trader and a bantha.
