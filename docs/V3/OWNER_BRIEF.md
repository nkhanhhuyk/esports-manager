> Owner-supplied V3 design brief, 26 December 2026. This is a requirements reference. See HANDOVER.md for current scope and build instructions. No existing APK was supplied.

# Esports Manager V3 — Complete Development Instructions

## 1. Project objective

I want you to develop the third iteration of my esports manager game as a new, standalone Android application, using my existing esports manager application and its source code as the foundation.

This is not simply an update to the existing application. It is a new generation of the game that should retain the strengths of the previous application while substantially improving its architecture, simulation, gameplay, user interface, performance, depth and long-term scalability.

The previous application contains seven esports titles. The new application must contain only two completely fictional esports titles:

- A 6v6 MOBA.
- A 6v6 tactical FPS shooter.

You are responsible for inventing an original name, identity, logo, terminology, competitive ecosystem and gameplay mechanics for each title.

Both titles must exist within the same persistent esports universe.

### Reference materials

- Existing APK: [ATTACHED APK]
- Existing source code/repository: [REPOSITORY LINK]
- UI redesign reference images: [UI IMAGE LINK]
- MOBA match engine reference images: [MOBA IMAGE LINK]
- FPS match engine reference images: [FPS IMAGE LINK]

Study all the provided materials thoroughly before beginning implementation.

---

## 2. Transition from the existing application

Before making major changes, audit the existing application and source code.

Identify:

- Existing features and functionality.
- Application architecture.
- Database architecture.
- Simulation systems.
- Competition systems.
- Player development systems.
- Transfer and contract systems.
- Existing UI screens.
- Match engines and rendering systems.
- Reusable components.
- Performance bottlenecks.
- Bugs and incomplete features.
- Hardcoded assumptions related to the seven previous esports titles.

Reuse reliable existing systems where appropriate. Rewrite systems that are unsuitable for the new vision.

Do not unnecessarily rebuild functioning systems from scratch.

However, do not retain outdated architecture merely because it already exists.

Create a separate repository or development branch for V3. Do not overwrite or damage the existing application.

Give the new Android application its own package identifier and save storage so that it can coexist with previous versions.

Remove dependencies on real-world esports databases, scraping services and real-life esports teams, players and competitions.

Preserve all useful management features from the previous application unless they conflict with the new design.

---

## 3. Completely fictional esports universe

The entire esports ecosystem must be fictional, with the exception of real geographical locations, countries, nations and territories.

The following must be fictional:

- Esports titles.
- Game developers and publishers.
- Professional players.
- Academy players.
- Amateur players.
- University players.
- Coaches.
- Analysts.
- Scouts.
- Managers.
- Other staff members.
- Esports organisations.
- Teams.
- Universities represented in the esports ecosystem.
- Sponsors.
- Competition names.
- Heroes.
- Agents.
- Operators.
- Items.
- Weapons.
- Equipment.
- Skills.
- Abilities.
- Runes.
- Emblems.
- Neutral monsters.
- Neutral objectives.
- Maps.
- Locations within maps.
- Lore.
- In-game terminology.
- Game patches and updates.

You may take inspiration from real-world esports, but do not directly copy protected characters, assets, maps, names or branding.

Create an original and believable esports universe.

---

## 4. Procedural world generation

Every new career save must generate a new fictional esports universe.

Do not simply load the same predefined players and coaches into every save.

Generate unique:

- Player names.
- Player aliases.
- Nationalities.
- Ages.
- Birthdays.
- Attributes.
- Current abilities.
- Potential abilities.
- Personalities.
- Playstyles.
- Specialties.
- Character proficiencies.
- Position proficiencies.
- Career ambitions.
- Financial expectations.
- Relationships.
- Coaches and staff.
- Organisations and team identities.
- Initial rosters.
- Competitive histories where appropriate.

Use culturally appropriate name-generation systems for every supported nationality.

Generate fictional team names, logos, colours, abbreviations, locations, financial circumstances and organisational identities.

Ensure that different saves produce genuinely different competitive landscapes.

Implement seeded procedural generation so that a user can optionally reproduce a world using its seed.

Use persistent unique IDs rather than names as database identifiers.

Provide configurable world-generation settings, including:

- Random seed.
- Starting year.
- Starting organisation.
- Playable countries.
- Simulation detail.
- Player generation density.
- Competition detail.
- Starting reputation.
- Starting financial conditions.

All countries and territories must exist and remain active in the simulation regardless of whether the user selects them as playable.

The two fictional esports titles themselves should have consistent identities and established game mechanics across saves. Their competitive metas and patch histories may evolve differently in each save.

---

## 5. Global geographical coverage

Every country, nation and territory must have its own competitive ecosystem for both esports titles.

Do not restrict the game to major esports regions.

Include sovereign states, dependencies, overseas territories and other separately represented geographical jurisdictions.

Even countries with very small populations must have functional esports ecosystems.

Create a central geographical database containing:

- Countries and territories.
- Nationalities.
- Regions.
- Subregions.
- Continents.
- Cities where appropriate.
- Population-related generation weights.
- Languages.
- National esports reputation.
- Regional affiliations.

Geographical representation is for simulation purposes and does not imply a political position.

Countries with historically smaller esports scenes should still have opportunities to develop into major esports powers over time.

No country should be permanently prevented from producing world-class players.

---

## 6. Domestic competition ecosystems

Every country and territory must have separate domestic competition ecosystems for both esports titles.

At minimum, implement:

### Professional competitions

- Top-division professional league.
- Lower professional divisions where appropriate.
- Promotion and relegation.
- Regular seasons.
- Playoffs.
- Domestic championships.
- Domestic cups.
- Qualification for international competitions.

### Academy competitions

- Academy leagues.
- Academy cups.
- Academy playoffs.
- International academy competitions.
- Developmental player eligibility rules.
- Promotion of players into senior teams.

### Semi-professional competitions

- Semi-professional leagues.
- Semi-professional cups.
- Qualification pathways into professional competition.

### Amateur competitions

- Amateur leagues.
- Amateur tournaments.
- Open qualifiers.
- Independent amateur teams.
- Community competitions.
- Pathways into semi-professional and professional competition.

### University competitions

- University leagues.
- University championships.
- University cups.
- Inter-university tournaments.
- Regional university competitions.
- International university championships.
- Graduation and eligibility systems.
- Recruitment pathways into professional esports.

### Additional developmental competitions

Where appropriate, implement:

- Youth leagues.
- High school competitions.
- Junior championships.
- Development leagues.
- Regional domestic leagues.
- Independent open circuits.
- Invitational tournaments.
- Preseason tournaments.
- Offseason tournaments.
- Showmatches.
- All-star events.

Design a scalable competition-generation system rather than manually hardcoding competitions for every country.

Every jurisdiction must have at least its own professional, academy, amateur and university league for each game.

League sizes, formats and additional divisions should be configurable. Small countries may use smaller competition structures while still maintaining all required competition categories.

All competitions must have meaningful relationships with the wider esports ecosystem.

---

## 7. International competition ecosystem

Implement a comprehensive international competitive structure for both esports titles.

### Club competitions

- Subregional championships.
- Regional championships.
- Continental championships.
- Intercontinental championships.
- World championships.
- International invitationals.
- Secondary international championships.
- Lower-tier international competitions.
- International academy championships.
- International amateur championships.
- International university championships.

### National team competitions

- Regional national team championships.
- Continental national team championships.
- World cups.
- International qualifiers.
- International friendlies.
- Youth national team competitions.
- University national representative competitions.
- Multi-sport esports events.

Implement national team selection, eligibility, coaching appointments and international duty.

Create multiple levels of international competitions so that smaller organisations and emerging countries can participate meaningfully.

Include direct qualification, circuit points, regional qualifiers, last-chance qualifiers and secondary international competitions for teams that narrowly miss the main world championship.

Competition formats must support:

- Single and double round robin.
- Single elimination.
- Double elimination.
- Swiss systems.
- Group stages.
- Play-ins.
- Promotion and relegation playoffs.
- Best-of-one, best-of-three, best-of-five and other configurable series formats.
- Multi-stage tournaments.

Implement competition histories, records, champions, qualification rules and historical standings.

---

## 8. Fictional 6v6 MOBA

Design a complete original 6v6 MOBA inspired by the strengths of games such as:

- League of Legends.
- Dota 2.
- Mobile Legends.
- Honor of Kings.
- Arena of Valor.
- Wild Rift.
- Vainglory.
- Heroes of the Storm.
- Smite.
- Other relevant MOBAs.

Do not simply combine every mechanic from these games. Create a coherent original game with its own strategic identity.

### Player positions

The six primary positions must be:

1. Top.
2. Jungle.
3. Mid.
4. Bot.
5. Support.
6. Roamer.

Support and Roamer must be genuinely different positions with different responsibilities.

Design the map, economy, objectives and game mechanics around six players per team.

Do not simply add a sixth player to an existing five-player MOBA structure without balancing the game around that change.

### Hero classes

Include at minimum:

- Tank.
- Bruiser.
- Fighter.
- Mage.
- Assassin.
- Marksman.
- A uniquely named utility or protective class that does not conflict with the Support position.

Heroes may have hybrid characteristics.

### Hero specialties

Create an extensive specialty system, including examples such as:

- Split pushing.
- Teamfight initiation.
- Frontline protection.
- Burst damage.
- Sustained damage.
- Crowd control.
- Poke.
- Assassination.
- Mobility.
- Objective control.
- Power farming.
- Ganking.
- Counter-jungling.
- Zone control.
- Healing.
- Shielding.
- Peeling.
- Skillshot damage.
- Attack-speed scaling.
- Siege.
- Disengagement.
- Early-game pressure.
- Late-game scaling.

Each hero may have up to three specialties.

Specialties must not be unnecessarily restricted to particular classes or positions.

### Hero abilities

Each hero must have:

- Passive ability.
- Skill 1.
- Skill 2.
- Skill 3.
- Ultimate ability.

Create actual functional ability mechanics, not merely descriptions.

The simulation must account for:

- Damage.
- Healing.
- Shielding.
- Cooldowns.
- Resource costs.
- Range.
- Area of effect.
- Targeting.
- Crowd control.
- Movement.
- Buffs.
- Debuffs.
- Ability interactions.
- Scaling.
- Conditional effects.
- Status effects.
- Damage types.
- Defensive attributes.
- Death and respawning.

Build a reusable, data-driven ability system capable of supporting many different hero mechanics.

Avoid writing a completely separate simulation implementation for every hero where reusable effect components would work.

### MOBA gameplay systems

Design and implement:

- Lanes.
- Jungle areas.
- River areas.
- Brush and terrain.
- Vision.
- Fog of war.
- Minion waves.
- Turrets.
- Defensive structures.
- Bases.
- Core victory objectives.
- Neutral monsters.
- Major neutral objectives.
- Gold.
- Experience.
- Levels.
- Item purchases.
- Item upgrades.
- Item builds.
- Runes.
- Emblems.
- Talent systems where appropriate.
- Recall mechanics.
- Respawn timers.
- Laning.
- Farming.
- Ganking.
- Rotations.
- Invades.
- Objective contests.
- Teamfights.
- Split pushing.
- Sieges.
- Comeback mechanics.
- Drafting.
- Pick and ban systems.
- Counterpicks.
- Composition synergy.
- Multiple viable strategic approaches.

Design the rules and balance of these systems yourself.

Create enough original heroes, items, runes, emblems, objectives and maps to support a varied competitive meta.

Do not rely on placeholder heroes with identical abilities or superficial statistical differences.

Every hero should have a meaningful gameplay identity, strengths, weaknesses and strategic purpose.

---

## 9. Fictional 6v6 tactical FPS

Design a complete original 6v6 tactical FPS inspired by:

- Counter-Strike 2.
- Valorant.
- Rainbow Six Siege.
- Other relevant tactical shooters.

Combine tactical gunplay, economy management, unique character abilities, utility usage, team coordination and objective-based gameplay into one coherent original title.

### Player roles

Design six complementary competitive player roles.

Potential responsibilities include:

- Entry fragging.
- Secondary entry and trading.
- Reconnaissance and information gathering.
- Utility and area control.
- Defensive anchoring.
- Lurking and flanking.
- Sniping.
- Breaching.
- Shotcalling.
- Support.

Determine the final six primary roles based on the game's mechanics.

Allow players to have specialties outside their primary role.

Shotcalling should be a player specialty rather than a compulsory exclusive position.

### Agents and operators

Create an original roster of fictional playable characters.

Every character must have:

- Original name.
- Visual identity.
- Background or lore.
- Character class.
- Specialties.
- Strengths.
- Weaknesses.
- Unique abilities.
- Tactical purpose.
- Interactions with teammates and opponents.

Design an appropriate ability structure for the shooter.

Abilities should complement gunplay rather than make weapon skill irrelevant.

### Shooter gameplay systems

Design and implement:

- Attacking and defending.
- Round-based gameplay.
- Objective planting and defusing.
- Alternative objective modes where appropriate.
- Round timers.
- Match victory conditions.
- Side switching.
- Overtime.
- Weapon economy.
- Equipment purchases.
- Armour.
- Pistols.
- Rifles.
- SMGs.
- Shotguns.
- Sniper rifles.
- Other appropriate fictional weapons.
- Recoil.
- Accuracy.
- Range.
- Damage.
- Penetration.
- Reloading.
- Ammunition.
- Movement accuracy.
- Reaction time.
- Positioning.
- Cover.
- Line of sight.
- Visibility.
- Smoke.
- Flash abilities.
- Reconnaissance.
- Drones.
- Cameras.
- Traps.
- Shields.
- Breaching.
- Destructible surfaces where appropriate.
- Deployable gadgets.
- Team communication.
- Utility coordination.
- Trading.
- Crossfires.
- Rotations.
- Clutch situations.
- Retakes.
- Saving weapons.
- Economy management.
- Map vetoes.
- Agent selection.
- Tactical preparation.

All weapons, equipment, abilities, maps and agents must be original.

Create maps with different strategic identities, layouts, objectives, routes, verticality and tactical opportunities.

Implement actual functional mechanics for the simulation.

Do not simply determine the winner using team overall ratings and then generate unrelated visual events.

---

## 10. Player attributes and development

Create a comprehensive player attribute system with shared attributes and game-specific attributes.

### Shared attributes

Include attributes relating to:

- Mechanical ability.
- Game intelligence.
- Decision-making.
- Reaction speed.
- Awareness.
- Adaptability.
- Communication.
- Teamwork.
- Leadership.
- Consistency.
- Concentration.
- Composure.
- Discipline.
- Work ethic.
- Creativity.
- Aggression.
- Risk management.
- Mental resilience.
- Performance under pressure.

### MOBA-specific attributes

Include:

- Laning.
- Farming.
- Trading.
- Skillshot accuracy.
- Ability usage.
- Combo execution.
- Positioning.
- Map awareness.
- Vision control.
- Jungle pathing.
- Ganking.
- Objective control.
- Teamfighting.
- Macro play.
- Micro play.
- Itemisation.
- Draft understanding.
- Wave management.

### FPS-specific attributes

Include:

- Aim.
- Tracking.
- Flicking.
- Crosshair placement.
- Recoil control.
- Movement.
- Reaction time.
- Target switching.
- Utility usage.
- Information gathering.
- Positioning.
- Trading.
- Entry ability.
- Defensive ability.
- Clutch ability.
- Map knowledge.
- Economy management.
- Tactical awareness.

### Current and potential ability

Use a 0–100 CA and PA system.

Ensure realistic rating distributions.

Players rated 90–100 should be extremely rare, representing exceptional or generational talent.

Avoid rating inflation over long careers.

Player development must be influenced by:

- Age.
- Potential.
- Coaching.
- Training.
- Playing time.
- Competition level.
- Personality.
- Work ethic.
- Motivation.
- Experience.
- Facilities.
- Team environment.
- Form.
- Adaptability.

Implement growth, stagnation, regression, retirement and career transitions.

Potential should not guarantee that a player reaches their maximum ability.

---

## 11. Player specialties and proficiencies

Players must have individual identities beyond overall ratings.

Implement:

- Primary position.
- Secondary positions.
- Position proficiency ratings.
- Class proficiency ratings.
- Individual hero proficiency.
- Individual agent proficiency.
- Weapon proficiency.
- Map proficiency.
- Playstyle preferences.
- Tactical preferences.
- Player specialties.
- Preferred teammates and team environments.

Players may have any number of specialties.

Their effectiveness in each specialty must depend on their attributes, experience and proficiency.

Allow unconventional combinations.

For example, a Bot player may excel at mages, a Top player may be an excellent shotcaller, or a defensive FPS player may also be an exceptional sniper.

Do not force every player in the same position to behave identically.

Implement role changes and retraining.

---

## 12. Cross-title player careers

Both esports titles must exist within the same universe.

A player may:

- Specialise exclusively in one title.
- Be competent in both titles.
- Be exceptionally talented in both titles.
- Transition from MOBA to FPS.
- Transition from FPS to MOBA.
- Compete in both titles where contracts and schedules permit.
- Retire from one title while continuing in the other.
- Become a coach or staff member after retirement.

Use shared transferable attributes alongside independent game-specific abilities and proficiencies.

Being an elite MOBA player should not automatically make someone an elite FPS player.

Organisations may operate teams in either title or both titles.

Maintain independent rosters, finances where appropriate, competition entries and staff responsibilities within the same organisation.

---

## 13. Personalities and behavioural simulation

Generate meaningful player and staff personalities.

Personalities should affect:

- Training habits.
- Development.
- Loyalty.
- Ambition.
- Contract negotiations.
- Transfer requests.
- Team chemistry.
- Communication.
- Leadership.
- Risk-taking.
- Adaptability.
- Pressure handling.
- Tactical decisions.
- Relationships.
- Responses to winning and losing.
- Responses to being benched.
- Career choices.

Create different behavioural tendencies rather than simply positive and negative personality labels.

Implement friendships, rivalries, mentorships, disagreements and evolving relationships where appropriate.

Avoid making random drama occur so frequently that it becomes frustrating.

---

## 14. Organisations and management

Create fictional esports organisations with:

- Names.
- Logos.
- Colours.
- Nationalities.
- Headquarters.
- Reputation.
- Financial resources.
- Ownership.
- Board members.
- Objectives.
- Fanbases.
- Facilities.
- Sponsors.
- Competitive histories.
- Recruitment philosophies.
- Development philosophies.

Organisations may operate:

- Senior professional teams.
- Reserve teams.
- Academy teams.
- Youth teams.
- Development teams.
- Teams in both esports titles.

Implement meaningful management systems covering:

- Squad selection.
- Starting lineups.
- Substitutions.
- Contracts.
- Salaries.
- Transfer fees.
- Free agency.
- Loans where appropriate.
- Buyouts.
- Scouting.
- Recruitment.
- Tryouts.
- Youth development.
- Staff hiring.
- Staff contracts.
- Training.
- Facilities.
- Finances.
- Sponsorships.
- Merchandise.
- Prize money.
- League revenue.
- Board expectations.
- Job security.
- Manager reputation.
- Job applications.
- Job offers.
- Career progression.
- Organisation expansion.
- Establishing or closing esports divisions.

Retain and improve existing management features from the previous application.

---

## 15. AI-controlled organisations and players

Every AI-controlled organisation must operate autonomously.

AI organisations should:

- Recruit players.
- Scout talent.
- Negotiate contracts.
- Sell and release players.
- Promote academy players.
- Hire and dismiss staff.
- Manage finances.
- Adjust training.
- Select lineups.
- Adapt tactics.
- Respond to game patches.
- Identify weaknesses.
- Rebuild ageing rosters.
- Pursue organisational objectives.

AI-controlled players should make decisions according to their personalities, ambitions, opportunities and circumstances.

Prevent AI organisations from:

- Accumulating excessive numbers of unused players.
- Ignoring critical roster positions.
- Repeatedly making financially irrational decisions.
- Signing players without a competitive purpose.
- Failing to replace retiring players.
- Allowing their entire roster to disappear.
- Becoming permanently dominant due to flawed AI behaviour.

AI management quality should vary based on staff attributes and organisational circumstances.

---

## 16. Simulation architecture

Performance is a major priority.

The game must simulate a worldwide ecosystem involving every country and territory across both esports titles.

Use a lightweight, efficient, ratings-driven simulation philosophy inspired by games such as ZenGM and Basketball GM.

However, outcomes must reflect actual esports-specific mechanics.

### Detailed match simulation

For watched matches, implement a continuous or sufficiently granular simulation that supports:

- Individual player movement.
- Decision-making.
- Combat.
- Ability usage.
- Positioning.
- Tactical behaviour.
- Objective interactions.
- Real-time statistics.
- Meaningful visualisation.

### Background simulation

For matches the user is not watching, use an optimised event-based or statistical simulation.

Avoid rendering graphics, unnecessary pathfinding and excessively detailed calculations for background matches.

The detailed and background simulation systems must share consistent underlying ratings, balance rules, gameplay concepts and statistical expectations.

Neither simulation mode should systematically favour particular teams, heroes, agents or strategies simply because of how the match is processed.

### MOBA phase ratings

Use meaningful composite ratings for phases such as:

- Laning.
- Early-game pressure.
- Jungle control.
- Mid-game rotations.
- Teamfighting.
- Objective control.
- Siege.
- Late-game macro.

### FPS phase ratings

Use meaningful composite ratings for phases such as:

- Opening engagements.
- Map control.
- Utility coordination.
- Site execution.
- Defensive holds.
- Trading.
- Retakes.
- Economy management.
- Clutch situations.

Player attributes, character selection, proficiency, team chemistry, tactics and opponent matchups should influence these composite ratings.

Do not rely solely on averaging player overall ratings.

### Simulation integrity

Match results, individual statistics, team statistics and visual events must agree.

Do not generate unrelated statistics after independently determining the result.

Use seeded randomness where appropriate.

Ensure that viewing, skipping or changing the playback speed of a match does not change its underlying outcome.

Test detailed and background simulation distributions against each other.

---

## 17. MOBA match engine visual redesign

Completely redesign the MOBA match viewer based on the reference images provided.

The visual direction is inspired by Teamfight Manager 2.

Implement an actual functional 2D pixel-art match engine, not a static image or predetermined animation.

The viewer must show the actual events and state of the simulation.

Include:

- Detailed pixel-art terrain.
- Original hero sprites.
- Original minion sprites.
- Neutral monster sprites.
- Turrets and structures.
- Hero movement.
- Movement animations.
- Attack animations.
- Ability animations.
- Projectiles.
- Damage numbers.
- Healing numbers.
- Health bars.
- Resource bars.
- Level indicators.
- Player names.
- Buffs and debuffs.
- Crowd control indicators.
- Death animations.
- Respawning.
- Objective timers.
- Minimap.
- Fog of war.
- Vision indicators.
- Item inventories.
- KDA.
- Gold.
- Experience.
- Creep score.
- Team statistics.
- Objective statistics.
- Kill feed.
- Match commentary.
- Tactical information.

Support the following camera modes:

- Full-map overview.
- Automatic action camera.
- Player-follow camera.
- Free camera.
- Zoomed-in teamfight camera.
- Objective-focused camera.
- Lane-focused camera.
- Fullscreen match view.
- Match view with detailed statistics panels.

The automatic camera should intelligently follow meaningful action.

Include playback controls:

- Pause.
- Resume.
- Multiple simulation speeds.
- Skip to important events.
- Skip to match result.
- Toggle UI panels.
- Toggle vision.
- Toggle player information.

The visual quality and information layout should closely follow the supplied reference images while using original assets.

---

## 18. FPS match engine visual redesign

Completely redesign the FPS match viewer using the provided FPS concept images.

The visual direction should resemble a tactical shooter interpreted through Teamfight Manager 2's pixel-art management presentation.

Do not implement a first-person playable shooter. This is a spectator-oriented management simulation.

Implement a functional top-down or suitable 2D tactical match engine.

Include:

- Detailed original pixel-art maps.
- Character sprites.
- Weapon sprites.
- Player movement.
- Aiming direction.
- Weapon firing.
- Bullet tracers.
- Reloading.
- Grenade and utility effects.
- Smoke.
- Flashes.
- Explosions.
- Gadgets.
- Drones.
- Cameras.
- Shields.
- Breaching.
- Destruction where supported by the simulation.
- Cover.
- Line-of-sight indicators.
- Vision cones.
- Fog of war.
- Objective sites.
- Planting and defusing animations.
- Health.
- Armour.
- Ammunition.
- Player names.
- Alive and eliminated indicators.
- Kill feed.
- Round timer.
- Round history.
- Team economy.
- Weapon loadouts.
- Agent abilities.
- Individual statistics.
- Minimap.

Implement camera modes for:

- Full-map tactical overview.
- Automatic action camera.
- Individual player tracking.
- Site executions.
- Retakes.
- Clutch situations.
- Free camera.
- Fullscreen viewing.
- Detailed statistics viewing.
- Team-specific vision.

Ensure that visual effects correspond to actual simulation events.

Do not display players shooting through solid walls unless the implemented weapon and surface mechanics permit penetration.

Do not show players reacting to information they could not reasonably possess under the game's visibility rules.

---

## 19. Tactical management

Create meaningful but accessible tactical management systems.

The user should be able to influence how their team plays without needing to micromanage every individual action.

### MOBA tactics

Include:

- Early-game aggression.
- Farming priorities.
- Lane pressure.
- Jungle priorities.
- Gank priorities.
- Roaming frequency.
- Objective priorities.
- Vision priorities.
- Teamfight preferences.
- Split-push preferences.
- Risk tolerance.
- Resource allocation.
- Draft preferences.
- Hero priorities.
- Play around specific players.

### FPS tactics

Include:

- Attacking aggression.
- Defensive aggression.
- Default setups.
- Site preferences.
- Rotation preferences.
- Utility usage.
- Economy management.
- Force-buy preferences.
- Entry priorities.
- Trading priorities.
- Lurking.
- Retake preferences.
- Defensive setups.
- Map preferences.
- Agent compositions.

Allow tactical presets and custom tactics.

AI coaches must also use and adapt these systems.

Tactical effectiveness should depend on the team's attributes, preparation, chemistry and opposition.

There must not be one universally dominant tactic.

---

## 20. Game patches and evolving metas

Both fictional esports titles should evolve throughout a career.

Implement fictional game developers that release patches.

Patches may include:

- Hero buffs.
- Hero nerfs.
- Agent buffs.
- Agent nerfs.
- Ability changes.
- Item changes.
- Rune changes.
- Emblem changes.
- Weapon changes.
- Equipment changes.
- Map changes.
- Objective changes.
- Economy changes.
- New heroes.
- New agents.
- New items.
- New weapons.
- New maps.
- Competitive rule changes.

Generate patch notes that explain actual mechanical changes.

Patches must modify the simulation rather than simply displaying fictional news articles.

Implement evolving metas influenced by:

- Character balance.
- Professional pick rates.
- Ban rates.
- Win rates.
- Composition synergy.
- Counter-strategies.
- Regional preferences.
- Player proficiency.
- Tactical innovation.

Do not automatically equate high win rates with overpowered characters without considering pick rates, player skill and matchup context.

Ensure procedural patches cannot easily break the game balance or create invalid content.

Version game data so historical statistics and retained match information remain interpretable after patches.

---

## 21. Complete UI redesign

Redesign the entire application's user interface based on the provided UI reference images.

Study every supplied reference image.

The images are the visual direction for the new application.

Do not simply recolour the previous UI.

Create a coherent professional sports management interface inspired by the information density and presentation quality of:

- Football Manager.
- Out of the Park Baseball.
- ZenGM.
- Teamfight Manager.
- Professional esports broadcast interfaces.
- Other relevant sports management games.

### Design principles

- Information-dense but readable.
- Modern professional appearance.
- Consistent design system.
- Responsive layouts.
- Efficient navigation.
- Minimal unnecessary empty space.
- Clear visual hierarchy.
- Sortable tables.
- Filterable lists.
- Searchable databases.
- Useful charts and graphs.
- Clear status indicators.
- Consistent typography.
- Consistent spacing.
- Consistent colours.
- Appropriate use of icons.
- High-quality team logos and character artwork.

Implement dark mode and light mode.

Support:

- Android phones.
- Foldable phones.
- Tablets.
- Portrait orientation.
- Landscape orientation.
- Different aspect ratios.
- Different screen sizes.

Do not hardcode layouts to one resolution.

### Navigation

Implement:

- Persistent or collapsible sidebar where appropriate.
- Back and forward navigation.
- Breadcrumbs.
- Global search.
- Quick navigation.
- Recently viewed pages.
- Bookmarks or favourites.
- Clear Continue button.
- Calendar access.
- Inbox access.
- Game-title switching.
- Organisation switching where appropriate.

Players, teams, competitions, countries, heroes, agents and other entities should be clickable wherever appropriate.

Avoid dead-end screens.

### Required screen coverage

Rebuild every relevant screen from the previous application, including:

- Main menu.
- Career creation.
- Save selection.
- World generation.
- Manager creation.
- Organisation selection.
- Dashboard.
- Inbox.
- News.
- Calendar.
- Squad.
- Lineups.
- Player profiles.
- Player comparisons.
- Staff profiles.
- Staff management.
- Training.
- Tactics.
- Scouting.
- Recruitment.
- Transfers.
- Contracts.
- Free agents.
- Shortlists.
- Finances.
- Sponsorships.
- Facilities.
- Board.
- Organisation profiles.
- Team profiles.
- Country profiles.
- National teams.
- League standings.
- Competition profiles.
- Tournament brackets.
- Qualification.
- Fixtures.
- Results.
- Match previews.
- Opposition scouting.
- Drafting.
- Agent selection.
- Map vetoes.
- Live matches.
- Match reports.
- Post-match analysis.
- Replays.
- Statistics.
- Rankings.
- Records.
- Awards.
- Hall of fame.
- Career history.
- Academy management.
- Amateur competitions.
- University competitions.
- Hero database.
- Agent database.
- Item database.
- Weapon database.
- Rune database.
- Emblem database.
- Map database.
- Game patch notes.
- Meta analysis.
- Social media.
- Job centre.
- Settings.
- Game editors.
- Save management.

Include all additional screens and conditional states discovered during the existing application audit.

Create reusable UI components rather than independently styling hundreds of screens.

Do not use the reference screenshots as static backgrounds to imitate functioning interfaces.

All buttons, tables, navigation elements and interactive components must be functional and connected to actual game data.

---

## 22. Statistical depth

Create extensive statistics for both titles.

### MOBA statistics

Track metrics such as:

- Kills.
- Deaths.
- Assists.
- KDA.
- Gold.
- Gold per minute.
- Experience.
- Creep score.
- Creep score per minute.
- Damage dealt.
- Damage taken.
- Damage mitigated.
- Healing.
- Shielding.
- Vision.
- Objective participation.
- Kill participation.
- First blood.
- Solo kills.
- Laning performance.
- Teamfight performance.
- Hero usage.
- Hero win rates.
- Position performance.

### FPS statistics

Track metrics such as:

- Kills.
- Deaths.
- Assists.
- K/D.
- Average damage per round.
- Headshot percentage.
- Accuracy.
- Opening kills.
- Opening deaths.
- Entry success.
- Trade kills.
- Utility damage.
- Utility effectiveness.
- Plants.
- Defuses.
- Clutch attempts.
- Clutch victories.
- Multi-kills.
- Round participation.
- Agent performance.
- Weapon performance.
- Map performance.
- Attacking performance.
- Defending performance.

Include season, career, competition, organisation and international statistics.

Provide sortable leaderboards and historical comparisons.

Ensure all aggregate statistics reconcile with the underlying match statistics.

---

## 23. Historical data and long-term careers

The game must support careers lasting decades or centuries without significant deterioration in performance.

Permanently retain:

- Player season statistics.
- Player career statistics.
- Staff career histories.
- Organisation histories.
- Competition winners.
- Historical standings.
- Awards.
- Records.
- Transfers.
- Career milestones.
- Historical rankings where appropriate.

Provide configurable retention policies for:

- Detailed box scores.
- Match event logs.
- Replay data.
- Old news.
- Other high-volume temporary data.

Do not permanently store unnecessary frame-by-frame match information.

Allow the user to clear historical detailed match data while preserving important career records.

Ensure save files remain manageable over long careers.

---

## 24. Calendar and scheduling

Use a coherent global calendar.

Simulate events chronologically.

Implement:

- Domestic seasons.
- International tournaments.
- Transfer windows.
- Registration deadlines.
- Training schedules.
- Academy competitions.
- University schedules.
- Amateur competitions.
- National team competitions.
- Offseasons.
- Game patch dates.
- Contract expiration dates.

Prevent impossible scheduling conflicts.

Handle players competing in multiple titles or representing national teams appropriately.

Support configurable competition schedules and season formats.

Allow users to simulate:

- One day.
- One week.
- One month.
- Until the next match.
- Until a selected date.
- Until an important event.
- Until the end of the season.

Background simulation must remain efficient.

---

## 25. Game modes

Include at minimum:

### Organisation manager

Manage a professional esports organisation in one or both titles.

### Single-team manager

Focus on a specific competitive team.

### Unemployed career

Start without a job and build a managerial career.

### Amateur career

Start at the bottom of the competitive ecosystem and progress towards professional esports.

### Academy manager

Develop young talent and progress into senior management.

### National team manager

Manage national representative teams.

### Spectator mode

Observe the entire esports universe without controlling an organisation.

### Sandbox mode

Allow extensive editing, experimentation and control over the simulated universe.

Retain additional useful game modes from the previous application.

---

## 26. Editors and customisation

Implement comprehensive in-game editors.

Allow editing of:

- Players.
- Staff.
- Organisations.
- Teams.
- Competitions.
- Countries.
- League formats.
- Financial settings.
- Player attributes.
- Player potential.
- Heroes.
- Agents.
- Abilities.
- Items.
- Weapons.
- Runes.
- Emblems.
- Maps.
- Neutral objectives.
- Game rules.
- Patch settings.
- World-generation settings.

Support importing and exporting appropriate data formats.

Validate edited data to prevent crashes and invalid simulation states.

Make the game data-driven so future content can be added without rewriting the core application.

---

## 27. Artwork and visual assets

Create a consistent original visual identity.

Generate or create original assets for:

- Team logos.
- Organisation logos.
- Player portraits.
- Staff portraits.
- Hero portraits.
- Hero sprites.
- Agent portraits.
- Agent sprites.
- Ability icons.
- Item icons.
- Weapon icons.
- Equipment icons.
- Rune icons.
- Emblem icons.
- Map tiles.
- Terrain.
- Structures.
- Neutral monsters.
- Trophies.
- Competition logos.
- UI icons.

Use procedural generation and reusable asset systems where appropriate.

Do not require external AI image generation during normal career generation.

The application must remain fully playable offline.

Avoid using copyrighted artwork extracted from unrelated commercial games.

If an image-generation capability is unavailable during development, create original pixel-art or vector assets programmatically and maintain an asset manifest for later visual improvements.

Do not silently leave missing assets or broken image references.

---

## 28. Technical architecture and performance

The application must prioritise:

1. Stability.
2. Simulation speed.
3. Long-term scalability.
4. Data integrity.
5. Gameplay depth.
6. UI responsiveness.
7. Visual quality.

Use appropriate:

- Database indexing.
- Efficient queries.
- Batch processing.
- Lazy loading.
- Virtualised lists.
- Caching.
- Background workers.
- Thread management.
- Memory management.
- Asset atlases.
- Efficient rendering.
- Save compression where appropriate.
- Incremental save operations.
- Database migrations.

Avoid loading the entire simulated world into memory unnecessarily.

Do not instantiate detailed match-engine entities for every background match.

Support multiple simulation-detail levels.

All countries must remain simulated, but background competitions may use more efficient statistical processing.

Benchmark:

- World-generation time.
- Daily simulation time.
- Monthly simulation time.
- Full-season simulation time.
- Save time.
- Load time.
- Save-file size.
- Memory usage.
- UI responsiveness.
- Match-engine frame rate.

Optimise based on measured results rather than assumptions.

The game must be designed for Android mobile hardware, not only powerful desktop development environments.

---

## 29. Save systems and reliability

Implement:

- Multiple career saves.
- Manual saves.
- Autosaves.
- Rotating backups.
- Save recovery.
- Save import.
- Save export.
- Save metadata.
- Save versioning.
- Database migrations.
- Corruption detection.
- Safe transactional writes.

Ensure the application can recover gracefully from interruptions, crashes and unexpected closures.

Do not overwrite a valid save with a partially written or corrupted save.

Maintain compatibility between future versions of V3 wherever reasonably possible.

Compatibility with previous seven-title application saves is not mandatory, because this is a substantially different universe and application.

---

## 30. Testing requirements

Create automated tests covering:

- World generation.
- Country and territory coverage.
- Player generation.
- Team generation.
- Competition generation.
- Scheduling.
- Qualification.
- Promotion and relegation.
- Player development.
- Retirement.
- Contracts.
- Transfers.
- AI roster management.
- Financial systems.
- MOBA gameplay mechanics.
- FPS gameplay mechanics.
- Ability interactions.
- Match simulation.
- Statistical consistency.
- Save and load.
- Database migrations.
- UI navigation.
- Long-term simulation.

Run extended simulation tests covering multiple decades.

Identify:

- Rating inflation.
- Player population problems.
- Financial collapse.
- Missing teams.
- Invalid competition structures.
- Broken schedules.
- Impossible statistics.
- Unbalanced gameplay.
- Excessive memory consumption.
- Save-file growth.
- Simulation slowdowns.

Verify that both games can complete entire matches and seasons without requiring manual intervention.

Do not claim a feature is complete merely because its UI exists.

---

## 31. Development workflow

Work autonomously and make sensible design decisions.

I do not want to be asked to manually invent every hero, agent, weapon, organisation, competition or gameplay mechanic.

You are responsible for designing and implementing these systems.

However, document important design decisions so that I can review and change them later.

Create and maintain:

- `GAME_DESIGN.md`
- `MOBA_RULEBOOK.md`
- `FPS_RULEBOOK.md`
- `WORLD_GENERATION.md`
- `COMPETITION_SYSTEM.md`
- `SIMULATION_ARCHITECTURE.md`
- `DATABASE_SCHEMA.md`
- `UI_DESIGN_SYSTEM.md`
- `SCREEN_INVENTORY.md`
- `ASSET_MANIFEST.md`
- `TESTING.md`
- `PERFORMANCE_BENCHMARKS.md`
- `DEVELOPMENT_ROADMAP.md`
- `CHANGELOG.md`
- `KNOWN_ISSUES.md`
- `HANDOVER.md`
- `AGENTS.md`
- `CLAUDE.md`

The handover documentation must allow Codex and Claude Code to continue each other's work without repeatedly rediscovering the architecture.

After each significant development session, update:

- Completed work.
- Work in progress.
- Remaining tasks.
- Known bugs.
- Architectural decisions.
- Changed files.
- Test results.
- Recommended next steps.

Use meaningful Git commits.

Avoid unrelated changes and unnecessary rewrites.

---

## 32. Implementation phases

Do not attempt to implement everything in one uncontrolled development pass.

Use the following phased approach.

### Phase 1 — Audit and foundation

- Audit the previous application.
- Establish the new standalone project.
- Identify reusable systems.
- Remove seven-title dependencies.
- Design both fictional esports titles.
- Define their rules and terminology.
- Establish database architecture.
- Establish the development roadmap.

### Phase 2 — World and career simulation

- Implement global geographical coverage.
- Implement procedural players and staff.
- Implement procedural organisations.
- Implement domestic competition generation.
- Implement international competitions.
- Implement calendars.
- Implement AI management.
- Implement career progression.

### Phase 3 — Core gameplay mechanics

- Implement the MOBA gameplay systems.
- Implement the FPS gameplay systems.
- Create original heroes and agents.
- Create original abilities and equipment.
- Implement tactics and drafting.
- Implement gameplay balance.

### Phase 4 — Simulation engines

- Implement detailed match simulation.
- Implement optimised background simulation.
- Implement statistical tracking.
- Validate match results.
- Test gameplay balance.
- Benchmark simulation performance.

### Phase 5 — UI redesign

- Establish the shared design system.
- Implement responsive navigation.
- Rebuild all management screens.
- Connect screens to actual game data.
- Implement light and dark modes.
- Match the supplied reference images.

### Phase 6 — Visual match engines

- Implement the MOBA pixel-art viewer.
- Implement the FPS pixel-art viewer.
- Implement animations.
- Implement camera systems.
- Implement live statistics.
- Implement playback controls.
- Implement replay functionality.

### Phase 7 — Advanced systems

- Implement evolving metas.
- Implement procedural game patches.
- Implement advanced player personalities.
- Implement historical records.
- Implement editors.
- Implement additional career modes.
- Complete remaining management systems.

### Phase 8 — Testing and optimisation

- Conduct long-term simulations.
- Fix bugs.
- Optimise performance.
- Improve visual assets.
- Validate UI functionality.
- Test Android device compatibility.
- Produce a stable installable APK.

Maintain a working build throughout development wherever possible.

---

## 33. Final deliverables

The eventual deliverables must include:

- Complete source code.
- A functional standalone Android APK.
- Two fully fictional esports titles.
- Complete 6v6 MOBA gameplay mechanics.
- Complete 6v6 FPS gameplay mechanics.
- Functional visual match engines.
- Complete fictional global esports ecosystem.
- Procedural world generation.
- Fully functional management systems.
- Redesigned application UI.
- Original visual assets.
- Automated tests.
- Performance benchmarks.
- Complete development documentation.

Do not treat placeholder screens, hardcoded demonstration data, mock simulations or unfinished buttons as completed features.

Where something remains incomplete, clearly document it.

---

## 34. Immediate instructions

Begin by inspecting the existing application, source code and provided reference images.

Determine what can be reused and what must be rebuilt.

Invent original names for the two fictional esports titles.

Design their complete rules, mechanics, competitive identities and strategic systems.

Document those decisions and establish the new architecture.

Then begin implementing the new application immediately.

Do not stop after producing a proposal, design document or development plan. Continue into actual coding and testing.

Make autonomous decisions where reasonable.

Ask me questions only when a decision genuinely requires my input, when an essential resource is unavailable, or when proceeding would risk damaging existing work.

The ultimate goal is to create a deep, visually polished, highly replayable and scalable esports management simulation that combines the management depth of Football Manager, the simulation efficiency of ZenGM and the visual match presentation of Teamfight Manager 2, while establishing its own original identity.
