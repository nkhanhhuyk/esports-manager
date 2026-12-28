# Sundertide shop and Breachwire loadouts

[Match gallery](PREVIEW.md) · [Heroes](HEROES.md) · [Operatives](OPERATIVES.md) · [Shop and loadouts](LOADOUTS.md) · [Venues](VENUES.md)

Snapshot of the in-game definitions at `305c456`. Sample data comes from the `southbank` world with 360 fixtures per sport over two seasonal pools. Run ContentSurveyTest with `V3_SURVEY=360` to reproduce the counts. Numbers describe one simulation sample. Team strength, teammates, opponents and the choice of tactics affect every result.

[Items](#items) · [Sigils](#sigils) · [Spells](#spells) · [Creatures](#creatures) · [Firearms](#firearms) · [Grenades](#grenades) · [Shields](#shields) · [Armour](#armour) · [Gadgets](#gadgets)

Win rates for items, Sigils and Spells use the match result. Equipment uses the round result. Expensive purchases are more common on teams already winning.

## Items

Counts every purchase, including components and repeat purchases. The upgrade price deducts the consumed component. The sample included all 180 items.

| Item | Category | Total gold | Component | Listed effect | Count | Win rate |
| --- | --- | --- | --- | --- | --- | --- |
| Reef knife | Basic | 90 | — | +2 Attack | 1842 | 48.2% |
| Tinted prism | Basic | 95 | — | +2 Skill power | 1172 | 54.5% |
| Iron scale | Basic | 95 | — | +1 Armour | 5544 | 46.9% |
| Sun seed | Basic | 80 | — | +1 Healing and shielding | 1150 | 53.1% |
| Marsh talon | Basic | 90 | — | +3 Monster damage | 193 | 53.9% |
| Pilot light | Basic | 85 | — | +1 Sight radius | 861 | 51.8% |
| Stormlance | Physical | 360 | Reef knife | +7 Attack | 208 | 46.2% |
| Gale fang | Physical | 395 | Reef knife | +5 Attack and every third strike heals 9 | 124 | 44.4% |
| Crag hammer | Physical | 370 | Reef knife | +4 Attack and +8 siege power | 149 | 49.0% |
| Frost quill | Magic | 370 | Tinted prism | +8 Skill power | 287 | 55.4% |
| Moon orbit | Magic | 395 | Tinted prism | +5 Skill power and faster mana recovery | 163 | 51.5% |
| Witchlight | Magic | 365 | Tinted prism | +4 Skill power and +10 damage to impaired targets | 255 | 57.6% |
| Hull plate | Defence | 380 | Iron scale | +4 Armour | 125 | 48.8% |
| Mist mantle | Defence | 355 | Iron scale | +2 Armour and -4 skill damage taken | 3630 | 45.4% |
| Haven wall | Defence | 340 | Iron scale | +2 Armour and +3 against turrets | 385 | 50.9% |
| Rose of dawn | Aid | 360 | Sun seed | +9 Healing and shielding | 156 | 51.9% |
| Mercy chime | Aid | 345 | Sun seed | +5 Healing and shielding, +12 on low allies | 198 | 53.0% |
| Salt spring | Aid | 375 | Sun seed | +4 Healing and shielding, restore 4 HP every 3s | 415 | 53.7% |
| Wild cleaver | Jungle | 340 | Marsh talon | +10 Monster and Subjugate damage | 74 | 58.1% |
| Gilded tusk | Jungle | 350 | Marsh talon | +6 Monster damage and +45 per camp | 50 | 52.0% |
| Glass compass | Vision | 350 | Pilot light | +2 Sight radius | 268 | 48.5% |
| Dawn beacon | Vision | 385 | Pilot light | +1 Sight radius and faster roaming | 296 | 55.4% |
| Coral pin | Basic | 60 | — | +1 attack | 993 | 49.0% |
| Iris chip | Basic | 65 | — | +1 skill power | 542 | 56.1% |
| Deep stud | Basic | 70 | — | +1 armour | 876 | 49.4% |
| Flint thread | Basic | 75 | — | +1 aid | 66 | 48.5% |
| Black bone | Basic | 80 | — | +1 monster damage | 76 | 52.6% |
| Storm wick | Basic | 85 | — | +1 sight | 178 | 51.1% |
| Iron pin | Basic | 70 | — | +1 attack | 2474 | 49.6% |
| Ash chip | Basic | 75 | — | +1 skill power | 871 | 53.7% |
| Tide stud | Basic | 80 | — | +1 armour | 2404 | 48.6% |
| Grey thread | Basic | 85 | — | +1 aid | 512 | 52.0% |
| Gold bone | Basic | 90 | — | +1 monster damage | 231 | 48.9% |
| Sun wick | Basic | 95 | — | +1 sight | 542 | 51.8% |
| Moon pin | Basic | 80 | — | +2 attack | 2312 | 48.1% |
| Glass chip | Basic | 85 | — | +2 skill power | 810 | 54.2% |
| Emerald stud | Basic | 90 | — | +2 armour | 1770 | 48.0% |
| Frost thread | Basic | 95 | — | +2 aid | 569 | 48.3% |
| Moss bone | Basic | 100 | — | +2 monster damage | 220 | 46.8% |
| Opal wick | Basic | 105 | — | +2 sight | 682 | 53.4% |
| Coral blade | Intermediate | 146 | Reef knife | +2 attack | 1361 | 48.7% |
| Coral rod | Intermediate | 154 | Tinted prism | +2 skill power | 467 | 53.3% |
| Iris plate | Intermediate | 162 | Iron scale | +2 armour | 1404 | 49.4% |
| Iris leaf | Intermediate | 170 | Sun seed | +2 aid | 381 | 53.0% |
| Deep claw | Intermediate | 178 | Marsh talon | +2 monster damage | 69 | 50.7% |
| Deep mirror | Intermediate | 146 | Pilot light | +2 sight | 297 | 51.2% |
| Flint blade | Intermediate | 159 | Iron pin | +2 attack | 1200 | 50.4% |
| Flint rod | Intermediate | 167 | Ash chip | +2 skill power | 579 | 54.4% |
| Black plate | Intermediate | 175 | Tide stud | +2 armour | 1529 | 48.3% |
| Black leaf | Intermediate | 183 | Grey thread | +2 aid | 384 | 52.6% |
| Storm claw | Intermediate | 151 | Gold bone | +2 monster damage | 147 | 47.6% |
| Storm mirror | Intermediate | 159 | Sun wick | +2 sight | 339 | 50.1% |
| Iron blade | Intermediate | 172 | Moon pin | +2 attack | 1359 | 48.6% |
| Iron rod | Intermediate | 180 | Glass chip | +2 skill power | 468 | 56.8% |
| Ash plate | Intermediate | 188 | Emerald stud | +2 armour | 1219 | 47.6% |
| Ash leaf | Intermediate | 156 | Frost thread | +2 aid | 463 | 49.0% |
| Tide claw | Intermediate | 164 | Moss bone | +2 monster damage | 140 | 44.3% |
| Tide mirror | Intermediate | 172 | Opal wick | +2 sight | 386 | 53.1% |
| Grey blade | Intermediate | 185 | Coral pin | +3 attack | 993 | 49.0% |
| Grey rod | Intermediate | 193 | Iris chip | +3 skill power | 542 | 56.1% |
| Gold plate | Intermediate | 161 | Deep stud | +3 armour | 876 | 49.4% |
| Gold leaf | Intermediate | 169 | Flint thread | +3 aid | 66 | 48.5% |
| Sun claw | Intermediate | 177 | Black bone | +3 monster damage | 76 | 52.6% |
| Sun mirror | Intermediate | 185 | Storm wick | +3 sight | 178 | 51.1% |
| Moon blade | Intermediate | 198 | Iron pin | +3 attack | 1274 | 48.9% |
| Moon rod | Intermediate | 166 | Ash chip | +3 skill power | 292 | 52.4% |
| Glass plate | Intermediate | 174 | Tide stud | +3 armour | 875 | 49.1% |
| Glass leaf | Intermediate | 182 | Grey thread | +3 aid | 128 | 50.0% |
| Emerald claw | Intermediate | 190 | Gold bone | +3 monster damage | 84 | 51.2% |
| Emerald mirror | Intermediate | 198 | Sun wick | +3 sight | 203 | 54.7% |
| Frost blade | Intermediate | 171 | Moon pin | +3 attack | 953 | 47.5% |
| Frost rod | Intermediate | 179 | Glass chip | +3 skill power | 342 | 50.6% |
| Moss plate | Intermediate | 187 | Emerald stud | +3 armour | 551 | 48.8% |
| Moss leaf | Intermediate | 195 | Frost thread | +3 aid | 106 | 45.3% |
| Opal claw | Intermediate | 203 | Moss bone | +3 monster damage | 80 | 51.2% |
| Opal mirror | Intermediate | 171 | Opal wick | +3 sight | 296 | 53.7% |
| Coral spear | Physical | 275 | Coral blade | +4 attack | 239 | 41.4% |
| Iris spear | Physical | 289 | Flint blade | +5 attack | 276 | 49.6% |
| Deep spear | Physical | 303 | Iron blade | +6 attack | 274 | 48.2% |
| Flint spear | Physical | 317 | Grey blade | +4 attack | 254 | 50.4% |
| Black spear | Physical | 331 | Moon blade | +5 attack | 239 | 51.0% |
| Storm spear | Physical | 345 | Frost blade | +6 attack | 229 | 43.7% |
| Iron spear | Physical | 359 | Coral blade | +4 attack | 275 | 49.1% |
| Ash spear | Physical | 373 | Flint blade | +5 attack | 250 | 52.8% |
| Tide spear | Physical | 284 | Iron blade | +6 attack | 239 | 46.0% |
| Grey spear | Physical | 298 | Grey blade | +4 attack | 204 | 48.0% |
| Gold spear | Physical | 312 | Moon blade | +5 attack | 196 | 47.4% |
| Sun spear | Physical | 326 | Frost blade | +6 attack | 163 | 43.6% |
| Moon spear | Physical | 340 | Coral blade | +4 attack | 100 | 52.0% |
| Glass spear | Physical | 354 | Flint blade | +5 attack | 96 | 52.1% |
| Emerald spear | Physical | 368 | Iron blade | +6 attack | 94 | 44.7% |
| Coral stave | Magic | 275 | Coral rod | +5 skill power | 156 | 53.8% |
| Iris stave | Magic | 289 | Flint rod | +6 skill power | 119 | 47.1% |
| Deep stave | Magic | 303 | Iron rod | +7 skill power | 188 | 61.7% |
| Flint stave | Magic | 317 | Grey rod | +5 skill power | 199 | 51.8% |
| Black stave | Magic | 331 | Moon rod | +6 skill power | 207 | 53.1% |
| Storm stave | Magic | 345 | Frost rod | +7 skill power | 138 | 51.4% |
| Iron stave | Magic | 359 | Coral rod | +5 skill power | 214 | 49.1% |
| Ash stave | Magic | 373 | Flint rod | +6 skill power | 182 | 52.7% |
| Tide stave | Magic | 284 | Iron rod | +7 skill power | 185 | 50.3% |
| Grey stave | Magic | 298 | Grey rod | +5 skill power | 182 | 58.8% |
| Gold stave | Magic | 312 | Moon rod | +6 skill power | 85 | 50.6% |
| Sun stave | Magic | 326 | Frost rod | +7 skill power | 76 | 50.0% |
| Moon stave | Magic | 340 | Coral rod | +5 skill power | 97 | 61.9% |
| Glass stave | Magic | 354 | Flint rod | +6 skill power | 97 | 52.6% |
| Emerald stave | Magic | 368 | Iron rod | +7 skill power | 95 | 60.0% |
| Coral carapace | Defence | 275 | Iris plate | +2 armour | 168 | 54.2% |
| Iris carapace | Defence | 289 | Black plate | +3 armour | 138 | 46.4% |
| Deep carapace | Defence | 303 | Ash plate | +4 armour | 411 | 47.9% |
| Flint carapace | Defence | 317 | Gold plate | +2 armour | 210 | 45.2% |
| Black carapace | Defence | 331 | Glass plate | +3 armour | 223 | 45.7% |
| Storm carapace | Defence | 345 | Moss plate | +4 armour | 95 | 49.5% |
| Iron carapace | Defence | 359 | Iris plate | +2 armour | 234 | 49.6% |
| Ash carapace | Defence | 373 | Black plate | +3 armour | 282 | 47.5% |
| Tide carapace | Defence | 284 | Ash plate | +4 armour | 99 | 52.5% |
| Grey carapace | Defence | 298 | Gold plate | +2 armour | 262 | 48.1% |
| Gold carapace | Defence | 312 | Glass plate | +3 armour | 241 | 48.5% |
| Sun carapace | Defence | 326 | Moss plate | +4 armour | 107 | 54.2% |
| Moon carapace | Defence | 340 | Iris plate | +2 armour | 189 | 47.1% |
| Glass carapace | Defence | 354 | Black plate | +3 armour | 162 | 47.5% |
| Emerald carapace | Defence | 368 | Ash plate | +4 armour | 121 | 51.2% |
| Coral repeater | Tempo | 275 | Coral blade | +4 attack | 327 | 51.1% |
| Iris repeater | Tempo | 289 | Flint blade | +5 attack | 334 | 49.1% |
| Deep repeater | Tempo | 303 | Iron blade | +6 attack | 326 | 47.2% |
| Flint repeater | Tempo | 317 | Grey blade | +4 attack | 282 | 48.9% |
| Black repeater | Tempo | 331 | Moon blade | +5 attack | 295 | 46.1% |
| Storm repeater | Tempo | 345 | Frost blade | +6 attack | 290 | 51.7% |
| Iron repeater | Tempo | 359 | Coral blade | +4 attack | 238 | 51.7% |
| Ash repeater | Tempo | 373 | Flint blade | +5 attack | 244 | 50.0% |
| Tide repeater | Tempo | 284 | Iron blade | +6 attack | 240 | 51.2% |
| Grey repeater | Tempo | 298 | Grey blade | +4 attack | 253 | 48.6% |
| Gold repeater | Tempo | 312 | Moon blade | +5 attack | 196 | 55.6% |
| Sun repeater | Tempo | 326 | Frost blade | +6 attack | 271 | 48.7% |
| Coral gauntlet | Hybrid | 275 | Coral blade | +4 attack | 138 | 48.6% |
| Iris gauntlet | Hybrid | 289 | Flint rod | +6 skill power | 81 | 64.2% |
| Deep gauntlet | Hybrid | 303 | Iron blade | +6 attack | 135 | 53.3% |
| Flint gauntlet | Hybrid | 317 | Grey rod | +5 skill power | 125 | 61.6% |
| Black gauntlet | Hybrid | 331 | Moon blade | +5 attack | 170 | 45.9% |
| Storm gauntlet | Hybrid | 345 | Frost rod | +7 skill power | 106 | 46.2% |
| Iron gauntlet | Hybrid | 359 | Coral blade | +4 attack | 44 | 45.5% |
| Ash gauntlet | Hybrid | 373 | Flint rod | +6 skill power | 100 | 60.0% |
| Tide gauntlet | Hybrid | 284 | Iron blade | +6 attack | 51 | 52.9% |
| Grey gauntlet | Hybrid | 298 | Grey rod | +5 skill power | 36 | 47.2% |
| Gold gauntlet | Hybrid | 312 | Moon blade | +5 attack | 178 | 47.8% |
| Sun gauntlet | Hybrid | 326 | Frost rod | +7 skill power | 22 | 68.2% |
| Coral censer | Aid | 275 | Iris leaf | +5 aid | 233 | 51.1% |
| Iris censer | Aid | 289 | Black leaf | +6 aid | 212 | 53.3% |
| Deep censer | Aid | 303 | Ash leaf | +7 aid | 316 | 49.4% |
| Flint censer | Aid | 317 | Gold leaf | +5 aid | 66 | 48.5% |
| Black censer | Aid | 331 | Glass leaf | +6 aid | 128 | 50.0% |
| Storm censer | Aid | 345 | Moss leaf | +7 aid | 106 | 45.3% |
| Iron censer | Aid | 359 | Iris leaf | +5 aid | 148 | 56.1% |
| Ash censer | Aid | 373 | Black leaf | +6 aid | 172 | 51.7% |
| Tide censer | Aid | 284 | Ash leaf | +7 aid | 147 | 48.3% |
| Coral fang | Jungle | 275 | Deep claw | +6 monster damage | 69 | 50.7% |
| Iris fang | Jungle | 289 | Storm claw | +7 monster damage | 147 | 47.6% |
| Deep fang | Jungle | 303 | Tide claw | +8 monster damage | 140 | 44.3% |
| Flint fang | Jungle | 317 | Sun claw | +6 monster damage | 76 | 52.6% |
| Black fang | Jungle | 331 | Emerald claw | +7 monster damage | 84 | 51.2% |
| Storm fang | Jungle | 345 | Opal claw | +8 monster damage | 80 | 51.2% |
| Coral sextant | Vision | 275 | Deep mirror | +1 sight | 297 | 51.2% |
| Iris sextant | Vision | 289 | Storm mirror | +1 sight | 339 | 50.1% |
| Deep sextant | Vision | 303 | Tide mirror | +1 sight | 386 | 53.1% |
| Flint sextant | Vision | 317 | Sun mirror | +1 sight | 178 | 51.1% |
| Black sextant | Vision | 331 | Emerald mirror | +1 sight | 203 | 54.7% |
| Storm sextant | Vision | 345 | Opal mirror | +1 sight | 296 | 53.7% |
| Coral striders | Boots | 275 | Iris plate | +2 armour | 450 | 46.0% |
| Iris striders | Boots | 289 | Black plate | +3 armour | 612 | 49.7% |
| Deep striders | Boots | 303 | Ash plate | +4 armour | 588 | 45.7% |
| Flint striders | Boots | 317 | Gold plate | +2 armour | 404 | 52.5% |
| Black striders | Boots | 331 | Glass plate | +3 armour | 411 | 51.3% |
| Storm striders | Boots | 345 | Moss plate | +4 armour | 349 | 47.0% |
| Iron striders | Boots | 359 | Iris plate | +2 armour | 363 | 52.3% |
| Ash striders | Boots | 373 | Black plate | +3 armour | 335 | 47.8% |
| Coral tonic | Consumable | 65 | — | +2 attack | 4831 | 48.9% |
| Iris tonic | Consumable | 71 | — | +2 skill power | 4689 | 49.1% |
| Deep tonic | Consumable | 77 | — | +2 armour | 4517 | 49.6% |
| Flint tonic | Consumable | 83 | — | +2 aid | 4358 | 49.8% |
| Black tonic | Consumable | 89 | — | +2 monster damage | 907 | 50.4% |
| Storm tonic | Consumable | 95 | — | +2 sight | 5183 | 49.2% |

## Sigils

Counts each equipped Sigil at the end of a match.

| Sigil | Type | Effect | Count | Win rate |
| --- | --- | --- | --- | --- |
| Bloodwake | Keystone | Ferocity · Always · +2 attack | 260 | 46.2% |
| Laststand | Keystone | Ferocity · Below half HP · +3 attack | 255 | 46.7% |
| Pyre | Keystone | Ferocity · Level 5+ · +3 attack | 205 | 45.4% |
| Talon | Minor | Ferocity · Always · +1 attack | 353 | 40.5% |
| Soot | Minor | Ferocity · Always · +1 spell power | 385 | 46.2% |
| Shell | Minor | Ferocity · Always · +1 armour | 258 | 54.3% |
| Bark | Minor | Ferocity · Always · +1 aid | 288 | 44.8% |
| Prowl | Minor | Ferocity · Always · +1 jungle damage | 235 | 41.7% |
| Beacon | Minor | Ferocity · Always · +1 sight | 344 | 49.7% |
| Shatter | Minor | Ferocity · Always · +1 siege | 342 | 50.0% |
| Deadeye | Keystone | Precision · Always · +2 siege | 209 | 51.7% |
| Crosswind | Keystone | Precision · Below half HP · +3 siege | 263 | 53.6% |
| Zenith | Keystone | Precision · Level 5+ · +3 siege | 248 | 44.8% |
| Farshot | Minor | Precision · Always · +1 spell power | 384 | 51.6% |
| Rivet | Minor | Precision · Always · +1 armour | 244 | 52.9% |
| Bolt | Minor | Precision · Always · +1 aid | 293 | 51.2% |
| Reach | Minor | Precision · Always · +1 jungle damage | 199 | 48.2% |
| Lantern | Minor | Precision · Always · +1 sight | 453 | 49.9% |
| Fuse | Minor | Precision · Always · +1 siege | 330 | 49.4% |
| String | Minor | Precision · Always · +1 attack | 287 | 48.1% |
| Starlight | Keystone | Arcana · Always · +2 spell power | 227 | 46.3% |
| Eclipse | Keystone | Arcana · Below half HP · +3 spell power | 233 | 55.4% |
| Cascade | Keystone | Arcana · Level 5+ · +3 spell power | 260 | 48.5% |
| Orb | Minor | Arcana · Always · +1 armour | 253 | 49.4% |
| Glass | Minor | Arcana · Always · +1 aid | 303 | 50.2% |
| Quasar | Minor | Arcana · Always · +1 jungle damage | 288 | 48.3% |
| Comet | Minor | Arcana · Always · +1 sight | 295 | 55.3% |
| Frost | Minor | Arcana · Always · +1 siege | 262 | 50.0% |
| Flare | Minor | Arcana · Always · +1 attack | 302 | 52.6% |
| Ember | Minor | Arcana · Always · +1 spell power | 361 | 47.4% |
| Granite | Keystone | Resolve · Always · +2 armour | 188 | 55.9% |
| Lifeline | Keystone | Resolve · Below half HP · +3 armour | 165 | 60.0% |
| Citadel | Keystone | Resolve · Level 5+ · +3 armour | 129 | 49.6% |
| Ivy | Minor | Resolve · Always · +1 aid | 281 | 53.0% |
| Flint | Minor | Resolve · Always · +1 jungle damage | 227 | 46.3% |
| Slate | Minor | Resolve · Always · +1 sight | 256 | 51.2% |
| Graniteheart | Minor | Resolve · Always · +1 siege | 201 | 60.7% |
| Hedge | Minor | Resolve · Always · +1 attack | 205 | 54.6% |
| Rampart | Minor | Resolve · Always · +1 spell power | 224 | 48.2% |
| Iron | Minor | Resolve · Always · +1 armour | 290 | 55.9% |
| Hunter | Keystone | Instinct · Always · +2 jungle damage | 247 | 53.8% |
| Flight | Keystone | Instinct · Below half HP · +3 jungle damage | 211 | 47.4% |
| Apex | Keystone | Instinct · Level 5+ · +3 jungle damage | 262 | 48.5% |
| Tracks | Minor | Instinct · Always · +1 jungle damage | 343 | 52.2% |
| Moonrise | Minor | Instinct · Always · +1 sight | 402 | 54.7% |
| Fangs | Minor | Instinct · Always · +1 siege | 249 | 47.8% |
| Scale | Minor | Instinct · Always · +1 attack | 323 | 50.2% |
| Torrent | Minor | Instinct · Always · +1 spell power | 235 | 47.7% |
| Bounty | Minor | Instinct · Always · +1 armour | 310 | 52.6% |
| Sunrise | Minor | Instinct · Always · +1 aid | 313 | 48.9% |
| Chorus | Keystone | Harmony · Always · +2 aid | 322 | 50.3% |
| Shelter | Keystone | Harmony · Below half HP · +3 aid | 337 | 49.3% |
| Symphony | Keystone | Harmony · Level 5+ · +3 aid | 299 | 50.8% |
| Echo | Minor | Harmony · Always · +1 sight | 449 | 49.0% |
| Lyre | Minor | Harmony · Always · +1 siege | 310 | 55.5% |
| Refrain | Minor | Harmony · Always · +1 attack | 422 | 47.2% |
| Coda | Minor | Harmony · Always · +1 spell power | 324 | 47.5% |
| Verse | Minor | Harmony · Always · +1 armour | 289 | 57.1% |
| Unison | Minor | Harmony · Always · +1 aid | 356 | 46.1% |
| Chime | Minor | Harmony · Always · +1 jungle damage | 492 | 48.6% |

## Spells

Counts a player once per match for each Spell they cast at least once.

| Spell | Cooldown | Effect | Count | Win rate |
| --- | --- | --- | --- | --- |
| Subjugate | 8.0 s | Secure a neutral within 2 tiles. Clears advance its damage at 2 and 5. | 719 | 49.9% |
| Blink | 11.0 s | Escape up to 3 tiles toward base, including over terrain. | 808 | 47.8% |
| Surge | 12.0 s | Sprint through units for 2s. | 420 | 46.7% |
| Restore | 16.0 s | Heal yourself and a wounded ally within 5 tiles. | 590 | 52.9% |
| Aegis | 15.0 s | Absorb a burst for 3s. | 553 | 50.1% |
| Purify | 12.0 s | Break a bind or freeze. Resist control for 2s. | 421 | 48.2% |
| Execute | 13.0 s | Finish a wounded enemy within 3 tiles. Scales with missing HP. | 676 | 55.6% |
| Suppress | 13.0 s | Slow an enemy within 4 tiles and weaken attacks for 3s. | 588 | 51.7% |
| Warp | 24.0 s | Channel 1s from base to a friendly lane wave. Damage interrupts. | 273 | 46.2% |
| Overdrive | 14.0 s | Accelerate and empower basic attacks for 4s. | 582 | 46.6% |
| Petrify | 14.0 s | Bind nearby enemies for 0.75s. | 288 | 48.6% |
| Stasis | 19.0 s | Become invulnerable and unable to act for 1s. | 538 | 48.9% |
| Reveal | 13.0 s | Scout a 5-tile area for 4s, including through cover. | 294 | 50.3% |
| Fortify | 15.0 s | Halve incoming damage on a nearby threatened turret for 4s. | 571 | 51.8% |
| Dispel | 14.0 s | Strip an enemy shield, haste and temporary jungle buffs within 5 tiles. | 568 | 51.2% |
| Replenish | 13.0 s | Recover 65 mana when below 40. | 149 | 57.7% |

## Creatures

The map, camp, season and capture cycle determine the next spawn.

| Name | HP | Reward |
| --- | --- | --- |
| Emberback | 86 | +6 attack for 20s |
| Moonfin | 85 | Faster mana and skills for 20s |
| Silkmoth | 55 | Gold and recovery |
| Briarhog | 65 | Gold and recovery |
| Shellbrood | 105 | Permanent wave damage |
| Breakhorn | 155 | Structure damage for 20s |
| Leviathan | 215 | Empowered siege for 16s |
| Sunray | 115 | Permanent attack |
| Ironray | 125 | Permanent armour |
| Mistray | 110 | Team recovery and mana |
| Reefclaw | 72 | Gold and recovery |
| Copper toad | 73 | Recovery and mana |
| Lantern finch | 54 | Recovery and vision |
| Mist prowler | 79 | Recovery and gold |
| Dusk lynx | 66 | Recovery and gold |
| Pearl beetle | 69 | Protective shell |
| Ink eel | 61 | Recovery and mana |
| Slate yak | 81 | Protective shell |
| Cinder thorn | 98 | Attack and recovery |
| Cloud well | 91 | Mana flow and protective shell |
| Dawn gull | 82 | Reveal the river approach |
| Flash pike | 95 | Advance both lane fronts with a short surge |
| Plateback | 101 | Team shield |
| Mist runner | 90 | Gold for every teammate |
| Shard swarm | 113 | Empower waves and restore mana |
| Bell of frost | 121 | Slow the opposing team |
| Vortex ray | 159 | Damage and a scouting window |
| Winter crown | 248 | Wave power and team shields |

## Firearms

Counts one equipped model per player per round. Bursts, hit rolls, range, armour and cover change actual damage.

| Model | Type | Credits | Base damage | Reload | Recoil | Reserve | Count | Win rate |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Flick | PISTOL | 0 | 21 | 1.25 s | 1 | 15 | 1506 | 40.2% |
| Tap | PISTOL | 53 | 22 | 1.25 s | 2 | 20 | 1490 | 41.3% |
| Snap | PISTOL | 106 | 23 | 1.25 s | 1 | 25 | 1490 | 44.7% |
| Tiny | PISTOL | 159 | 21 | 1.0 s | 2 | 15 | 1517 | 38.2% |
| Fox | PISTOL | 212 | 22 | 1.25 s | 1 | 20 | 1577 | 42.9% |
| Plume | PISTOL | 265 | 23 | 1.25 s | 2 | 25 | 1503 | 40.6% |
| Lilt | PISTOL | 318 | 21 | 1.25 s | 1 | 15 | 1465 | 38.8% |
| Sleet | PISTOL | 371 | 22 | 1.0 s | 2 | 20 | 1476 | 41.6% |
| Jack | PISTOL | 424 | 23 | 1.25 s | 1 | 25 | 1517 | 41.7% |
| Dime | PISTOL | 477 | 21 | 1.25 s | 2 | 15 | 1448 | 39.6% |
| Tick | AUTO_PISTOL | 750 | 10 | 1.5 s | 3 | 36 | 1848 | 35.0% |
| Click | AUTO_PISTOL | 803 | 11 | 1.5 s | 4 | 48 | 1791 | 31.8% |
| Haze | AUTO_PISTOL | 856 | 12 | 1.5 s | 3 | 60 | 1714 | 34.0% |
| Trim | AUTO_PISTOL | 909 | 10 | 1.25 s | 4 | 36 | 1656 | 27.6% |
| Gale | SMG | 1150 | 11 | 1.5 s | 1 | 36 | 1886 | 33.2% |
| Vent | SMG | 1203 | 12 | 1.5 s | 2 | 48 | 1987 | 35.5% |
| Trace | SMG | 1256 | 13 | 1.5 s | 1 | 60 | 1898 | 35.3% |
| Purr | SMG | 1309 | 11 | 1.25 s | 2 | 36 | 1784 | 33.5% |
| Ripple | SMG | 1362 | 12 | 1.5 s | 1 | 48 | 1750 | 32.5% |
| Nook | SMG | 1415 | 13 | 1.5 s | 2 | 60 | 1645 | 34.6% |
| Bolt | SMG | 1468 | 11 | 1.5 s | 1 | 36 | 1694 | 31.5% |
| Dart | SMG | 1521 | 12 | 1.25 s | 2 | 48 | 1862 | 34.0% |
| Lure | SMG | 1574 | 13 | 1.5 s | 1 | 60 | 1906 | 33.7% |
| Spark | SMG | 1627 | 11 | 1.5 s | 2 | 36 | 1768 | 33.0% |
| Trestle | ASSAULT | 2350 | 17 | 1.75 s | 2 | 45 | 1309 | 65.3% |
| Vale | ASSAULT | 2403 | 18 | 1.75 s | 3 | 60 | 1308 | 68.2% |
| Wrath | ASSAULT | 2456 | 19 | 1.75 s | 2 | 75 | 1246 | 68.7% |
| Duke | ASSAULT | 2509 | 17 | 1.5 s | 3 | 45 | 1203 | 69.2% |
| Iris | ASSAULT | 2562 | 18 | 1.75 s | 2 | 60 | 1241 | 68.0% |
| Talon | ASSAULT | 2615 | 19 | 1.75 s | 3 | 75 | 1375 | 67.2% |
| Delta | ASSAULT | 2668 | 17 | 1.75 s | 2 | 45 | 1355 | 67.5% |
| Zenith | ASSAULT | 2721 | 18 | 1.5 s | 3 | 60 | 1276 | 68.3% |
| Brisk | ASSAULT | 2774 | 19 | 1.75 s | 2 | 75 | 1333 | 67.7% |
| Mire | ASSAULT | 2827 | 17 | 1.75 s | 3 | 45 | 1255 | 67.3% |
| Fork | ASSAULT | 2880 | 18 | 1.75 s | 2 | 60 | 1192 | 68.2% |
| Crest | ASSAULT | 2933 | 19 | 1.5 s | 3 | 75 | 1214 | 70.3% |
| Lance | BATTLE | 2700 | 19 | 1.75 s | 4 | 45 | 1411 | 68.7% |
| Reef | BATTLE | 2753 | 20 | 1.75 s | 5 | 60 | 1333 | 68.9% |
| Reeve | BATTLE | 2806 | 21 | 1.75 s | 4 | 75 | 1271 | 68.2% |
| North | BATTLE | 2859 | 19 | 1.5 s | 5 | 45 | 1318 | 65.6% |
| Jasper | BATTLE | 2912 | 20 | 1.75 s | 4 | 60 | 1205 | 69.5% |
| Ledger | DMR | 2560 | 84 | 2.25 s | 2 | 9 | 442 | 75.3% |
| Finch | DMR | 2613 | 85 | 2.25 s | 3 | 12 | 440 | 73.9% |
| Comet | DMR | 2666 | 86 | 2.25 s | 2 | 15 | 454 | 73.3% |
| Summit | DMR | 2719 | 84 | 2.0 s | 3 | 9 | 426 | 68.1% |
| Survey | SNIPER | 3150 | 107 | 2.25 s | 4 | 9 | 447 | 72.9% |
| Nightfall | SNIPER | 3203 | 108 | 2.25 s | 5 | 12 | 434 | 71.9% |
| Faraway | SNIPER | 3256 | 109 | 2.25 s | 4 | 15 | 439 | 71.8% |
| Glacier | SNIPER | 3309 | 107 | 2.0 s | 5 | 9 | 463 | 71.5% |
| Zenithal | SNIPER | 3362 | 108 | 2.25 s | 4 | 12 | 429 | 76.0% |
| Knell | SHOTGUN | 1320 | 16 | 1.5 s | 3 | 9 | 2434 | 48.9% |
| Clank | SHOTGUN | 1373 | 17 | 1.5 s | 4 | 12 | 2416 | 49.5% |
| Rumble | SHOTGUN | 1426 | 18 | 1.5 s | 3 | 15 | 2415 | 49.4% |
| Hammer | SHOTGUN | 1479 | 16 | 1.25 s | 4 | 9 | 2398 | 48.1% |
| Swell | SHOTGUN | 1532 | 17 | 1.5 s | 3 | 12 | 2438 | 48.5% |
| Blast | SHOTGUN | 1585 | 18 | 1.5 s | 4 | 15 | 2398 | 47.7% |
| Bulldog | LMG | 2490 | 18 | 1.75 s | 5 | 105 | 1255 | 66.1% |
| Rampart | LMG | 2543 | 19 | 1.75 s | 6 | 105 | 1245 | 68.6% |
| Crane | LMG | 2596 | 20 | 1.75 s | 5 | 105 | 1341 | 67.6% |
| Grind | LMG | 2649 | 18 | 1.5 s | 6 | 105 | 1307 | 68.3% |

## Grenades

Counts purchases, including grenades that went unused.

| Grenade | Credits | Action | Count | Win rate |
| --- | --- | --- | --- | --- |
| FRAGMENT | 260 | Blast with splash damage | 4055 | 50.8% |
| SMOKE | 160 | Block sight for both teams | 4538 | 48.9% |
| FLASH | 210 | Blind exposed opponents | 4514 | 49.1% |
| INCENDIARY | 290 | Burn a doorway for two seconds | 3675 | 49.2% |
| CONCUSSION | 195 | Slow movement, reaction and aim | 4963 | 47.5% |
| DECOY | 115 | Draw a rotation to the wrong pad | 4969 | 49.6% |
| EMP | 185 | Jam scanners and electronic kit | 4644 | 48.2% |
| SENSOR | 225 | Sweep nearby exposed positions | 4076 | 48.5% |
| BREACH | 215 | Break gate panels and shields within two tiles and strip plating | 4567 | 49.1% |
| FOAM | 145 | Trap movement inside the patch | 4618 | 48.7% |
| DISRUPTION | 120 | Mask the direction of return fire | 5558 | 48.2% |
| BARRIER | 270 | Throw a 32 HP barrier in front of an ally for 3 seconds | 3910 | 48.9% |

## Shields

A shield takes the grenade slot. A broken guard cannot refresh in the same round.

| Guard | Credits | Durability | Coverage | Count | Win rate |
| --- | --- | --- | --- | --- | --- |
| Palm | 205 | 10 | Light handheld · narrow front arc · no drag | 4068 | 48.4% |
| Ironwood | 600 | 31 | Heavy ballistic · wide front arc · sidearms only | 154 | 30.5% |
| Fanfold | 420 | 16 | Extendable · unfolds across the lane while stationary | 3103 | 50.8% |
| Tripod | 430 | 19 | Fixed tripod · stays at first contact and covers nearby allies | 3072 | 50.8% |
| Crystal | 315 | 14 | Transparent · track targets across a wider angle than Palm | 3375 | 51.0% |
| Breakwall | 700 | 34 | Reinforced wall · widest fixed panel · slow to carry | 2042 | 55.8% |

## Armour

Armour protection is tracked separately from carried and placed guards.

| Suit | Credits | Protection | Weight |
| --- | --- | --- | --- |
| Fleet | 295 | 11 | 0 |
| Cinder | 530 | 21 | 1 |
| Keep | 780 | 31 | 3 |
| Sieve | 645 | 18 | 1 |

## Gadgets

Counts one per equipped player per round. Modules in each family share a function.

| Gadget | Family | Credits | Strength | Effect | Count | Win rate |
| --- | --- | --- | --- | --- | --- | --- |
| Owl | Recon | 145 | 1 | Scan on first contact | 2543 | 48.5% |
| Beacon | Recon | 180 | 2 | Scan on first contact | 2311 | 49.9% |
| Dial | Recon | 215 | 3 | Scan on first contact | 2087 | 47.5% |
| Aether | Recon | 250 | 4 | Scan on first contact | 1895 | 50.5% |
| Chisel | Entry | 145 | 1 | Shred plating on impact | 2548 | 49.5% |
| Drill | Entry | 180 | 2 | Shred plating on impact | 2342 | 48.6% |
| Axe | Entry | 215 | 3 | Shred plating on impact | 2082 | 49.7% |
| Key | Entry | 250 | 4 | Shred plating on impact | 1956 | 49.5% |
| Web | Detection | 145 | 1 | Slow the first enemy to cross the line | 2554 | 47.8% |
| Thread | Detection | 180 | 2 | Slow the first enemy to cross the line | 2313 | 48.8% |
| Chime | Detection | 215 | 3 | Slow the first enemy to cross the line | 2112 | 49.1% |
| Coil | Detection | 250 | 4 | Slow the first enemy to cross the line | 1909 | 50.2% |
| Beam | Reinforcement | 145 | 1 | Reinforce armour at round start | 2520 | 48.5% |
| Mantle | Reinforcement | 180 | 2 | Reinforce armour at round start | 2320 | 49.7% |
| Anchor | Reinforcement | 215 | 3 | Reinforce armour at round start | 2088 | 50.0% |
| Brace | Reinforcement | 250 | 4 | Reinforce armour at round start | 1863 | 46.9% |
| Silence | Countermeasures | 145 | 1 | Disrupt attacker scans | 2549 | 48.6% |
| Mirage | Countermeasures | 180 | 2 | Disrupt attacker scans | 2309 | 49.3% |
| Static | Countermeasures | 215 | 3 | Disrupt attacker scans | 2105 | 47.2% |
| Fader | Countermeasures | 250 | 4 | Disrupt attacker scans | 1914 | 48.3% |
| Sling | Support | 145 | 1 | Faster reloads and more reserve | 2539 | 49.4% |
| Stock | Support | 180 | 2 | Faster reloads and more reserve | 2305 | 47.5% |
| Spring | Support | 215 | 3 | Faster reloads and more reserve | 2118 | 49.2% |
| Grip | Support | 250 | 4 | Faster reloads and more reserve | 1907 | 47.3% |

## Melee backups

Fin, Pike, Tine, Billhook. An Operative at contact distance can switch to their blade when the magazine is empty.
