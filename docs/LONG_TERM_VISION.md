# Fictional 6v6 esports and live matches

**29 Dec 2026**: Codex builds this as version 3 (`codex/v3-foundation`, folder `v3/`); Claude Code cross-checks it when the owner brings it over (`DECISIONS.md`).

**Direction for Claude Code and future collaborators · 22 Dec 2026**
The owner is considering **the same management game in a separately installed Android app** for two fictional esports. The reason is to keep new data, rules and career histories from conflicting with the existing game. Original and Arena are two interfaces for the current seven-title game. Neither is earmarked for conversion. The app decision is still open. This document records design intent only.

## Owner decisions to carry forward

- Build towards a fully fictional world of players, coaches, teams, competitions, game content and history. One six-a-side MOBA and one six-a-side tactical shooter with distinct characters, skills, specialities and patches. Both should support watchable, continuous live matches and inexpensive background simulation.
- **MOBA** — Top, Jungle, Mid, Roamer, Bot, Support. Bot is open to any class. Use seven broad classes and up to three character specialities drawn across classes. Name the skills Passive, Skill 1, Skill 2, Skill 3 and Ultimate.
- **Shooter** — the owner was happy with Entry Fragger, Secondary Fragger, Sniper, Lurker, Utility Support and Anchor, with different operator kits. Keep IGL separate from position.
- **Players** — primary and secondary roles, actual proficiency in every position and class, individual character mastery, unlimited cross-position specialities including shotcalling. Use 0–100 ratings including CA and PA. Reserve 90+ for generational ability. Keep 80+ rare. Team composition, relevant skills and how the six work together should matter more than stacking the highest overalls.
- **Careers** — players can move between both fictional games. Some may suit both, others neither. Keep the path from unsigned amateur and academy prospect to the first team, international selection, retirement and club history. Keep management easy for someone who delegates tactics and simulates to the next important decision.
- **Current scope** — preserve all seven real-world games, both editions and every existing save. Keep the Find N5 layouts at 400×920, 920×400, 860×946 and 946×860 dp in both themes. The owner declined player agents, relationships and language management. Press conferences and promises remain deferred.

## Reading the design history

This note reconciles 177 screenshots sorted by capture time and checked against overlapping passages. Later owner corrections take priority. Earlier labels were Soft Support, Hard Support and ADC. The final labels are Roamer, Support and Bot. The owner left the replacement name for the old Support **class** to design review. Utility is the working suggestion.

| Capture order, starting at 1 | Discussion |
| --- | --- |
| 1–41 | Team jobs, character kits, draft, rules, stats, tactical controls and initial simulation |
| 42–67 | Rename support roles, simplify classes, define specialities and skills |
| 68–103 | Player versus character, phase composites, synergy, growth and caching |
| 104–146 | Unlimited player specialities, universal shotcalling, rarity, combinations and live/background detail |
| 147–168 | Position and class proficiency, flexible drafts, swaps and the final Bot name |
| 169–177 | Cross-game skills, separate development, shared identity and career paths |

[Game sketches](#how-the-two-games-were-sketched) · [Player development](#player-specialities-and-development) · [Live simulation](#watching-live-and-simulating-the-rest-of-the-world) · [Cross-game careers](#careers-across-games) · [Implementation checks](#what-claude-can-reuse-and-what-needs-checking)

## How the two games were sketched

The notes below reconstruct the discussion in capture order. The owner’s instructions above take precedence. The numbers, examples and trade-offs in this section are design candidates unless a later decision confirms them. The screenshots show a management simulation. Neither underlying esport needs to be playable as a standalone action game.

### First pass · positions and responsibilities

The tables use the owner’s final position names. The shooter roles are a proposed way to give all six players distinct jobs. On either team, a player’s job, the class of the character they select and a leadership appointment are independent.

| MOBA position | Job in the proposed three-lane game |
| --- | --- |
| Top | Solo lane, frontline and split pushing |
| Jungle | Clear camps, gank and secure objectives |
| Mid | Solo lane, burst damage and roam |
| Roamer | Roam, initiate, disrupt, help jungle and top, take more resources than support |
| Bot | Farm for sustained damage and late fights |
| Support | Protect the Bot, ward, heal, shield and peel on a low budget |

| Shooter role | Attack | Defence | Recruitment emphasis |
| --- | --- | --- | --- |
| Entry fragger (ENT) | Break in and create space | Contest forward positions | Reaction, aim, movement, aggression, close range |
| Secondary fragger (SFR) | Trade the entry or take over | Rotate | Aim, reactions, positioning, awareness, adaptability |
| Sniper (SNP) | Seek the first pick | Hold long sightlines | Precision, patience, reactions, positioning, range |
| Lurker (LRK) | Gather information, flank, cut rotations | Roam | Timing, stealth, awareness, decisions, game sense |
| Utility support (SUP) | Enable a push or retake | Delay the push | Utility, timing, teamwork, communication, game sense |
| Anchor (ANC) | Cover flanks and the objective | Hold a site and clutch | Position, composure, defensive awareness, patience, clutch play |

Anyone in the six can be the in-game leader (IGL) or deputy. Evaluate leadership, communication, adaptability, decisions, composure and game sense. Allow a sniper to use a rifle or an anchor to lead an attack. Suggested lightweight controls cover mentality (attack/control/defend), tempo, economy risk, attack grouping, defensive roaming, roles and leadership. Leave movement orders, grenade lineups and detailed map instructions to the players.

### MOBA proposal

Blend approachable laning with flexible roles. The discussion drew on League, Dota, Mobile Legends, Honor of Kings and Wild Rift.

- Keep three lanes, two jungles with neutral camps and a river. The sixth player creates roaming and vision choices. Each side has three towers per lane, three inhibitors, two core towers and a core. Destroy the opposing core to win. A Drake gives stacking team bonuses and a Titan a temporary siege advantage.
- Initial example of 120 heroes (16 tanks, 18 bruisers, 18 fighters, 20 mages, 16 assassins, 16 marksmen and 16 utility heroes, without equal lane quotas), level cap 20, six item slots, two selectable universal spells, mana/energy/rage or unique resources, growing respawn timers, no friendly fire or competitive draws. Target duration in this draft was 25–40 minutes.
- Per side, ban three, pick three, ban three more, pick the last three. Across the match that involves 12 unique picks and 12 unique bans. A strong hero still depends on the assigned player’s proficiency.
- Multiple classes per hero and multiple viable positions. Vanguards initiate, wardens protect, juggernauts sustain, duelists fight one-on-one, divers reach the back line, assassins finish vulnerable targets. Mages specialise in burst, sustained combat or artillery. Marksmen deliver ranged damage, enchanters sustain allies, controllers deny space and specialists bend rules.
- Each hero has personal base stats, scaling, weaknesses and power spikes. The original Q/W/E/R shorthand became numbered skills and Ultimate.

Illustrative kits in Passive/Skill 1/2/3/Ultimate order, working names only.

| Example | Role and class | Mechanics |
| --- | --- | --- |
| Aegiron, Iron Sentinel | Top or support, vanguard/warden | Armour near allies, shield stun, allied shield, charge, damage-reduction zone |
| Veyra, Shadowblade | Jungle or mid, assassin/diver | Isolated-target bonus, piercing blade, invisibility, dash, delayed burst mark |
| Lysera, Star Archer | Bot, marksman | Stacking attack speed, piercing arrow, empowered basics, backward dash, long barrage |
| Sylune, Verdant Spirit | Either support, enchanter/controller | Healing grants speed, root, heal, slowing field, team regeneration |

### Shooter proposal

The owner specifically wants individual character skills and specialities, taking inspiration from Rainbow Six Siege and Valorant. The sketch combines tactical gunplay, counterplay and gadgets. The additional references were Counter-Strike and the character variety of Overwatch and Marvel Rivals. Abilities primarily create openings for gunplay.

- First proposal of 60 operators, 12 maps and seven in tournament rotation. Attack or defend a device on two or three sites. Routes through mid, chokepoints, elevation, doors, cameras, destructible barriers and varied sightlines change engagement ranges.
- Thirty seconds of preparation, two-minute rounds, buy equipment with round income, no mid-round respawns, friendly fire on. Switch after 12, first to 13 in up to 24 regulation rounds. Overtime by two with a sudden-death limit still to define. Participation and performance build ultimate charge.
- Alternate map bans and use series-specific picks. Initially three operator bans per side, six operators per team, no teammates duplicating operators, opposing mirrors allowed. Swap at the half and between maps. Operators can play either side with distinct strengths.
- Shared guns, armour and equipment. The suggested 35 weapons comprise six pistols, five SMGs, seven assault rifles, three battle rifles, three designated marksman rifles, four sniper rifles, four shotguns and three light machine guns. Player mastery and kit synergy guide purchases.
- Class options include duelist (mobility), breacher (open barriers), initiator (flash/stun), recon (detection), controller (smoke/denial), sentinel (traps/surveillance), engineer (fortify), medic (limited healing), infiltrator (deception) and marksman (precision). Entry could use duelist, breacher or initiator. Anchor could use sentinel, engineer or controller. There is no class quota in this sketch.

Illustrative operators in passive/tactical/signature/ultimate order, working names only.

| Example | Roles and class | Mechanics |
| --- | --- | --- |
| Bastion | Entry or secondary, breacher | Faster barrier work, concussion, breach charge, area disruption |
| Spectre | Lurker or support, recon | Detect equipment, throw sensor, scout by drone, temporarily reveal an area |
| Mirage | Support or lurker, controller | Resist visual interference, project smoke, holographic decoy, vision-denial field |
| Bulwark | Anchor or support, engineer | Faster deployment, proximity alarm, reinforced barrier, electronic suppression |
| Hawkeye | Sniper or secondary, marksman | Less sway, reconnaissance scope, precision boost, tracking visor |

### Ratings, patches and simulation

- The initial ratings-driven proposal uses weighted 0–100 role ratings. Include mechanics, reaction, movement, game sense, positioning, awareness, decisions, communication, coordination, teamwork, leadership, adaptability, composure, consistency, clutch play, ability use, trading, rotations and objective control. Track role and character proficiency, plus relevant map and weapon expertise. Players can change roles over a career.
- MOBA skills include farming, laning, jungle routes, team fighting, vision and build knowledge. Shooter skills include aim, precision, tracking, flicking, recoil, crosshair placement, range bands, entries, trades, holding, utility and economy. Separate tendencies for aggression, risk, roaming, weapons and utility. Two players with equal overall ratings can be a signature specialist vulnerable to bans or a flexible pick across patches.
- First cadence suggested four major patches a season with smaller ones between. Change stats, abilities, characters, items, weapons, maps, rotation, objectives, economy and resources. Let synergies and counters shift the meta, scouting and recruitment. The assassin/tank/mage win-rate chart was illustrative.
- Structured effects can power a quick simulation. Damage, healing, shields and stuns change survival and engagement odds. Movement, reveal, stealth, area denial, buffs and suppression affect positioning, information, territory and ability use. Combine ability, draft, matchups, team synergy and randomness. Better teams should win more often while leaving room for upsets.
- MOBA progression goes from draft through lanes, camps, ganks and first objectives to rotations, items, skirmishes, towers, team fights, major objectives and sieges. Shooter progression goes from map and operator selection through purchases, intel, utility and opening duels to trades, rotations, objective attempts and resolution by eliminations, device or time. Record the result of each stage.
- MOBA reports cover duration, K/D/A, gold and damage per player and team, towers, neutral objectives, CS and CS/min, gold/min, damage/min, healing, shielding, vision, control duration, solo kills, kill and objective participation and hero win rates.
- Shooter reports cover round history and scores, K/D/A, K/D and KDA ratios, damage and ADR, headshots, first kills/deaths and duel success, trades and traded deaths, utility assists/damage/blinds/effectiveness, KAST, plants, defuses and success, clutch attempts and wins from 1v1 to 1v6, double through hexa kills, rating, MVP, rounds, maps and win rates, championships and awards. Reconcile individual and team totals with the event log.

### Revisions to the first sketch

The owner wanted clearer roles, seven main hero classes and a small set of descriptive specialities. The conversation moved from a single list of tags to separate player and character models.

- Use **Roamer** for the flexible position and **Support** for the usual bottom-lane protector. Both supply vision. Roamer prioritises pressure, ganks, initiation and frequent jungle help on low to medium income. Support prioritises the Bot on lower income, with situational rotations and more peel, healing and shields. An assassin can roam and a mage can support. The alternatives Playmaker, Flex, Disruptor and Utility were considered for Roamer. Tank is a class, never the name of this position.
- The seven classes are **Tank, Bruiser, Fighter, Mage, Assassin, Marksman and Utility**. Utility was suggested to avoid confusing a class with the Support position. Enchanter alone was too narrow. Tank covers durability, disruption and control. An initiator goes ahead to charge or stun, a warden stays near allies to shield and intercept. Bruisers trade mobility or damage for endurance. Fighters emphasise offensive melee, mobility and execution. The earlier 13 classes became specialities or broad classes.
- One primary class, optionally a different secondary class, one or more playable roles. The owner capped characters at **three specialities**, usable across classes when justified by the kit. Use shared terms such as Burst across archetypes. No automatic stat bonus for the label. The following catalogues are design proposals.
- Hero slots are **Passive, Skill 1, Skill 2, Skill 3, Ultimate**. Aegiron’s revised kit uses Iron Resolve (armour near allies), Shieldbreaker (stun), Guardian’s Oath (ally shield), Defensive Charge (dash to an ally and intercept damage, superseding the enemy charge) and Unbreakable Fortress (reduce damage in an area).
- Track damage, scaling, cooldown, range, resource cost, duration, targeting, crowd control, healing, shielding and conditional effects per skill. A hero’s own profile covers sustained and burst damage, durability, mobility, control, utility, range, sustain, wave and jungle clear, objective damage, siege, early/mid/late power and difficulty. For example, Lysera’s sustained damage, objective damage and siege are high, durability low, scaling strong. Difficult kits should reward skilled users.
- Example profiles evolved to Aegiron (Tank/Utility, top/roam/support, warden/protector/counter-engage), Ragnar (Bruiser/Fighter, top/jungle, juggernaut/duelist/splitpush), Veyra (Assassin, jungle/mid/roam, burst/gank/execute), Lysera (Marksman, Bot/mid, DPS/on-hit/hypercarry), Kaelis (Marksman/Mage, Bot/mid, skillshot/sniper/poke), Sylune (Utility/Mage, support/roam, enchant/heal/control) and Tharok (Fighter/Bruiser, jungle/top, farm/summon/objectives). Later examples try a split-pushing tank, healing assassin, initiating marksman, durable mage, burst utility, protective fighter, summoning bruiser, recon medic or defensive marksman. Test the kit before accepting any pairing.

#### Proposed character specialities

| MOBA group | Shared labels across the seven classes |
| --- | --- |
| Damage | Burst, DPS, skillshot, critical strike, on-hit, damage over time, area damage, anti-tank, executioner, combo |
| Defence | Damage sponge, warden, protector, sustain tank, counter-engager, disengager, frontliner, drain fighter |
| Combat | Duelist, skirmisher, juggernaut, diver, brawler, berserker, counter-fighter, initiator |
| Mobility | Mobile, stealth, ambusher, reset, anti-mobility |
| Range | Artillery, poke, sniper |
| Utility | Enchanter, healer, shielder, buffer, debuffer, controller, zone controller, cleanser, reviver, resource specialist |
| Map | Splitpusher, siege, waveclear, vision specialist, ganker, invader, objective damage, objective security |
| Scaling | Early-game, mid-game, hypercarry |
| Other mechanics | Summoner, trap specialist, disruptor, transformation, resource manipulation |

This consolidates the earlier class-specific ideas, including battle, artillery, siege and control mages, resets and ambushes for assassins, roaming, anti-carry and sustained fighting. Ranged carries can specialise in aimed abilities, attack speed, crits, on-hit, burst, poke, tank killing, area damage, precision, mobility, utility, sieging or different power spikes.

| Shooter group | Shared labels across the ten classes |
| --- | --- |
| Offence | Entry, breaching, space creation, disruption, flanking, mobility |
| Defence | Fortification, trapping, area denial, objective defence, counter-utility, interception |
| Information | Reconnaissance, surveillance, tracking, detection, deception, stealth |
| Utility | Smoke, flash, concussion, electronic suppression, healing, shielding |
| Combat | Precision, close range, long range, weapon enhancement, equipment deployment, retake |

### Player specialities and development

**The three-tag cap applies to characters only.** The owner explicitly rejected a three-speciality player limit, position locks and a 1–200 CA/PA scale. Players may excel in any number of specialities across positions. Use 0–100 for current ability (CA), potential ability (PA), attributes, position and character proficiency, specialities, composites and role overall (OVR). Treat a high PA as development potential. A specialist and an adaptable caller can be equally valuable at equal CA. Rarity matters, including in generated future generations.

- One usual position with additional positions rated separately. Show strongest specialities on the profile, derive the leading one from proficiency and offer a Specialities tab with category and rating filters across all roles. A top player can have jungle strengths, even when those strengths rarely matter in lane.
- Use strengths to inform generation, growth, preferred actions, character selection, learning and situational performance. Evolve with coaching, training, experience, kit use, age, form and position changes. The example jungler develops from a mechanical ganker and duelist at 16 to tempo play at 20, objective calling at 25 and control or utility at 30. Retraining and practice can overcome unfamiliarity. Avoid charging a second CA cost or adding a second large bonus for a speciality already captured by attributes.
- **Shotcalling** is a speciality for every position in both games. Suggested split of decision-making 25%, communication 20%, game sense 15%, leadership 15%, map awareness 10%, composure 10%, adaptability 5%. Consider macro, micro, objective, engage and defensive callers, a draft specialist, tempo controller and secondary caller. Allow multiple capable voices with primary and secondary appointments. Captain and primary caller can differ.
- The early speciality bands were weak 0–39, developing 40–59, competent 60–69, proficient 70–79, expert 80–89 and elite 90–100. The owner subsequently reserved the top end for exceptional, generational talent. The high numbers in profile illustrations should never seed the population.

#### How player strengths could match kits

The groups below are for browsing. A player can use any group. The suggested mapping links skill patterns to compatible kit mechanics. It does not guarantee performance or block a selection.

| Usual position | Example player specialities and matching kit traits |
| --- | --- |
| Top | Splitpusher → duel/siege. Lane bully → burst/juggernaut. Weakside → warden/sustain/disengage. Team fighter → engage/frontline/control. Duelist → skirmish/counter. Scaling carry → hypercarry/drain. Frontliner → damage sponge/warden. Backline diver → dive/disrupt. |
| Jungle | Power farmer → sustained area damage/sustain. Ganker → initiate/burst/mobility. Invader → duel/skirmish/ambush. Objective specialist → damage/zoning. Counter-ganker → counter-engage/warden/control. Utility → enchant/initiate/debuff. Carry → hypercarry/execute/DPS. Tempo → mobility/gank/early strength. Control → zones/traps. Duelist → drain/skirmish. |
| Mid | Roaming → mobile/ambush/gank. Lane dominator → poke/burst/duel. Control → zoning. Scaling → hypercarry/battle mage. Burst → mage/assassin. Artillery → poke/sniper. Waveclear → siege/area. Assassin → execute/dive/reset. Playmaker → initiate/control/disrupt. |
| Roamer | Playmaker → engage/disrupt. Ganker → ambush/burst. Invader → skirmish/dive. Vision → reveal/trap. Initiator → frontline. Disruptor → control/debuff. Objective specialist → zoning/warden. Counter-roamer → disengage/counter. Utility → enchant/buff/heal. |
| Bot | DPS → on-hit/crit. Skillshot → artillery/sniper. Burst → execute. Hypercarry → crit/on-hit. Lane bully → early poke/burst. Anti-tank → DPS/on-hit. Mobile → skirmish. Siege → artillery. Utility → control. Teamfight carry → area/DPS/scaling. |
| Support | Protector → warden. Enchanter → buffs. Sustain → heal/shield. Engage → initiate/control. Poke → artillery. Disengage → counter-engage. Vision → traps. Lane bully → early poke/disrupt. Defence → warden/cleanse/shield. |
| Entry | Aggressive entry, space creator, breacher, opening duelist, mobile entry. Match to duelists, breachers or initiators. |
| Secondary | Trade specialist, follow-up entry, rifler, flex fragger, close-range specialist. Trade with duelists, breachers or initiators. |
| Sniper | Aggressive, passive, opening pick, angle holder, mobile. Aggressive fits marksman or duelist. |
| Lurker | Flanker, information gatherer, infiltrator, rotation reader, timing specialist. Recon or infiltrator for intel, infiltrator or duelist for flanks. |
| Utility support | Smoke, recon, flash, breach support or defensive utility. Controllers smoke, recon and engineers scout, sentinels, medics and engineers defend. |
| Anchor | Site holder, trap specialist, clutch specialist, defensive controller, retake specialist. Sentinel/engineer for traps, add controller for holds, initiator/breacher/controller for retakes. |

### Phase-specific ratings

The owner wants a ZenGM-style approach. Derive a small set of composites from the underlying skills. Combine the player, their selected character and patch, proficiency, opponents, tactical fit and teammates. OVR is a scouting summary. A balanced six can beat six high-OVR stars through protection, vision, engagement and resource distribution. Do not impose a flat penalty on multiple carries. They can still win through draft, execution and sensible allocation.

- MOBA inputs expand to attack timing, skillshot accuracy, movement, reactions, combos, ability use, last hits, trading, wave and resource management, laning, duels, skirmishes, team fights, targeting, positioning, survival, jungle clear, pathing, ganking, invading, awareness, rotations, vision, objectives, split pushing, decisions, hero/matchup/build/meta knowledge, communication, coordination, leadership, adaptability, composure, consistency, concentration and clutch ability.
- Suggested MOBA composites cover laning, farming, trading, duelling, jungle efficiency, ganking, skirmishing, teamfighting, initiation, protection, objective and vision control, map pressure, split pushing, siege, defensive control, survival, late-game macro, clutch and adaptability. For example, a farmer with strong pathing can prefer Tharok, a ganker with sharp rotations can prefer Veyra or Nyx. Compare on kit and current team needs and individual matchups.
- After draft evaluate early/mid/late strength, frontline, backline, burst, engage, disengage, peel, crowd control, poke, sustain, waveclear, siege, objective damage versus securing power, map pressure, resource efficiency, physical/magical/true damage balance and coordination.
- Examples of relevant inputs include lane/trade/duel for a top trade, farm/efficiency for a jungle clear, ganking/awareness/survival for a mid gank, skirmish/position/initiation in river, control/vision/teamfight for a Drake, burst/targeting/protection in a backline dive, split/siege/pressure at a tower, defence/waveclear/protection at base, and fighting/macro/clutch in a deciding team fight. Track real health, gold, experience, items, cooldowns, deaths, respawns and structures. Two dead teammates cannot fight.
- Shooter composites cover first duel, entry execution, trades, close/mid/long-range combat, utility, information, map control, flanking, site execution and defence, retakes, rotations, economy, post-plant, clutch, coordination, adaptability and survival.
- Cache individual composites when attributes change, positional summaries and compatibility when relevant skills or proficiencies change, character values on patches, coordination on familiarity changes and composition after drafting. Refresh state modifiers when necessary, career totals at match end. Derive compatibility on demand and store only practised character mastery. Benchmark before adopting. Avoid a permanent player-by-character matrix.

| Example composite | Proposed weights in percent, adjustable by position |
| --- | --- |
| Laning | Laning 25, trading 20, last hits 15, wave management 15, positioning 10, matchup knowledge 10, reaction 5 |
| Teamfighting | Teamfighting 20, positioning 20, target selection 15, ability use 15, coordination 10, mechanics 10, composure 10 |
| Objective control | Objective control 25, decisions 20, awareness 15, vision 15, coordination 10, ability use 10, reaction 5 |
| Late-game macro | Decisions 25, awareness 20, rotations 15, wave management 10, communication 10, adaptability 10, composure 10 |

The example calculator illustrated how changing a skill affects a composite rating. The game would calculate these ratings automatically.

### Catalogue sizes and possible combinations

These are proposed browsing lists. Match broadly equivalent terms to the same underlying definition when practical. The position examples above show common uses. The later consolidated lists used the following counts.

- **70 MOBA player specialities.** Laning (8) covers lane bully, lane dominance, weakside, trading, wave management, waveclear, farming and resource efficiency. Jungle (10) uses the ten styles above. Combat (10) covers duelling, skirmishing, teamfighting, frontlining, diving, burst, combos, execution, survival and counter-engage. Damage (10) covers DPS, skillshots, hypercarry, anti-tank, mobile carry, artillery, siege, utility carry, teamfight carry and poke. Support (8) covers protection, enchanting, sustain, engage, disengage, vision, defence and playmaking. Macro (8) covers split pushing, roaming, counter-roaming, rotations, map control and early/mid/late play. Leadership (8) uses the caller roles above excluding deputy. Adaptability (8) covers flex, meta, counterpicks, mechanics, clutch, scaling, control and individual characters.
- **40 shooter player specialities.** Thirty from the six shooter rows above, eight leadership specialities (shotcaller, macro, micro, objective, defensive, economy, tempo and draft), plus flex and operator specialist. A kit can mix mechanics across classes, for example healing with entry, stealth with site denial, or a recon operator who disables electronics on a retake.

The conversation used a variable-size calculator. Recalculated here with whole-number proficiency scores and distinct primary and secondary positions. These are theoretical upper bounds, with no instruction to generate every combination.

| Count | MOBA | Shooter |
| --- | ---: | ---: |
| Hero/operator classes, with primary and optional different secondary configurations | 7 → 49 | 10 → 100 |
| Available character specialities | 60 | 30 |
| Unordered sets of one / two / three | 60 / 1,770 / 34,220 | 30 / 435 / 4,060 |
| Total sets of one to three | 36,050 | 4,525 |
| Primary class only × sets | 252,350 | 45,250 |
| Primary and optional secondary × sets | 1,766,450 | 452,500 |
| Including 63 nonempty subsets of six playable positions | 111,286,350 | 28,507,500 |
| Player specialities considered as present/absent, with just one primary position | 6 × 2⁷⁰ | 6 × 2⁴⁰ |
| Position + class + player speciality proficiencies | 6 + 7 + 70 = 83 | 6 + 10 + 40 = 56 |
| Including individual mastery of the proposed launch pool | 203 | 116 |
| Binary general strengths, 30 ordered position pairs | 30 × 2⁸³ | 30 × 2⁵⁶ |
| Full general proficiencies, 101 values each | 30 × 101⁸³ | 30 × 101⁵⁶ |
| Full proficiencies including character mastery | 30 × 101²⁰³ | 30 × 101¹¹⁶ |

Combined, there are **139,793,850** possible character classifications in the example. A dual-game player has 12 position, 17 class and 110 speciality proficiencies, or 139 general and 319 including 180 individual characters. With both position pairs, the counts become 900 × 2¹³⁹, 900 × 101¹³⁹ and 900 × 101³¹⁹ respectively. These exclude four CA/PA values, attributes, personality, map and weapon expertise. Realistic profiles are highly correlated. Use the formulas if the catalogue changes.

### Rating rarity over long careers

The owner wants 90–100 to feel generational. Avoid rosters full of 80s and 90s across CA, PA or individual stats even in season 50. Scout a 75 seriously. A 65 CA specialist could still have 85 in one skill. A great mechanical player might be a middling caller.

| Proposed guide | Interpretation |
| --- | --- |
| 0–9 / 10–19 / 20–29 / 30–39 | Very limited / beginner / developing amateur / competitive amateur |
| 40–49 / 50–54 / 55–59 / 60–64 | Semi-pro / lower pro / average pro / solid pro |
| 65–69 / 70–74 / 75–79 | Established high-level / top pro / world class |
| 80–84 / 85–89 | International star / exceptional world class |
| 90–94 / 95–98 / 99–100 | Generational / historical anomaly / theoretical limit |

An illustrative million-player CA distribution assigns 100,000 at 0–19, 250,000 at 20–29, 350,000 at 30–39, 200,000 at 40–49, 80,000 at 50–59, 18,000 at 60–69, 1,900 at 70–79, 90 at 80–84, nine at 85–89 and one at 90+. Calibrate by title and worldwide population. These examples are neither quotas nor league eligibility requirements.

Make high starting PA rare. Development is uncertain, with diminishing returns, skill trade-offs and age-related mechanical decline alongside strategic growth. Measure new intakes and active populations over many generations. Correct generation and development at source. Preserve existing players. Weighted composites should avoid double-counting, for example adding a flat shotcaller bonus to the very attributes that produced that label.

### Watching live and simulating the rest of the world

The later request for continuous live play supersedes the early text-only proposal. The owner wants both genres to be fun to watch, with the spectator appeal of *Teamfight Manager*. Keep original art, gameplay and presentation. Make decisions visible without requiring constant intervention. A manager could watch a rotation arrive late at a neutral objective, or see how a shooter opening pick forced a retake.

| Detail | MOBA | Shooter |
| --- | --- | --- |
| Fast background | Advance in time between meaningful events. Aggregate farm, regional movement, vision, combat, gold, relevant abilities and objective contests. | Resolve zones, engagements, ability effects, health and device events with full round economy. |
| Optional live text | Chronological commentary, evolving scoreboard, objectives and fights | Round state, purchases, kills, objective progress and commentary |
| Continuous presentation | Present positions, vision areas, minion kills, attacks, casts, cooldowns, gold and objective combat | Present movement, shots or bursts, utility deployment, damage, plants, disables and remaining players |

Share rules, state, ratings, skill effects, resources, probability assumptions, win conditions, box scores, standings and career updates. The suggested low-cost prototype would interpolate movement between authoritative events. More detailed resolution is an option where it improves viewing. Compare character strength and match statistics over thousands of watched and background games. Different resolution methods can consume randomness differently. A single recorded match must agree across live feed, replay and report, including after skipping.

The discussion compared 35 minutes at 60/20/10/5 Hz (126,000/42,000/21,000/10,500 updates) to an illustrative 800 events. Update count alone cannot establish a speedup. Keep background runs free of rendering and unneeded commentary. Reuse buffers and measure phone memory, heat, responsiveness and simulation throughput.

The separate conversation proposed temporary coordinates, action history, commentary and watched replay data, detailed box scores through season rollover, and permanent results, aggregate character records, player seasons, career stats, standings and awards. **This is an open retention proposal for a future product.** The current game keeps its retention settings, archived reports, replays and history. Changing storage needs an explicit compatibility decision. Do not delete records for performance.

### Flex drafting and swapping positions

The owner wants primary and secondary positions for everyone plus an actual proficiency in **all six** positions. The secondary role is a preference that often carries little practical strength. Keep assigned position, position proficiency, class familiarity, speciality fit and character mastery separate. Record all seven MOBA or ten shooter class proficiencies. Include map and weapon familiarity in the shooter.

- Top, Jungle, Mid, Roamer, **Bot** and Support are final position names in the discussion. Bot can use any class. Marksman is a class. DPS, skillshot and hypercarry are possible styles. Changing the name leaves all combination counts intact.
- An example Bot main has Bot 84, Mid 65, Marksman 86 and Mage 79. The same mage can be more useful in Bot than Mid. A Mid player strong on bruisers may still lack top matchup knowledge. A utility player could also anchor, and a sniper can play a controller. Evaluate the relevant mechanics for the actual task instead of averaging every proficiency.
- A bruiser viable in top, jungle and mid can conceal the intended lane. AI coaches can compare assignments for the whole six. Let them automate drafting, tempo, composition, mentality and leadership by default.
- Distinguish exchanging drafted heroes, a temporary lane swap, a whole-match assignment, between-map series swaps, emergency cover, permanent retraining and learning another class. Temporary lane movement should leave registration intact and avoid an unfamiliar-role penalty when responsibilities are unchanged. Develop proficiency through practice, matches, coaching, relevant skills and remaining potential.

### Careers across games

The owner wants transfers between these titles and the possibility of being great, ordinary or weak in either or both. The discussion proposes one identity with age, nationality, personality and transferable skills, plus separate per-game profiles. This concerns the two fictional esports within the prospective app. It does not imply sharing save files with the real-world app.

- Share reaction speed, communication, decision-making, concentration, composure, adaptability, leadership, coordination, learning and consistency. Develop MOBA last hitting, waves, jungle routes, builds, combos, objectives, trades, side lanes, hero knowledge and game sense separately from shooter aim, recoil, crosshair placement, weapons, clearing angles, utility, trading, economy, operator knowledge and game sense.
- Separate CA/PA per game is a proposal. The examples include a MOBA specialist (78/82 versus 32/48), dual talent (74/83 versus 72/81), someone in the wrong game (43/54 versus 58/84), ordinary in both (38/49 versus 36/47) and an exceptional specialist (92/95 versus 42/59). Generational potential in both would be extraordinarily rare.
- Consider interest and ambition, cross-game scouting, secondary training, shared learning advantages, per-game reputation, decline through inactivity, returns and coaching. Dual contracts at one organisation would compete for practice time and calendar space. A strong MOBA caller might become an effective IGL while still learning to aim.
- An example career runs from academy Mid at 15 to pro debut at 18, switching games at 21, winning internationally as a secondary fragger and caller at 24, returning to MOBA Support at 30 and coaching at 34. Allow failed prodigies, late bloomers and unexpected role changes over 100 seasons. These ages are storytelling examples.
- Generate the second esport’s profile deterministically when a scout, training session or player interest first calls for it. This keeps undiscovered talent stable across reloads without storing unused profiles for the whole population.

## What Claude can reuse and what needs checking

The following are code observations at f26644e and proposed checks for design review. They do not specify a new ruleset. Paths are relative to `native-android/app/src/main/java/dev/uem/em/`.

| Area | Existing code | First check for a future prototype |
| --- | --- | --- |
| Lineups | `titles/Titles.kt` exposes `TitleDef.teamSize`. Review `sim/Lineups.kt`, `Draft.kt` and `Subs.kt`. | Both teams field six distinct eligible people. The last slot can be drafted, substituted and credited in a series. |
| MOBA | `sim/MobaEngine.kt` indexes a hero as side × 5 + slot and allocates ten entries for damage history and score lines. `ui/MobaView2.kt` reads five assist bits. | Slot six on side one must never collide with slot one on side two. Credit the last assister in the live feed, replay and report. |
| Shooter | `sim/TacticalEngine.kt` and `sim/QuickSim.kt` already size parts of the round by team size. `sim/Broadcast.kt` recognises an ace at five kills. | Check `sim/ShooterRound.kt`, economy, spawns and `ui/ShooterView2.kt` with twelve participants. Define an ace for the new rules before displaying it. |
| Watching | `sim/Replay.kt` records events. `sim/Broadcast.kt` derives moments and camera cuts. `ui/Watch.kt` and `ui/LiveScreens.kt` are existing entry points. | Compare the live result against playback from a saved record. Watching or skipping the same already simulated game should keep its result. |
| Careers | `sim/Early.kt` stores data per score line. Quick simulation, player ratings, season totals, call-ups and awards also use title-specific assumptions. | Round-trip a twelve-player fixture and a legacy ten-player fixture independently. Reopen old weekly pages after a save, load and season change. |

## Reference repositories for a Teamfight Manager 2-style 2D engine

On 22 Dec 2026 the owner shared repositories "because iw the 2d engine to eventually be like teamfight manager 2". They are references for design only. Read them for ideas and do not copy code: a licence decides what may be reused, and two of them have none.

| Repository | Licence | What to learn from it |
| --- | --- | --- |
| Talha-Dogan/GridAutoBattler (Unity 6, C#) | No licence file: all rights reserved | A preparation → combat → resolution loop per level. Formations are data assets placed on grid columns, and units run a small finite-state machine (idle, move, attack, dead). An event bus keeps game logic apart from the interface, and object pools avoid allocation spikes in long fights. |
| tacticians-academy/teamfight-simulator (TypeScript) | `package.json` says ISC; the repository has no licence file | A fixed 30 Hz tick runs either animated or headless (`fastForwardUntil`), so watching and simulating play out the same fight. A delayed-callback queue handles timed effects. Projectile, shape, hex and target effects are objects advanced every tick. Units choose a target, path into attack range on a hex board, auto-attack, build mana and cast. |
| esports-manager (Python, uploaded zip) | GPL-3.0 | Another esports manager's feature list (`FEATURES.md`). Compare its features only. Its code cannot enter this app unless the app takes the same licence. |
| Claude-Code-Game-Studios, oil-ui, ai-game-dev-plugin, awesome-gamedev-agent-skills | MIT / MIT / Apache-2.0 / Apache-2.0 | Agent workflows and interface guidance. The last one is already in `.agents/skills`. |
| ares-tileforge | AGPL-3.0 | Tile-map generation. Ideas only: AGPL code cannot enter the app. |

**What a TFM2-style engine needs here.** The existing MOBA engine (`sim/MobaEngine.kt`) already runs on a fixed tick with a recorded event stream (`sim/Replay.kt`), and the viewer plays the record back. A Teamfight Manager-style arena would add:

- a small square or hex arena rather than three lanes;
- short rounds that end on kills or a timer, best of several rounds;
- per-character auto-attack, mana and skill timers;
- target priorities set by the coach (focus the carry, peel, dive);
- the draft and bans the engine already has.

Keep the rule that a watched game and a skipped game have the same result: one tick loop, rendered or not. Any such engine is for the fictional 6v6 app discussed above, not for the seven real games, until the owner decides.

## Before implementation

**Proposed isolation if the owner chooses another app.** Reuse management systems where practical. Give the fictional app a distinct Android application ID, catalogues, rules, assets, save and backup directories and import validation. Verify side-by-side installation, upgrades and rejection of incompatible imports without modifying either career. Do not assign an existing package to the new rules or convert a career automatically.

Agree on packaging, the first prototype, exact character pools, balance, update frequency, history retention and a migration plan before changing architecture. Document benefits, cost, risks and alternatives. Verify old saves on copies. See [architecture](ARCHITECTURE.md), [owner decisions](DECISIONS.md) and [known issues](KNOWN_ISSUES.md).
