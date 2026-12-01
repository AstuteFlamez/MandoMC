# Beskar Breakout

## Player experience

Fly to Mandalore during Beskar Breakout and enter the central mine. Din Djarin guards the middle with an IB-94 pistol, an Amban phase-pulse rifle, a vibroblade, a grappling line and homing whistling birds. The Amban stays slung across his back as he walks. He plants his feet to attack and resumes pursuit when the pose finishes. Watch his gauntlet and break line of sight behind rock. The IB-94 is Epic and the Amban is Legendary. Din’s defeat guarantees at least one of his two firearms. He also has an independent 25% chance to drop an Epic Vibroblade. Mining stays open while he is alive.

Din draws his vibroblade when a miner is within three blocks, including after his grappling line reels them in. The slash lands about a second after he starts the swing. Step back or get behind rock before it connects.

You can also craft one Vibroblade at a crafting table. Place a Beskar ingot, a Circuit Board and a Bantha Hide down one column, in that order. The recipe is listed in `/databank vibroblade`.

Five Mandalorian Gunslingers and five Mandalorian Sentries defend the ten exposed seams. Gunslingers carry WESTAR-35 pistols and sentries carry GALAAR-15 carbines. Both guard weapons are Rare. They fire yellow bolts and can drop their gun. Din’s blasters and guard weapon drops use heat. Left-click fires, right-click aims and Q vents. The main-hand blaster takes priority.

Watch the gunslinger’s hands. He fires four alternating WESTAR shots, takes a single shot from a jetpack hop, and holsters both pistols to sweep his left wrist flamethrower at miners within nine blocks. Rock stops the flame. A hit from a miner can make him dodge sideways after his current move. Sentries alternate a braced three-shot burst with a quicker, one-handed burst. Both guards and Din keep facing their chosen miner through the pauses between attacks. Ducking behind rock breaks their firing line.

Each seam yields one Raw Beskar Scrap when mined with a diamond or netherite pickaxe. The event counter tracks the ten seams. Guards and ore reset when the event ends. Operators can start the encounter with `/event start beskar`.

At Tatooine spawn, Din Djarin, a Mandalorian Gunslinger and a Mandalorian Sentry greet travelers. Their spawn appearances are peaceful and stay in place.

## Event lifecycle

The shared scheduler registers this event as `beskar` with a rotation weight of 10 and a one-cycle cooldown. The mine stays open for up to 55 minutes. Use `/events` for its status and remaining ore count. Operators can queue the next run with `/event next beskar`.

Before opening, the server surveys the walkable paths and verifies that all ten seams are still reachable deepslate in the warzone. It records the original blocks before exposing the ore. Defenders spawn once per run. The boss starts on the surveyed floor at X 11, Y 0, Z 0, and each guard starts beside its assigned node. Defenders can pursue miners beyond their starting posts. Din can fire his particle cable from his left gauntlet at a visible miner up to 36 blocks away. On a hit, the cable reels the miner toward Din and releases them about 1.5 blocks from him. Rock blocks incoming hooks and birds, and can break an attached cable. Each three-bird volley spirals outward on separate paths and converges on one or more visible miners.

Mining uses the existing event-generation journal to prevent duplicate rewards and restore original blocks after a stop or restart. Event shutdown removes surviving defenders and cancels in-flight gauntlet attacks. Startup and chunk-load cleanup discard stale tagged defenders. Old 25-node journals remain recoverable.
