# Esports Manager V3 — Initial Content and Gameplay Design Requirements

This is an extension of the previous Esports Manager V3 master development instructions.

The following requirements supersede any conflicting content quantities, terminology or gameplay content specifications from previous instructions.

You are responsible for designing, naming, balancing, creating and implementing the complete initial content for both fictional esports titles.

Do not simply create database entries containing names and descriptions. Every piece of content must have functional gameplay mechanics that interact with the simulation engines.

All content must be original and fictional. You may take inspiration from existing esports titles without directly copying their characters, artwork, maps, ability kits or branding.

## 1. Terminology

Use the following terminology consistently throughout the application, database, documentation and user interface:

- Runes are called Sigils.
- Summoner spells are simply called Spells.
- Shooter agents and operators are called Operatives.
- The MOBA Support character class is called Enchanter.
- Support remains a MOBA player position.
- The equivalent of Smite or Retribution is called Subjugate.

Do not use the term Battle Arts.

Invent original names for both fictional esports titles and any additional gameplay systems requiring unique terminology.

## 2. MOBA starting content

The fictional 6v6 MOBA must launch with:

- 120 heroes.
- 600 hero abilities.
- 180 items.
- 60 Sigils.
- 16 unique Spells.
- 28 neutral monster and objective types.
- 3 competitive maps.

### 2.1 Hero position distribution

Create 120 heroes with the following primary recommended position distribution:

- Top: 20.
- Jungle: 20.
- Mid: 20.
- Bot: 20.
- Support: 20.
- Roamer: 20.

These are recommended primary positions, not mandatory restrictions.

Heroes may be viable in multiple positions depending on their abilities, attributes, item builds, team composition, current meta and player proficiency.

Support and Roamer must have genuinely different responsibilities.

The entire game must be designed and balanced around six players per team.

### 2.2 Hero class distribution

Create the following primary class distribution:

- Tank: 18.
- Bruiser: 18.
- Fighter: 18.
- Mage: 20.
- Assassin: 16.
- Marksman: 16.
- Enchanter: 14.

Every hero must have one primary class and may optionally have a secondary class.

Every hero may have up to three specialties.

Do not unnecessarily restrict specialties to specific classes or positions.

Create a comprehensive specialty database supporting different combat styles, strategic purposes and player proficiencies.

### 2.3 Individual hero design

For every hero, create:

- Unique ID.
- Original name.
- Title or epithet.
- Lore.
- Visual identity.
- Portrait.
- Pixel-art sprite.
- Primary class.
- Optional secondary class.
- Recommended positions.
- Position suitability ratings.
- Up to three specialties.
- Base attributes.
- Attribute growth.
- Resource system.
- Attack type.
- Attack range.
- Movement speed.
- Strengths.
- Weaknesses.
- Power spikes.
- Scaling characteristics.
- Difficulty.
- Recommended item builds.
- Recommended Sigils.
- Recommended Spells.
- Synergies.
- Counter-matchups.
- AI behaviour.

Every hero must have five functional abilities:

1. Passive.
2. Skill 1.
3. Skill 2.
4. Skill 3.
5. Ultimate.

This produces 600 individual hero abilities.

Design genuinely different hero kits rather than repeatedly reusing identical abilities with different names and damage values.

Create a modular ability-effect system that supports reusable mechanics, conditional interactions and unique combinations.

The AI must understand when and how to use each ability.

### 2.4 Items

Create 180 items distributed as follows:

- Basic components: 24.
- Intermediate components: 36.
- Physical damage items: 18.
- Magical damage items: 18.
- Tank and defensive items: 18.
- Attack speed and critical items: 12.
- Hybrid and bruiser items: 12.
- Healing and utility items: 12.
- Jungle items: 8.
- Roaming and vision items: 8.
- Boots and movement items: 8.
- Consumables: 6.

For every item, define its name, icon, cost, attributes, build recipe, upgrade paths, restrictions, passive effects, active effects and strategic purpose.

Not every item requires an active or passive ability. Basic components may provide straightforward statistical improvements.

Implement functional item purchases, selling, inventory management, build paths, stacking rules and unique-effect restrictions.

AI players must select appropriate builds based on their hero, position, playstyle, opponents, team composition, gold and match circumstances.

Do not force every hero to use the same predefined item build in every match.

### 2.5 Sigils

Create 60 Sigils across six distinct paths.

Each path must contain:

- Three Keystone Sigils.
- Seven Minor Sigils.

This produces 18 Keystone Sigils and 42 Minor Sigils.

Suggested path identities:

- Ferocity: sustained combat.
- Precision: mechanical damage.
- Arcana: magical abilities.
- Resolve: defence and durability.
- Instinct: mobility and aggression.
- Harmony: utility and teamwork.

You may rename these paths if you create more suitable original names.

Design the complete Sigil selection system, including:

- Number of Sigils equipped.
- Primary and secondary paths.
- Selection restrictions.
- Synergies.
- Trigger conditions.
- Scaling.
- Cooldowns.
- Stacking rules.
- Interactions with heroes, abilities and items.

Every Sigil must have a functional effect on the simulation.

AI players and coaches must choose Sigil configurations according to their strategy and circumstances.

### 2.6 Spells

Create exactly 16 distinct universal Spells.

Each player may equip two Spells before a match, subject to appropriate competitive eligibility restrictions.

Spells are separate from a hero's five native abilities.

Implement the following 16 Spells:

1. **Subjugate:** Deals instant true damage to eligible neutral monsters and enables jungle-specific progression. This is the dedicated Jungler Spell and equivalent of Smite or Retribution.

2. **Blink:** Instantly teleports the caster a short distance, including across eligible terrain.

3. **Surge:** Temporarily increases movement speed and removes unit collision.

4. **Restore:** Immediately restores health to the caster and a nearby allied hero.

5. **Aegis:** Grants a temporary damage-absorbing shield to the caster.

6. **Purify:** Removes eligible crowd control effects and briefly grants crowd control resistance.

7. **Execute:** Deals damage to a targeted enemy hero based on their missing health.

8. **Suppress:** Temporarily reduces a targeted enemy hero's movement speed and outgoing damage.

9. **Warp:** Channels a long-distance teleport to an eligible allied structure or unit.

10. **Overdrive:** Temporarily increases attack speed and basic attack effectiveness.

11. **Petrify:** Briefly immobilises nearby enemy heroes.

12. **Stasis:** Makes the caster temporarily invulnerable while preventing movement, attacks and ability usage.

13. **Reveal:** Reveals a targeted area, including eligible hidden enemies, wards and traps, for a limited duration.

14. **Fortify:** Temporarily strengthens a targeted allied defensive structure.

15. **Dispel:** Removes eligible beneficial buffs and shields from a targeted enemy hero.

16. **Replenish:** Restores mana, energy or another applicable hero resource.

Do not create multiple versions of the same Spell simply to increase the content count.

Every Spell must have a distinct strategic purpose.

For every Spell, implement:

- Unique ID.
- Name.
- Icon.
- Description.
- Cooldown.
- Targeting rules.
- Casting conditions.
- Range.
- Duration.
- Scaling where appropriate.
- Effects.
- Eligibility restrictions.
- Counterplay.
- AI selection logic.
- AI usage logic.
- Visual effects.
- Statistical tracking.

Balance all Spells so that different heroes, positions, compositions and strategies favour different selections.

Prevent abusive interactions and universally dominant Spell combinations.

### 2.7 Subjugate mechanics

Subjugate must be a fully implemented jungle-specific Spell, not simply an ordinary damage ability renamed for Junglers.

Implement:

- Instant true damage against eligible neutral monsters.
- Damage scaling based on hero level or jungle progression.
- Jungle-specific progression based on clearing camps.
- Interactions with jungle items.
- Interactions with jungle experience and gold systems.
- Objective-securing mechanics.
- Appropriate targeting restrictions.
- Cooldown and charge mechanics where appropriate.
- Intelligent AI usage during contested objectives.

Create three progression stages:

- Subjugate I: basic neutral monster damage.
- Subjugate II: increased neutral monster damage and jungle benefits.
- Subjugate III: maximum objective-securing damage and an additional specialised effect.

These stages are upgrades of the same Spell and must not count as additional selectable Spells.

You may design specialised upgrade paths if they fit the game's overall jungle mechanics.

The Jungler should normally equip Subjugate in competitive matches.

Define rules for whether additional players may equip Subjugate and whether unconventional strategies involving multiple Junglers are permitted.

Do not make the team with the highest Subjugate damage automatically win every objective contest. Positioning, timing, awareness, crowd control, team coordination and player skill must also matter.

### 2.8 Neutral monsters and objectives

Create 28 neutral monster and objective types:

- Regular jungle monsters: 10.
- Enhanced buff monsters: 4.
- River creatures: 4.
- Minor contested objectives: 4.
- Major contested objectives: 4.
- Late-game epic bosses: 2.

For each neutral creature or objective, define:

- Original name.
- Visual identity.
- Spawn location.
- Spawn conditions.
- Initial spawn timing.
- Respawn rules.
- Health.
- Damage.
- Behaviour.
- Rewards.
- Gold.
- Experience.
- Temporary buffs.
- Permanent benefits where appropriate.
- Strategic importance.
- Scaling.
- Interactions with heroes, items, Sigils and Spells.

Not all neutral creatures and objectives need to appear simultaneously on every map.

Design coherent objective systems that encourage meaningful decisions, rotations, teamfights and trade-offs.

Avoid simply creating neutral bosses that all provide different numerical versions of the same reward.

### 2.9 MOBA maps

Create three original competitive maps.

All three maps must support the six primary player positions and the core rules of the MOBA.

Give each map its own:

- Name.
- Visual theme.
- Terrain.
- Lane layout.
- Jungle layout.
- River layout.
- Brush placement.
- Vision mechanics.
- Neutral monster locations.
- Objective placement.
- Rotation routes.
- Strategic identity.

Ensure all maps are balanced for competitive play.

Create proper map data that can be used by both the simulation and the pixel-art renderer.

Maps must not merely be decorative backgrounds.

## 3. FPS starting content

The fictional 6v6 tactical FPS must launch with:

- 72 Operatives.
- 288 Operative abilities.
- 60 firearms.
- 4 melee weapons.
- 12 unique universal grenade types.
- 6 shield types.
- 4 armour configurations.
- 24 universal tactical gadgets.
- 16 competitive maps.

### 3.1 Operative classes

Create 72 Operatives across six primary classes:

- Assault: 12.
- Recon: 12.
- Control: 12.
- Sentinel: 12.
- Breach: 12.
- Utility: 12.

These are character classes, not competitive player positions.

Design a separate six-position competitive player role system.

Operatives may have secondary class characteristics and up to three specialties.

Do not unnecessarily restrict Operatives to specific player positions.

### 3.2 Individual Operative design

Every Operative must have:

- Unique ID.
- Original name.
- Codename where appropriate.
- Lore.
- Visual identity.
- Portrait.
- Pixel-art sprite.
- Primary class.
- Optional secondary class.
- Up to three specialties.
- Recommended competitive roles.
- Strengths.
- Weaknesses.
- Difficulty.
- Tactical purpose.
- Recommended weapons.
- Recommended equipment.
- Synergies.
- Counter-matchups.
- AI behaviour.

Each Operative must have four functional abilities:

- Standard ability 1.
- Standard ability 2.
- Signature ability.
- Special ability.

This produces 288 individual Operative abilities.

You are responsible for designing how abilities are acquired, purchased, charged, replenished and restricted.

Abilities must complement tactical gunplay rather than completely replace it.

Create meaningful interactions between Operatives, weapons, equipment, gadgets, terrain and objectives.

Avoid making all Operatives within a class mechanically identical.

### 3.3 Firearms

Create 60 original firearms:

- Pistols: 10.
- Machine pistols: 4.
- Submachine guns: 10.
- Assault rifles: 12.
- Battle rifles: 5.
- Designated marksman rifles: 4.
- Sniper rifles: 5.
- Shotguns: 6.
- Light machine guns: 4.

Also create four original melee weapons.

For every firearm, implement appropriate fictional video game attributes, including:

- Name.
- Visual identity.
- Icon.
- Purchase price.
- Base damage.
- Damage falloff.
- Effective range.
- Fire rate.
- Firing modes.
- Magazine capacity.
- Reserve ammunition.
- Reload time.
- Recoil.
- Accuracy.
- Movement accuracy.
- Penetration.
- Handling.
- Movement penalties.
- Equipment compatibility.
- Strengths and weaknesses.
- Tactical purpose.

Create a meaningful round economy.

Weapons must occupy different price and performance niches.

AI players must purchase weapons according to their available economy, weapon proficiency, Operative, role, map, tactics and team strategy.

Do not make expensive weapons universally superior in every situation.

### 3.4 Universal grenades

Create exactly 12 distinct universal grenade types.

Do not create multiple fragmentation grenades, multiple smoke grenades or several variations of the same grenade merely to increase the content count.

Implement the following:

1. **Fragmentation Grenade:** Deals explosive damage within an area.

2. **Smoke Grenade:** Creates a temporary cloud that blocks visual information and line of sight.

3. **Flashbang:** Temporarily impairs enemy vision.

4. **Incendiary Grenade:** Creates a temporary damaging area of fire that discourages movement through the affected location.

5. **Concussion Grenade:** Temporarily impairs movement, accuracy and reaction speed.

6. **Decoy Grenade:** Produces misleading sounds or false information that can influence enemy decisions.

7. **EMP Grenade:** Temporarily disables eligible electronic gadgets and equipment.

8. **Sensor Grenade:** Detects enemy presence within a limited area according to the game's information and visibility rules.

9. **Breach Grenade:** Damages eligible destructible map surfaces according to the fictional game's destruction mechanics.

10. **Foam Grenade:** Creates a temporary movement-restricting area without dealing damage.

11. **Disruption Grenade:** Temporarily interferes with audio cues and directional sound information.

12. **Barrier Grenade:** Deploys a temporary destructible protective barrier.

These are universal equipment types and must be separate from Operative-exclusive abilities.

For each grenade, implement:

- Unique ID.
- Name.
- Icon.
- Visual effect.
- Purchase cost.
- Equipment slot requirements.
- Carrying limits.
- Deployment mechanics.
- Effect.
- Area of effect.
- Duration.
- Applicable damage or status effects.
- Terrain interactions.
- Counterplay.
- AI purchasing logic.
- AI usage logic.
- Statistical tracking.

Balance the grenades so each has a distinct strategic niche.

Prevent excessive grenade stacking and utility spam.

Design appropriate purchase restrictions, inventory limits and equipment trade-offs.

The AI must understand the effects of each grenade and use them according to its role, Operative, tactical responsibilities and match circumstances.

### 3.5 Shields

Create six distinct shield types:

- Light handheld shield.
- Heavy ballistic shield.
- Extendable shield.
- Deployable shield.
- Transparent tactical shield.
- Reinforced defensive barrier.

Invent original names for each shield.

Implement appropriate fictional gameplay mechanics covering protection, durability, mobility penalties, coverage, weapon compatibility, deployment rules and counterplay.

Shields must have meaningful disadvantages and must not provide unconditional invulnerability.

The Barrier Grenade must have different deployment rules, durability and strategic applications from dedicated shield equipment.

### 3.6 Armour

Create four armour configurations:

- Light armour.
- Standard armour.
- Heavy armour.
- Specialist armour.

Balance protection, movement, price and equipment compatibility.

Implement armour interactions with damage and other gameplay mechanics.

### 3.7 Universal tactical gadgets

Create 24 universal tactical gadgets:

- Reconnaissance and surveillance: 4.
- Breaching and destruction: 4.
- Traps and detection: 4.
- Defensive reinforcement: 4.
- Electronic countermeasures: 4.
- Support equipment: 4.

Universal gadgets must be distinct from Operative-exclusive abilities and universal grenades.

Design a balanced equipment selection system that prevents players from carrying excessive utility.

Every gadget must have a functional simulation effect and appropriate AI behaviour.

Avoid redundant equipment that performs exactly the same function as an existing grenade, gadget or Operative ability without meaningful differences in usage.

### 3.8 FPS maps

Create 16 original competitive maps:

- Industrial environments: 2.
- Urban environments: 2.
- Research facilities: 2.
- Desert environments: 2.
- Maritime environments: 2.
- Commercial or residential environments: 2.
- Remote facilities: 2.
- Underground environments: 2.

Invent original names and identities for all maps.

Each map must have meaningful differences in:

- Size.
- Layout.
- Objective locations.
- Navigation.
- Cover.
- Visibility.
- Engagement distances.
- Rotation routes.
- Verticality where appropriate.
- Destructible surfaces where appropriate.
- Defensive opportunities.
- Attacking opportunities.
- Strategic identity.

All maps must support 6v6 competitive gameplay.

Create an initial active professional map pool of eight maps.

The remaining eight maps must remain available for practice, alternative competitions and future competitive map rotations.

Implement map vetoes, map preferences, map proficiency and map-specific tactical preparation.

Map geometry, navigation, collision, visibility and objective data must correspond to the visual match engine.

## 4. Content identity across career saves

The initial heroes, Operatives, items, weapons, Sigils, Spells, grenades, shields, gadgets, maps and other gameplay content should form a consistent fictional game universe.

Do not randomly regenerate the entire character roster every time a career begins.

Instead, every new career should randomly generate:

- Players.
- Coaches.
- Staff.
- Organisations.
- Team rosters.
- Player proficiencies.
- Personalities.
- Competitive histories.
- Starting strategic preferences.

This allows the user to become familiar with the fictional esports titles while experiencing different competitive worlds in each save.

Future game patches and content releases may evolve differently between saves.

## 5. Future content releases

Implement a fictional developer update system that supports the introduction of:

- New heroes.
- New Operatives.
- New items.
- New weapons.
- New Sigils.
- New Spells.
- New grenades.
- New shields.
- New gadgets.
- New neutral objectives.
- New maps.

Create a configurable release schedule.

Allow the user to enable, disable or adjust future content generation.

Avoid uncontrolled content inflation during long careers.

New content must integrate with the existing mechanics, AI, balancing, visual assets and statistical systems.

Do not introduce new Spells or grenades merely as variations of existing ones. Any future additions must have genuinely distinct strategic purposes.

Implement buffs, nerfs, reworks and competitive map rotations.

Maintain historical game-data versions so previous match results remain valid.

## 6. Data-driven content architecture

All gameplay content must be data-driven.

Use reusable systems for:

- Ability effects.
- Damage.
- Healing.
- Shielding.
- Status effects.
- Targeting.
- Movement.
- Cooldowns.
- Resource costs.
- Buffs.
- Debuffs.
- Projectiles.
- Summoned entities.
- Deployable objects.
- Visibility.
- Audio information.
- Terrain interactions.
- Trigger conditions.
- Scaling.
- Equipment effects.
- Objective rewards.

Avoid creating hundreds of unrelated hardcoded implementations when reusable mechanics would be more appropriate.

However, support unique scripted behaviour where genuinely necessary.

Use stable IDs and versioned content definitions.

Validate every content entry automatically.

Do not allow missing references, invalid recipes, impossible targeting rules, broken abilities or undefined simulation effects.

## 7. AI understanding of content

Every piece of gameplay content must be understood by the AI.

The AI must be capable of:

- Selecting heroes and Operatives.
- Drafting and counterpicking.
- Building coherent team compositions.
- Selecting items.
- Selecting Sigils.
- Selecting Spells.
- Using Subjugate intelligently.
- Purchasing weapons.
- Purchasing equipment.
- Selecting grenades.
- Selecting shields.
- Selecting gadgets.
- Using abilities.
- Recognising threats.
- Understanding synergies.
- Understanding counters.
- Adapting to patches.
- Developing character proficiencies.
- Developing tactical preferences.

Different AI players should use the same content differently depending on their attributes, personalities, specialties and proficiencies.

Do not make every AI player follow identical predetermined behaviour.

## 8. Visual assets and UI integration

Create original visual assets for all content.

Follow the previously supplied UI and pixel-art match engine reference images.

Every hero and Operative must have a recognisable visual identity.

Where appropriate, create:

- Portraits.
- Idle animations.
- Movement animations.
- Attack animations.
- Ability animations.
- Death animations.
- Icons.
- Projectiles.
- Visual effects.
- Equipment sprites.

Every gameplay content entry must be accessible through the relevant in-game database or encyclopedia.

Include descriptions, statistics, mechanics, usage rates, win rates, patch histories, professional performance and player proficiencies where applicable.

Do not leave blank icons, broken images or generic placeholders in the completed game.

## 9. Balance and testing

Automatically test all content.

Run large-scale simulated matches to evaluate:

- Hero win rates.
- Operative win rates.
- Pick rates.
- Ban rates.
- Position viability.
- Class viability.
- Item usage.
- Sigil usage.
- Spell usage.
- Subjugate progression.
- Objective-securing effectiveness.
- Weapon usage.
- Grenade usage.
- Shield usage.
- Gadget usage.
- Composition synergy.
- Counter-matchups.
- Map balance.
- Attacking and defending balance.
- Match duration.
- Round duration.
- Economy balance.
- Objective importance.
- Strategic diversity.

Do not attempt to force every character to have exactly a 50% win rate.

Account for difficulty, player proficiency, team composition, matchup circumstances and competition level.

Ensure there are multiple viable playstyles and strategies.

Prevent obvious dominant combinations, infinite loops, invalid effects and abilities that break the simulation.

Test both the detailed visual simulation and the lightweight background simulation.

## 10. Final content requirements

MOBA:

- 120 heroes.
- 600 hero abilities.
- 180 items.
- 60 Sigils.
- 16 distinct Spells, including Subjugate.
- 28 neutral monster and objective types.
- 3 competitive maps.

FPS:

- 72 Operatives.
- 288 Operative abilities.
- 60 firearms.
- 4 melee weapons.
- 12 distinct universal grenades.
- 6 shield types.
- 4 armour configurations.
- 24 universal tactical gadgets.
- 16 competitive maps.

Total initial content entries across both titles: 1,493, including individual character abilities.

These are launch targets, not requirements to implement everything simultaneously before testing.

First establish the core gameplay systems and create a representative vertical slice of both games.

Verify that complete matches work correctly, including AI decisions, ability interactions, statistics and visual rendering.

Then expand the content systematically until all target quantities are reached.

Do not stop after writing design documents or generating content descriptions.

Implement the actual mechanics in the source code, connect them to both simulation engines, integrate them into the UI, create the visual assets and test their functionality.

Update the existing V3 development roadmap and handover documentation accordingly.

You have creative freedom over individual names, lore, numerical balancing, detailed mechanics and visual identities, provided that you respect these content quantities, the specified Spell and grenade functions, and the previously established V3 requirements.