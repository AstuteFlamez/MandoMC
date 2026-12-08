# Rhydonium fueling stations

In the Tatooine wilderness, mine neuranium with an Agrinium Pickaxe or better. Both stone and deepslate ore drop one neuranium scrap. Silk Touch keeps the ore. Smelt one scrap in a normal furnace for one ingot. Nine ingots make a refined storage block that can be unpacked into nine ingots. Place the block like other solid building blocks and recover it with an Agrinium Pickaxe or better.

## Building a station

| Part | Crafting grid, top row first | Output |
| --- | --- | --- |
| Barrel | Eight neuranium around a bucket | One empty 500-unit barrel |
| Drill | Three neuranium / neuranium, piston, neuranium / Agrinium Pickaxe in the center | One drill |
| Hose | Neuranium at top left / string, string, neuranium | One hose |
| Pipe | One neuranium ingot centered above three polished blackstone walls in a row | Six pipes |
| Pump | Glass in the center / pipe, hose, pipe / neuranium in the center | One pump |

Place the drill on original natural ground in your clan’s claim. Right-click to inspect its status and production rate. Run pipes from the drill and pump to the sides of the barrels’ bottom blocks. Fuel pipes use polished blackstone walls with a metal texture and low wall arms. The native wall post joins ends, elbows, T-junctions and vertical risers. Ordinary walls also wear the texture. Craft them with neuranium to conduct fuel. Branch barrels off a common trunk so each can be removed independently. A directly adjacent pump can draw from a barrel delivered to an outpost. The height of the bright red on the barrel shows its fill stage. The front port lights orange when full. Right-click either barrel block to read exact units above the hotbar. Hold attack on either half to recover the barrel with its fuel. A bare hand works. Recover a pipe with any pickaxe and a drill or pump with an Agrinium Pickaxe or better. The drill keeps its upgrades. Refined blocks and station parts drop at the broken block for normal pickup.

A base drill extracts 30 units per minute. Level 2 costs 2,500 credits and produces 60 units per minute. Level 3 costs another 5,000 credits and produces 90. The drill keeps its paid level when picked up or moved. A level-one drill takes 8 minutes 20 seconds to replace one 74-Z tank, or 16 minutes 40 seconds to fill a barrel. At 40 blocks per unit, a minute of base production supplies 1,200 blocks of ordinary travel. Extraction pauses when the drill or its route is unloaded, the claim or ground is lost, or every connected barrel is full.

Right-click the pump for a nozzle, then right-click your parked, unoccupied vehicle within six blocks of the pump. The hose swings from the pump’s top swivel to your hand. When it latches, the blue readout shows the vehicle tank and gas puffs mark each delivery. Sneak and right-click the connected vehicle to disconnect early, or return to the pump. The hose reels back when released or stretched past its reach. Fuel flows at 10 units per second. An empty 74-Z takes 25 seconds, and an empty ship takes 100 seconds from two barrels. A full tank, exhausted supply, broken route, departing vehicle or operator disconnect ends the transfer. Ships with hyperdrives use this same tank for their existing 100-unit jumps.

Each public spaceport has a pump four blocks east of its landing point. Keep a filled barrel as a single item in your inventory at a public pump. Tatooine uses your own supply. At Mandalore, sneak and use the pump to buy a 500-unit barrel for 250 credits. The sale uses the existing shop delivery and credit ledger.

## Administration

Use `/mmc give [player] rhydonium_barrel empty|quarter|half|three_quarters|full`. The states grant 0, 125, 250, 375 and 500 units. A number still means item quantity. Console uses the target-player form. Use `/vehiclefuel <owner> set <units>` on a deployed vehicle for testing. Tune production, pumping, reach, upgrades and the sale price in `vehicles/fueling.yml`, and crafting costs in `items/recipes.yml`.

## Persistence and ore distribution

The decoration journal owns placed equipment and exact barrel contents. It migrates already-placed neuranium storage blocks in place when their chunks load. The resource pack gives the reserved double petrified oak slab state the neuranium texture. A fuel debit records a delivery ID in the barrel until the vehicle journal has credited it. Replaying an interrupted delivery recognizes the same ID. The vehicle retains its partial distance toward the next unit burned. The hose and hand model are temporary.

Gold ore and deepslate gold ore carry neuranium. In the frozen Tatooine wilderness, one in four chunk coordinates is eligible to convert one existing connected iron vein of two to eight blocks between Y −48 and 48. The conversion checks the saved terrain, current block, claims and staff edits. A saved chunk marker prevents later visits from replenishing mined ore. New Tatooine chunks in the same distribution get one pocket attempt in natural stone or deepslate. Ordinary gold blocks and other metal families keep their uses.

