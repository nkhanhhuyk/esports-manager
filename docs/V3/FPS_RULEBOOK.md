# Breachwire · Switchpoint Masters

One crew attacks a communications exchange. The other isolates it. Install a relay at one of two sites and finish the upload, or eliminate the defenders. Defenders win by eliminating attackers before installation or cutting the link afterwards.

## Implemented in match-v1

Entry Fragger takes first contact, Secondary Fragger trades, Sniper covers long angles, Lurker looks for isolated defenders, Utility Support prepares access and Anchor contests the opening. Any player can eventually specialise in shotcalling. The current resolver favours Entry and Anchor for first contact. Later duels draw from survivors. Precision, macro, teamwork, equipment, numbers and tactics affect the result. Pressure favours opening duels and Control saves for equipment and retakes.

Switch sides and reset credits after twelve rounds. Start with 800, earn 3,200 for a win and 2,150 for a loss, cap 8,500. A full purchase costs 3,600. A light buy costs 1,700. Installation can start from duel four. Upload can complete after nine duels. Elimination after installation gives surviving defenders a cut. First to thirteen with a two-round lead wins. Overtime alternates sides and resets funds to 4,100. Round 35 breaks a tie.

## Direction for the spatial engine

The first map, **Gridlock Quay**, links a freight pier to a switching hall with a raised maintenance walk. Attackers carry one transferable relay. Plan 95 seconds to install, four seconds stationary to connect, 35 to transmit and seven uninterrupted to cut. Split a defence with a decoy while retaining a route to recover the relay. A timed-out attack loses before installation. After installation the upload clock alone decides the deadline.

Use distinct operators with one reusable gadget, two purchased tools and one team charge earned through objective play. The operator **Splice** can mark a circuit, interrupt a camera, lay a warning line and temporarily share a drone feed. Destroying the circuit ends visibility. No ability should replace aiming. Build cover, recoil, armour, sound, line of sight, sight denial and reload windows into movement and weapon events. A compact **Flick** pistol, **Gale** SMG, **Trestle** rifle, **Knell** shotgun and **Survey** precision rifle are starting design concepts. These detailed tools, timers and map geometry are future work.
