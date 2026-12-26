# Sundertide · The Coral Crown

Two crews fight over a tidal channel. A broken Heart ends the match even if the winner trails in kills. Top holds a long solo lane, Jungle controls neutral camps, Mid rotates between banks, Bot converts farm into siege, Support protects Bot and the convoy, and Roamer contests crossings and sets up ambushes. Bot may play any class.

## Implemented in match-v1

A wave contest takes 26–47 seconds. Lane leads combine precision and macro with their flanker and Support's teamwork. Every fifth contest pits Jungle and Roamer at the river. A swell empowers the next three successful lane pushes. Wins yield 155 shared gold and eliminations add 230. The gold edge adds at most nine points of strength. Each lane loses towers at five and ten pressure and the Heart at fourteen. Exposure after wave forty prevents stalemates. Pressure accelerates the opening twelve waves. Control favours the river. These are aggregate encounters, with one assist per kill.

## Direction for the spatial engine

- Three lanes wrap around two mirrored coves. Gates open at rising tide between river contests. A Roamer can place a beacon at a crossing to show an approaching wave. Support earns a shared stipend for nearby lane income. Only Jungle can distil camps into temporary river vision. Avoid six independent farm races.
- Spend earned shells at harbour on boots and five branching items. Returning there costs tempo. Death disables actions for 8 seconds plus two per level. A respawn never restores a destroyed defence. A shipwreck near each mouth grants a choice of deep vision or a reinforced wave. Winning the central surge lets a team pick the next convoy lane.
- Draft two alternating bans per team then snake picks 1–2–2–2–2–2–1, with no duplicates. Tank, Bruiser, Fighter, Mage, Assassin, Marksman and **Warden** (protection and utility) can overlap. Each hero has up to three specialities. No cap on a human player's acquired specialities.
- Implement Passive, Skill 1/2/3 and Ultimate as ordered effects with resource, cast, range, target, collision, status, cooldown and scaling rules. Example Warden **Mirel** stores a shield on intercept, throws a slowing anchor, ferries an ally, screens a lane and raises a temporary causeway. Displacement interrupts the ferry. An enemy can wait out the screen. This kit and the spatial rules remain design targets.

## Combat revisions 2 and 3

Each side fields a different group of six role-bound heroes. Arsenal.kt defines twelve kits. Each has a passive, three skills and an ultimate. The six paired passives cover vitality, movement, mana, basic attack damage, healing and an opening guard. A hero spends 20 mana per skill and 40 per ultimate. The current AI follows a fixed sequence separated by cooldowns, then uses basic attacks. Shields absorb damage first. Healing is capped at maximum health. Roots and ice interrupt turns. Hooks pull the target and dashes move the caster. Storm, nova, flame and arc can hit nearby opponents.

A lane clash includes its lead, a supporting player and Roamer. Every fourth encounter brings all twelve into the river. Combat lasts up to 33 quarter-second steps. Surviving health, shields and macro determine control. Winning the river boosts the next three successful pushes. Winning a lane adds two pressure, plus swell and early Pressure bonuses. After encounter 24, pushes contribute six base pressure. Tower thresholds remain five and ten. Fourteen wins by destroying the Heart. Eliminations award 160 shared gold, controlling the encounter gives 155 and levels increase with time and income. Players recover between encounters. Vision, farming by individual creeps, item inventories, free drafting and a continuous respawn clock remain later work.
