# Vehicle fuel and hyperspace

The 74-Z speeder holds 250 rhydonium. The X-wing, TIE fighter and U-wing each hold 1,000. Newly deployed vehicles and existing vehicles that predate fuel start full. Powered local movement consumes one unit per 40 blocks of actual travel, including vertical movement. Idle vehicles use zero. Empty speeders coast to a stop and empty aircraft descend. The tank and distance toward the next unit follow the vehicle's existing identity through packing, transfer, recall and restart.

Riders see red hull health, blue rhydonium and green blocks per second. Ammo warnings take priority for two seconds. During a blaster reload the ammo display stays visible through completion, then the stats return. The U-wing menu places the pilot and gunner above two banks of three numbered passenger seats. The tank and navigation controls occupy the row below. Pilots and gunners can fire the vehicle’s cannons. Riders must dismount to fire personal ranged weapons. Right-click the vehicle for its controls. The TIE fighter and 74-Z fly locally. X-wing and U-wing pilots can jump. Vehicle item lore lists hyperspace capability, max health, max fuel and max BPS. The U-wing cruises at 28.8 BPS and reaches 36 on boost. A seated pilot can also open the controls with `/vehicle menu`. Choose **Hyperspace**, then a destination showing the per-ship fare and projected balance. One successful jump costs 100 rhydonium regardless of crew size. Combat, another ship using the pad or an obstructed approach prevents departure. The 74-Z supports local movement only.

First joins start inside the Tatooine cantina at (0.5, 71, 11.5). Once the resource packs load, players can click the tutorial invitation or explore immediately. The temporary Tatooine landing zone is west of Mos Eisley at (−155.5, 71, 32.5), heading north. On Mandalore the ship approaches from the north and touches down at (73.5, 80, −173.5), east of the arrival camp. These coordinates, headings, capacities, local burn rate and per-model fares live in `vehicles/navigation.yml`. Ilum has no landing route. Naboo, Hoth and Batuu have retired from public travel.

The camera eases out of the cockpit as the ship lifts with its gear down and curves into forward flight. Blue-white stars stretch into a tunnel around the crew. The tunnel continues on the destination side while each client loads the landing scene. It fades to reveal the approach. The ship slows, settles on its gear and the camera glides back into the cockpit. Each rider returns to their own seat and game mode. Bystanders can see the ship take off and land. An interrupted jump returns the crew to the departure checkpoint with their fuel.

Clan members can inspect their home with `/c home`. The ship menu offers Clan Home when the pilot belongs to a clan with a home on an active planet. A leader standing on suitable ground within 64 blocks of the home, inside the clan claim, can use `/c setlanding` to mark an approach. Face the direction the ship should point on touchdown. Without a separate mark, the home itself must pass the clearance checks.

During this playtest an administrator or console can fuel an online owner's deployed vehicle:

- `/vehiclefuel <owner> fill` fills the tank.
- `/vehiclefuel <owner> add 100` adds up to 100 units.
- `/vehiclefuel <owner> set 0` empties the tank for testing.

The permission is `mandomc.admin.vehiclefuel` and defaults to operators. The physical supply station and coaxium are deferred.
