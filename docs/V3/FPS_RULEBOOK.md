# Breachwire · Switchpoint Masters

One crew attacks a communications exchange. The other isolates it. Install a relay at one of two sites and finish the upload, or eliminate the defenders. Defenders win by eliminating attackers before installation or cutting the link afterwards.

## Implemented in match-v1

Entry Fragger takes first contact, Secondary Fragger trades, Sniper covers long angles, Lurker looks for isolated defenders, Utility Support prepares access and Anchor contests the opening. Any player can eventually specialise in shotcalling. The current resolver favours Entry and Anchor for first contact. Later duels draw from survivors. Precision, macro, teamwork, equipment, numbers and tactics affect the result. Pressure favours opening duels and Control saves for equipment and retakes.

Switch sides and reset credits after twelve rounds. Start with 800, earn 3,200 for a win and 2,150 for a loss, cap 8,500. A full purchase costs 3,600. A light buy costs 1,700. Installation can start from duel four. Upload can complete after nine duels. Elimination after installation gives surviving defenders a cut. First to thirteen with a two-round lead wins. Overtime alternates sides and resets funds to 4,100. Round 35 breaks a tie.

## Direction for the spatial engine

The first map, **Gridlock Quay**, links a freight pier to a switching hall with a raised maintenance walk. Attackers carry one transferable relay. Plan 95 seconds to install, four seconds stationary to connect, 35 to transmit and seven uninterrupted to cut. Split a defence with a decoy while retaining a route to recover the relay. A timed-out attack loses before installation. After installation the upload clock alone decides the deadline.

Use distinct operators with one reusable gadget, two purchased tools and one team charge earned through objective play. The operator **Splice** can mark a circuit, interrupt a camera, lay a warning line and temporarily share a drone feed. Destroying the circuit ends visibility. No ability should replace aiming. Build cover, recoil, armour, sound, line of sight, sight denial and reload windows into movement and weapon events. A compact **Flick** pistol, **Gale** SMG, **Trestle** rifle, **Knell** shotgun and **Survey** precision rifle are starting design concepts. These detailed tools, timers and map geometry are future work.

## Combat revisions 2 and 3

Twelve named operators have a role loadout and a single active gadget each. Opening buys use the Flick. With enough credits, Entry favours the Gale, Sniper the Survey, Anchor the Knell and other positions the Trestle. Light buys depend on the team plan. Leftover funds can buy armour. Prices, damage, burst count, range, magazine size, reload and cadence are defined in Arsenal.kt.

* Flick fires one shot at a time. Gale uses two-shot bursts, Trestle three. Survey hits hard with a long firing interval. Knell fires seven pellets from one shell, at a shorter effective range. Shot odds depend on precision, teamwork, macro, recoil within a burst, distance, cover, smoke and scan. These are fictional balance values.
* Drones scan for teammates, smoke reduces accuracy, flash interrupts actions, shields absorb incoming damage and frag blasts hit nearby targets. One thrown grenade can damage several players.
* Each time step lasts 250 ms. Attackers attempt to plant from step 13 while alive and able to act. A 24-step fuse can outlive its planter. If attackers are eliminated after planting, defenders need six steps to cut the relay before detonation. Clearing defenders wins immediately. Side changes, overtime and score limits follow the original format.
* Site positions and cover are modelled as zones. Full line-of-sight geometry, arbitrary pathfinding, tactical map selection, a utility shop and player-directed breaching remain future work.

## Full map · revisions 4–5

Gridlock Quay is one top-down map. The amber A and violet B pads are permanent. Connectors, mid, the outside alleys, shipment crates and back corridors are part of the routing grid. A gun needs a visible target inside its own range. Solid tiles block the ray even on a diagonal corner. A smoke cloud blocks **both sides** for ten ticks. Scanning improves aim on exposed targets. It cannot reveal someone behind cover.

* Balanced splits through mid, sends a flanker and sometimes feints. Pressure sends the entries down the same alley and pushes the outside angles on defence. Control sends a decoy group before switching the objective. Defenders spread out, rotate on recent observed contacts and converge after a plant. The defence does not receive the attackers' chosen site.
* Before a plant, a dead carrier drops the relay. A surviving attacker has to get next to the drop to pick it up. Once the carrier reaches the pad, they need four ticks to install. Attackers have 80 ticks for the approach and plant. After installation the timer is 25 ticks (20 for revision 4). Cutting takes six consecutive ticks on the pad by one defender. A new cutter must start over. A wipe of all attackers after the plant still requires the cut. The relay can detonate after its carrier dies.
* Revision 5 gives Bulwark a group defence against Gate’s grenade. Riot plate grants 20 extra shield to allies within 105 units with clear sight of Bulwark, including Bulwark. Earlier replays keep the single shield.
* This version uses compressed spectator timing at four ticks a second. The longer proposed clocks and extra tools above are design goals. There are five distinct guns, limited magazines, one tool per operator each round, side changes after twelve rounds and overtime as in revision 3.
