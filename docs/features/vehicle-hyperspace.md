# Vehicle fuel and hyperdrives

The 74-Z speeder holds 250 rhydonium. The X-wing, TIE fighter and U-wing each hold 1,000. Newly deployed vehicles and existing vehicles that predate fuel start full. Powered local movement consumes one unit per 40 blocks of actual travel, including vertical movement. Idle vehicles use zero. Empty speeders coast to a stop and empty aircraft descend. The tank and distance toward the next unit follow the vehicle's existing identity through packing, transfer, recall and restart.

Riders see red hull health, blue rhydonium and green blocks per second. Ammo warnings take priority for two seconds. During a blaster reload the ammo display stays visible through completion, then the stats return. The U-wing menu places the pilot and gunner above two banks of three numbered passenger seats. The bottom-right vehicle preview shows the hull, fuel, flight stats and current paint. The bottom-left compass opens Hyperdrive, where the chart displays its own rhydonium readout. Pilots and gunners can fire the vehicle’s cannons. Riders must dismount to fire personal ranged weapons. Right-click the vehicle for its controls. The TIE fighter and 74-Z fly locally. X-wing and U-wing pilots can jump. Vehicle item lore lists hyperdrive capability, max health, max fuel and max BPS. The U-wing cruises at 28.8 BPS and reaches 36 on boost. A seated pilot can also open the controls with `/vehicle menu`. Choose **Hyperdrive**, then a destination showing the per-ship fare and projected balance. One successful jump costs 100 rhydonium regardless of crew size. Combat, another ship using the pad or an obstructed approach prevents departure. The 74-Z supports local movement only.

First joins start inside the Tatooine cantina at (0.5, 71, 11.5). Once the resource packs load, players can click the tutorial invitation or explore immediately. The temporary Tatooine landing zone is west of Mos Eisley at (−155.5, 71, 32.5), heading north. On Mandalore the ship approaches from the north and touches down at (73.5, 80, −173.5), east of the arrival camp. These coordinates, headings, capacities, local burn rate and per-model fares live in `vehicles/navigation.yml`. Ilum has no landing route. Naboo, Hoth and Batuu have retired from public travel.

The ship lifts on its landing gear, then curves into forward flight. Each rider’s camera glides back to their own seat as stars surround the cockpit. The stars start stretching as the camera settles into the cockpit. The game’s terrain-loading screen uses the same starfield while the destination world loads. Once the whole crew is ready, the destination cuboid grows across the exterior view as the streaks recede. The faces use hand-drawn 32×32 textures with ochre dunes on Tatooine and teal fractures through slate on Mandalore. As the ship passes the planet, a straight black edge sweeps steadily from left to right. The scene switches at full black, and the same moving edge reveals the destination terrain beneath the ship. The view pulls outside the ship for the approach, follows it to the ground and settles back into the assigned seat. The U-wing’s eight seat armor stands disappear during the cinematic and return when the crew can board again. Riders stay locked to the sequence through touchdown. Bystanders see the ship take off and land. An interrupted jump returns the ship and crew to their departure checkpoint with their fuel. A disconnected rider regains their seat on rejoining if the vehicle is available.

Clan members can inspect their home with `/c home`. The ship menu offers Clan Home when the pilot belongs to a clan with a home on an active planet. A leader standing on suitable ground within 64 blocks of the home, inside the clan claim, can use `/c setlanding` to mark an approach. Face the direction the ship should point on touchdown. Without a separate mark, the home itself must pass the clearance checks.

During this playtest an administrator or console can fuel an online owner's deployed vehicle:

- `/vehiclefuel <owner> fill` fills the tank.
- `/vehiclefuel <owner> add 100` adds up to 100 units.
- `/vehiclefuel <owner> set 0` empties the tank for testing.

The permission is `mandomc.admin.vehiclefuel` and defaults to operators. The physical supply station and coaxium are deferred.

### Flight artwork

Edit the face artwork in `scripts/paint-flight-planets.py` and run it with Pillow to redraw the six texture files. `scripts/build-flight-art.py` builds the flight font and starfield. The six faces grow together and stay opaque until the wipe covers the view. The terrain and its lighting come in under the fully closed wipe.

### Measuring earlier disc recordings

Run `python scripts/diagnose-planet-growth.py flight.mp4 tatooine --start 10 --end 12 --csv widths.csv` with OpenCV and NumPy installed. Use the destination planet and the exterior approach times from a recording of the original disc. The diagnostic matches landmarks on that artwork, including when the ship covers the center or the rim leaves the screen. It measures the projected width and reports changes between consecutive frames with shared landmarks, normalized to 60 fps. The CSV includes match counts so gaps in coverage are visible.
