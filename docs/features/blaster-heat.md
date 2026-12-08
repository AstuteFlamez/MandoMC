# Blaster heat and active cooling

Left-click to fire and right-click to aim. The action bar shows a 32×32 heat gauge when you fire. The percentage rises with each shot, and the label turns amber at 80% heat. Releasing the trigger for 1.8 seconds starts passive cooling. Press the drop key (Q by default) before overheating to vent early. The blaster or cannon displays `Venting · 2.0s` and counts down to `Ready` in tenths of a second, even after a single shot.

At full heat the cannon or blaster locks for three seconds. A marker sweeps across the action bar. Press Q once as it crosses blue to cool instantly. Let blue pass and hit the narrower gold window to cool instantly and fire heat-free for three seconds. The gauge highlights and underlines the available reward as the marker crosses its window. Missing with Q refills the red gauge and starts a fresh three-second lockout. The action bar counts down the lockout or heat-free bonus and shows Ready when it ends. Holstered blasters keep cooling. The two timing rewards follow [EA’s Battlefront II manual, page 9](https://eaassets-a.akamaihd.net/eahelp/manuals/swbfii-manuals_ps4_EN.pdf#page=9).

Hover over a blaster in any inventory to see its base damage in HP per bolt, maximum firing cadence, accuracy as base spread, and shots to overheat from cold. Smaller spread means a tighter grouping. A280 and EE-3 tooltips include burst length, bolt spacing and trigger delay. Armor, distance modifiers, movement and aiming can affect results.

The 74-Z takes 12 twin-cannon volleys to overheat. The U-wing takes 18, with one heat gauge shared by its pilot and gunner. The TIE fighter fires twin green bolts and overheats after 18 consecutive volleys. The X-wing fires four proton torpedoes per volley, with a two-second interval and an overheat after two successive volleys. Both starfighters fire without inventory ammo and have a 10-second manual vent. An unattended overheat or missed timing press takes 15 seconds to recover. The blue and gold timing windows follow the slower sweep, and the gold bonus lasts three seconds. Players keep their existing Standard Plasma Cells, Ionized Energy Cells and Precision Power Cells. These three cell types have retired from crafting and gameplay rewards.

The Cycler, A280, Jawa ionization blaster, EE-3, Relby V-10, Amban and GALAAR-15 show a support hand during sprint when your offhand slot is empty. This works with either main-hand setting.

## Player blasters on 26.3

In first person the blaster reaches its sights in six server ticks and lowers to its running carry in eight. Reversing aim or sprint moves back through the pose currently on screen. WeaponMechanics still selects the destination skin and controls zoom, recoil, equip time and when the trigger can fire. The vanilla client interpolates each gun and gauntlet’s authored left- and right-hand transforms on every rendered frame. Each accepted bolt lifts the muzzle and moves the gun and gauntlet backward together, then settles over several ticks. Bursts build on the current kick. Bracing through the sights reduces travel. The owning player receives the animation timing. Inventory icons, world models and other players use the authored skins. [WeaponMechanics skin selection](https://cjcrafter.gitbook.io/weaponmechanics/weapon-modules/skin) and [scope timing](https://cjcrafter.gitbook.io/weaponmechanics/weapon-modules/scope).

The table uses the rarity badge on the issued item. Rate is the configured maximum for single shots. On burst rows, the two times are spacing between bolts and trigger delay after the last bolt, in seconds. Capacity counts individual bolts fired from cold.

| Blaster | Rarity | HP per bolt | Shots/s or burst timing | Base spread | Capacity | Role |
| --- | --- | ---: | --- | ---: | ---: | --- |
| E-11 | Common | 2 | 6.67 | 3.8 | 24 | Starter rifle with a long firing string |
| Jawa Ionization | Common | 1.75 | 6.67 | 6 | 18 | Close-range ion disruption |
| SE-14C | Uncommon | 3.25 | 5 | 4.2 | 16 | Fast sidearm with distance falloff |
| Cycler | Uncommon | 9 | 1.11 | 1.2 | 6 | Accessible long-range rifle |
| A280 | Rare | 3.5 | 3 × 0.10 / 0.45 | 2.3 | 24 | Eight three-bolt bursts from cold |
| WESTAR-35 | Rare | 4.5 | 4 | 2.8 | 15 | Fast close-range follow-up |
| GALAAR-15 | Rare | 5 | 3.33 | 1.7 | 24 | Accurate sustained carbine fire |
| EE-3 | Epic | 6.5 | 3 × 0.10 / 0.60 | 1.7 | 18 | Heavy opening burst with range falloff |
| IB-94 | Epic | 7 | 2.86 | 2.2 | 12 | Three center hits can down an unarmored player |
| Relby V-10 | Epic | 8.5 | 1.33 | 3.4 | 9 | First impact splashes exposed enemies within 3 blocks for up to 5 HP, falling to zero at the edge. The direct target takes only the bolt. |
| Amban | Legendary | 16 | 0.95 | 0.55 | 6 | Highest single-bolt damage and tightest grouping |

A close A280 burst carries 10.5 base HP and an EE-3 burst carries 19.5. The WESTAR can deliver 18 base HP/s before heat, ahead of the GALAAR’s 16.7. Over repeated cold-to-overheat cycles the GALAAR averages about 12.1 base HP/s against the WESTAR’s 10.4. These estimates assume every bolt lands at base damage, maximum cadence, and a full three-second automatic cooldown.

Six held weapons override their NPC profile’s base damage in `combat/player-blasters.yml`. NPC scripts supply their own direction and cadence. Reflected NPC bolts retain their NPC damage basis. The Quarren SE-14C and Twi’lek A280 use separate WeaponMechanics definitions. The 74-Z and U-wing continue to use their vehicle cannon settings.
