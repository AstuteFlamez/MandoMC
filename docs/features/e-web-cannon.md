# E-Web Heavy Repeating Blaster

## Playing

Craft one E-Web at a crafting table. The top row takes two Barrel Liners and a Fusion Coil Stabilizer. The middle row takes a Circuit Board, a Plasma Capacitor Array and another Circuit Board. Put one Durasteel in each bottom corner. The Weapons section in the item wiki shows the recipe.

The inventory slot shows the complete 3D cannon, including its tripod and generator. Hold it and aim at a flat **2×2** foundation with two blocks of headroom. The tripod's hinge sits at the junction of the four tiles. The hologram follows the targeted tile and faces the direction you are looking. The four supports and both blocks above each must be in buildable Wilderness or your own clan’s territory. If even one corner crosses into another clan’s land, a Safezone, or a Warzone, the hologram turns red and you keep the item. Blue means the whole pad is available. Use confirms the position.

With both hands empty, use the placed cannon to take the controls. Look and press Attack to fire. The tripod, cable and generator stay planted while the head turns a full circle and pitches from 35° up to 25° down. The barrel converges on targets under the crosshair within its elevation limits. Stay within 3.5 blocks of the hinge. Sneak, equip an item, teleport or leave to release the cannon for another player.

When the gunner has released control, hold Attack on the base with an empty hand to pack the cannon. The packed cannon drops at the broken block and carries its remaining hull health when you place it again. If the installation loses its footing, the placement journal recovers the packed item for the placer.

## Firing

The generator recharges between shots. Attack fires a visible red E-11 bolt from the barrel at 4.5 blocks per tick. It travels up to 80 blocks and bursts on the first eligible target or solid surface. You can hit hostile mobs and ordinary wildlife, including idle animals. Lead moving targets at longer ranges. A direct hit deals 18 HP before mitigation. Exposed targets within five blocks take splash damage that falls from 18 HP at the center to 6 HP at the edge. A directly hit target is damaged once. Terrain, the operator, clanmates and allies are protected. Safe zones stop the bolt and its splash. The recharge is one second and stays with the emplacement when gunners change.

Sustained fire fills the mounted gun’s heat gauge. After eight consecutive shots, the E-Web stops firing and cools automatically for two seconds. Changing gunners leaves the gun’s heat in place. The mounted E-Web in Battlefront II shows this automatic lockout as the reticle turns red and drains. [Mounted E-Web gameplay](https://www.youtube.com/watch?v=K9Hmh500zpE&t=3s)

## Hull damage and destruction

A fresh cannon has 100 hull HP. Use the health bar on the emplacement to judge its condition. A damaged generator starts smoking and produces heavier smoke as its health falls. Incoming blaster bolts and weapon strikes against the base can damage it. Existing claim protection also covers the installed cannon.

At zero HP the generator explodes once, damaging exposed targets within six blocks. The blast deals up to 24 HP before mitigation. The gun, its head and its reserved pad are lost. Eligible terrain in unclaimed Wilderness grows back after 60 seconds through the normal explosion restoration system. [Blast and restoration rules](bossk.md#aiming-and-throwing-player-grenades)

## Ownership and verification

The native placement journal owns the packed item, reserved volume, and recovery. Two item displays render the fixed base and the rotating head. Operator sessions are temporary. The combat service attributes damage to the gunner. Restart-loaded tuning lives in `combat/e-web.yml`.

The Paper rehearsal covers crafting, a private preview shared with no other player, blocked placement, display repair, aiming, operator handoff, firing, cover, PvP and recovery. The resource-pack tests check all 43 original cubes, the position of the muzzle and the rotating head's clearance. A client playtest can check the feel of the pitch stops and the sightline from either side of the pad.
