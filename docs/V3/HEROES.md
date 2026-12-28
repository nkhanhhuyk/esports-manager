# Sundertide · 120 heroes

[Match gallery](PREVIEW.md) · [Heroes](HEROES.md) · [Operatives](OPERATIVES.md) · [Shop and loadouts](LOADOUTS.md) · [Venues](VENUES.md)

Snapshot of the in-game definitions at `305c456`. Sample data comes from the `southbank` world with 360 fixtures per sport over two seasonal pools. Run ContentSurveyTest with `V3_SURVEY=360` to reproduce the counts. Numbers describe one simulation sample. Team strength, teammates, opponents and the choice of tactics affect every result.

Each hero has a passive and four active slots. The last slot is the ultimate. The number after an effect is its base power. Actual health changes depend on level, equipment, protection and the specific effect. Roles show draft preferences. Picks count player appearances and win rate uses the final match result. Many characters share effect families.

[Top](#top) · [Jungle](#jungle) · [Mid](#mid) · [Bot](#bot) · [Support](#support) · [Roamer](#roamer)

## Top

| Character | Passive and specialty | Actions in slot order | Picks | Win rate |
| --- | --- | --- | --- | --- |
| **Brannoc**<br>Tank<br>Melee · 226 HP | Lifeline · heal on strikes while wounded<br><br>Breakwater · gain a shield on the ultimate | Anvil sweep · SLASH 32<br>Stone guard · SHIELD 38<br>Fault line · ROOT 21<br>Caldera · NOVA 52 | 35 | 57.1% |
| **Cairn**<br>Tank<br>Melee · 232 HP | Bastion · open with a barrier<br><br>Leech · recover health on a damaging ultimate | Forge fist · DASH 29<br>Molten edge · FLAME 28<br>Bastion · SHIELD 42<br>Earthsplit · SLASH 58 | 40 | 57.5% |
| **Thava**<br>Tank<br>Melee · 229 HP | Pursuit · extra damage against wounded targets<br><br>Spotter · an ultimate reveals the impact area | Pearl Wake · NOVA 26<br>Snow Rime · ICE 31<br>Mist Ward · SHIELD 36<br>Pine Briars · ROOT 55 | 35 | 48.6% |
| **Ruln**<br>Tank<br>Melee · 226 HP | Hearth · stronger ally aid<br><br>Undertow · the second skill slows a target | Pine Cleave · SLASH 32<br>Moon Ward · SHIELD 37<br>Rose Snare · HOOK 30<br>Star Wake · NOVA 61 | 36 | 47.2% |
| **Korven**<br>Tank<br>Melee · 232 HP | Torrent · mana on strikes<br><br>Piercer · opener strips shields | Star Ward · SHIELD 26<br>Rain Wake · NOVA 31<br>Tide Rime · ICE 36<br>Dune Cleave · SLASH 55 | 27 | 59.3% |
| **Yorre**<br>Tank<br>Melee · 229 HP | Anchor · resist basic attacks<br><br>Confluence · a third skill refunds mana | Dune Briars · ROOT 32<br>Copper Rime · ICE 37<br>Glass Wake · NOVA 30<br>Flint Snare · HOOK 61 | 38 | 50.0% |
| **Volka**<br>Tank<br>Melee · 226 HP | Swell · faster third attack<br><br>Riposte · basic attacks restore mana after a control effect | Flint Snare · HOOK 26<br>Kelp Briars · ROOT 31<br>Rust Wake · NOVA 36<br>Salt Cleave · SLASH 55 | 35 | 48.6% |
| **Maelo**<br>Tank<br>Melee · 232 HP | Fault · extra siege damage<br><br>Tailwind · a third skill grants a short sprint | Salt Wake · NOVA 32<br>Bronze Rime · ICE 37<br>Sun Ward · SHIELD 30<br>Coral Briars · ROOT 61 | 33 | 75.8% |
| **Grann**<br>Bruiser<br>Melee · 211 HP | Hunt · stronger neutral attacks<br><br>Breakwater · gain a shield on the ultimate | Coral Ward · SHIELD 26<br>Dawn Cleave · SLASH 31<br>Pearl Kindle · FLAME 36<br>Snow Vault · DASH 55 | 40 | 57.5% |
| **Orso**<br>Bruiser<br>Melee · 208 HP | Glimmer · longer sight<br><br>Leech · recover health on a damaging ultimate | Snow Kindle · FLAME 32<br>Mist Snare · HOOK 37<br>Pine Ward · SHIELD 30<br>Moon Wake · NOVA 61 | 30 | 43.3% |
| **Jarek**<br>Bruiser<br>Melee · 214 HP | Lifeline · heal on strikes while wounded<br><br>Spotter · an ultimate reveals the impact area | Moon Snare · HOOK 26<br>Rose Kindle · FLAME 31<br>Star Vault · DASH 36<br>Rain Cleave · SLASH 55 | 39 | 51.3% |
| **Teyr**<br>Bruiser<br>Melee · 211 HP | Bastion · open with a barrier<br><br>Undertow · the second skill slows a target | Rain Vault · DASH 32<br>Tide Wake · NOVA 37<br>Dune Kindle · FLAME 30<br>Copper Ward · SHIELD 61 | 36 | 55.6% |
| **Olven**<br>Bruiser<br>Melee · 208 HP | Pursuit · extra damage against wounded targets<br><br>Piercer · opener strips shields | Copper Snare · HOOK 26<br>Glass Kindle · FLAME 31<br>Flint Cleave · SLASH 36<br>Kelp Wake · NOVA 55 | 37 | 27.0% |
| **Croma**<br>Bruiser<br>Melee · 214 HP | Hearth · stronger ally aid<br><br>Confluence · a third skill refunds mana | Kelp Ward · SHIELD 32<br>Rust Cleave · SLASH 37<br>Salt Kindle · FLAME 30<br>Bronze Vault · DASH 61 | 25 | 40.0% |
| **Veldan**<br>Fighter<br>Melee · 195 HP | Torrent · mana on strikes<br><br>Riposte · basic attacks restore mana after a control effect | Bronze Snare · HOOK 26<br>Sun Kindle · FLAME 31<br>Coral Wake · NOVA 36<br>Dawn Briars · ROOT 55 | 35 | 48.6% |
| **Suro**<br>Fighter<br>Melee · 192 HP | Anchor · resist basic attacks<br><br>Tailwind · a third skill grants a short sprint | Dawn Snare · HOOK 32<br>Pearl Cleave · SLASH 37<br>Snow Vault · DASH 30<br>Mist Wake · NOVA 61 | 46 | 39.1% |
| **Karsa**<br>Fighter<br>Melee · 198 HP | Swell · faster third attack<br><br>Breakwater · gain a shield on the ultimate | Mist Cleave · SLASH 26<br>Pine Briars · ROOT 31<br>Moon Snare · HOOK 36<br>Rose Wake · NOVA 55 | 43 | 44.2% |
| **Glain**<br>Fighter<br>Melee · 195 HP | Fault · extra siege damage<br><br>Leech · recover health on a damaging ultimate | Rose Kindle · FLAME 32<br>Star Snare · HOOK 37<br>Rain Briars · ROOT 30<br>Tide Vault · DASH 61 | 47 | 53.2% |
| **Harkon**<br>Mage<br>Ranged · 161 HP | Hunt · stronger neutral attacks<br><br>Spotter · an ultimate reveals the impact area | Tide Briars · ROOT 26<br>Dune Kindle · FLAME 31<br>Copper Rime · ICE 36<br>Glass Circuit · ARC 55 | 28 | 64.3% |
| **Renna**<br>Assassin<br>Melee · 167 HP | Glimmer · longer sight<br><br>Undertow · the second skill slows a target | Glass Snare · HOOK 32<br>Flint Kindle · FLAME 37<br>Kelp Rime · ICE 30<br>Rust Circuit · ARC 61 | 35 | 37.1% |

## Jungle

| Character | Passive and specialty | Actions in slot order | Picks | Win rate |
| --- | --- | --- | --- | --- |
| **Vesper**<br>Assassin<br>Melee · 162 HP | Hearth · stronger ally aid<br><br>Confluence · a third skill refunds mana | Shadow step · DASH 25<br>Twin crescent · SLASH 35<br>Snare wire · HOOK 24<br>Nightfall · STORM 51 | 30 | 40.0% |
| **Syl**<br>Assassin<br>Melee · 168 HP | Torrent · mana on strikes<br><br>Riposte · basic attacks restore mana after a control effect | Briar · ROOT 25<br>Wild leap · DASH 29<br>Talon · SLASH 31<br>Thornfield · NOVA 51 | 28 | 39.3% |
| **Ziven**<br>Assassin<br>Melee · 165 HP | Anchor · resist basic attacks<br><br>Tailwind · a third skill grants a short sprint | Dune Snare · HOOK 29<br>Copper Kindle · FLAME 34<br>Glass Rime · ICE 27<br>Flint Circuit · ARC 58 | 45 | 42.2% |
| **Jael**<br>Assassin<br>Melee · 162 HP | Swell · faster third attack<br><br>Breakwater · gain a shield on the ultimate | Flint Snare · HOOK 35<br>Kelp Vault · DASH 28<br>Rust Cleave · SLASH 33<br>Salt Rime · ICE 52 | 30 | 43.3% |
| **Olen**<br>Bruiser<br>Melee · 215 HP | Fault · extra siege damage<br><br>Leech · recover health on a damaging ultimate | Salt Vault · DASH 29<br>Bronze Wake · NOVA 34<br>Sun Kindle · FLAME 27<br>Coral Ward · SHIELD 58 | 32 | 59.4% |
| **Myro**<br>Bruiser<br>Melee · 212 HP | Hunt · stronger neutral attacks<br><br>Spotter · an ultimate reveals the impact area | Coral Snare · HOOK 35<br>Dawn Kindle · FLAME 28<br>Pearl Wake · NOVA 33<br>Snow Cleave · SLASH 52 | 37 | 40.5% |
| **Keslin**<br>Bruiser<br>Melee · 209 HP | Glimmer · longer sight<br><br>Undertow · the second skill slows a target | Snow Cleave · SLASH 29<br>Mist Kindle · FLAME 34<br>Pine Vault · DASH 27<br>Moon Wake · NOVA 58 | 32 | 25.0% |
| **Arbor**<br>Bruiser<br>Melee · 215 HP | Lifeline · heal on strikes while wounded<br><br>Piercer · opener strips shields | Moon Kindle · FLAME 35<br>Rose Snare · HOOK 28<br>Star Ward · SHIELD 33<br>Rain Wake · NOVA 52 | 29 | 34.5% |
| **Hessa**<br>Fighter<br>Melee · 196 HP | Bastion · open with a barrier<br><br>Confluence · a third skill refunds mana | Rain Snare · HOOK 29<br>Tide Cleave · SLASH 34<br>Dune Vault · DASH 27<br>Copper Wake · NOVA 58 | 45 | 53.3% |
| **Savra**<br>Fighter<br>Melee · 193 HP | Pursuit · extra damage against wounded targets<br><br>Riposte · basic attacks restore mana after a control effect | Copper Briars · ROOT 35<br>Glass Cleave · SLASH 28<br>Flint Wake · NOVA 33<br>Kelp Snare · HOOK 52 | 33 | 57.6% |
| **Mirok**<br>Fighter<br>Melee · 199 HP | Hearth · stronger ally aid<br><br>Tailwind · a third skill grants a short sprint | Kelp Kindle · FLAME 29<br>Rust Snare · HOOK 34<br>Salt Briars · ROOT 27<br>Bronze Vault · DASH 58 | 41 | 61.0% |
| **Ilyr**<br>Fighter<br>Melee · 196 HP | Torrent · mana on strikes<br><br>Breakwater · gain a shield on the ultimate | Bronze Vault · DASH 35<br>Sun Snare · HOOK 28<br>Coral Cleave · SLASH 33<br>Dawn Briars · ROOT 52 | 42 | 57.1% |
| **Kenzo**<br>Fighter<br>Melee · 193 HP | Anchor · resist basic attacks<br><br>Leech · recover health on a damaging ultimate | Dawn Snare · HOOK 29<br>Pearl Kindle · FLAME 34<br>Snow Wake · NOVA 27<br>Mist Briars · ROOT 58 | 32 | 65.6% |
| **Tulan**<br>Assassin<br>Melee · 168 HP | Swell · faster third attack<br><br>Spotter · an ultimate reveals the impact area | Mist Snare · HOOK 35<br>Pine Vault · DASH 28<br>Moon Cleave · SLASH 33<br>Rose Rime · ICE 52 | 35 | 51.4% |
| **Pasha**<br>Assassin<br>Melee · 165 HP | Fault · extra siege damage<br><br>Undertow · the second skill slows a target | Rose Rime · ICE 29<br>Star Snare · HOOK 34<br>Rain Kindle · FLAME 27<br>Tide Cleave · SLASH 58 | 31 | 38.7% |
| **Noli**<br>Assassin<br>Melee · 162 HP | Hunt · stronger neutral attacks<br><br>Piercer · opener strips shields | Tide Snare · HOOK 35<br>Dune Circuit · ARC 28<br>Copper Cleave · SLASH 33<br>Glass Rime · ICE 52 | 32 | 46.9% |
| **Iven**<br>Assassin<br>Melee · 168 HP | Glimmer · longer sight<br><br>Confluence · a third skill refunds mana | Glass Cleave · SLASH 29<br>Flint Snare · HOOK 34<br>Kelp Vault · DASH 27<br>Rust Circuit · ARC 58 | 27 | 48.1% |
| **Koru**<br>Mage<br>Ranged · 165 HP | Lifeline · heal on strikes while wounded<br><br>Riposte · basic attacks restore mana after a control effect | Rust Rime · ICE 35<br>Salt Wake · NOVA 28<br>Bronze Briars · ROOT 33<br>Sun Tempest · STORM 52 | 51 | 56.9% |
| **Zala**<br>Tank<br>Melee · 227 HP | Bastion · open with a barrier<br><br>Tailwind · a third skill grants a short sprint | Sun Wake · NOVA 29<br>Coral Snare · HOOK 34<br>Dawn Cleave · SLASH 27<br>Pearl Ward · SHIELD 58 | 47 | 66.0% |
| **Tycho**<br>Fighter<br>Melee · 199 HP | Pursuit · extra damage against wounded targets<br><br>Breakwater · gain a shield on the ultimate | Pearl Snare · HOOK 35<br>Snow Kindle · FLAME 28<br>Mist Vault · DASH 33<br>Pine Briars · ROOT 52 | 41 | 53.7% |

## Mid

| Character | Passive and specialty | Actions in slot order | Picks | Win rate |
| --- | --- | --- | --- | --- |
| **Solvi**<br>Mage<br>Ranged · 163 HP | Swell · faster third attack<br><br>Spotter · an ultimate reveals the impact area | Glacier · ICE 30<br>Blue coil · ARC 26<br>Cold snap · ROOT 24<br>Whiteout · STORM 55 | 25 | 72.0% |
| **Pyra**<br>Mage<br>Ranged · 169 HP | Fault · extra siege damage<br><br>Undertow · the second skill slows a target | Comet · FLAME 30<br>Rift lance · ARC 24<br>Ash bind · ROOT 24<br>Sunstorm · STORM 55 | 35 | 60.0% |
| **Alwen**<br>Mage<br>Ranged · 166 HP | Hunt · stronger neutral attacks<br><br>Piercer · opener strips shields | Coral Rime · ICE 32<br>Dawn Wake · NOVA 37<br>Pearl Kindle · FLAME 30<br>Snow Tempest · STORM 61 | 35 | 65.7% |
| **Orith**<br>Mage<br>Ranged · 163 HP | Glimmer · longer sight<br><br>Confluence · a third skill refunds mana | Snow Rime · ICE 26<br>Mist Tempest · STORM 31<br>Pine Kindle · FLAME 36<br>Moon Briars · ROOT 55 | 31 | 45.2% |
| **Vinta**<br>Mage<br>Ranged · 169 HP | Lifeline · heal on strikes while wounded<br><br>Riposte · basic attacks restore mana after a control effect | Moon Rime · ICE 32<br>Rose Circuit · ARC 37<br>Star Tempest · STORM 30<br>Rain Wake · NOVA 61 | 32 | 53.1% |
| **Kiri**<br>Mage<br>Ranged · 166 HP | Bastion · open with a barrier<br><br>Tailwind · a third skill grants a short sprint | Rain Wake · NOVA 26<br>Tide Briars · ROOT 31<br>Dune Tempest · STORM 36<br>Copper Circuit · ARC 55 | 37 | 59.5% |
| **Aksil**<br>Mage<br>Ranged · 163 HP | Pursuit · extra damage against wounded targets<br><br>Breakwater · gain a shield on the ultimate | Copper Circuit · ARC 32<br>Glass Briars · ROOT 37<br>Flint Kindle · FLAME 30<br>Kelp Wake · NOVA 61 | 28 | 46.4% |
| **Veila**<br>Mage<br>Ranged · 169 HP | Hearth · stronger ally aid<br><br>Leech · recover health on a damaging ultimate | Kelp Wake · NOVA 26<br>Rust Kindle · FLAME 31<br>Salt Tempest · STORM 36<br>Bronze Briars · ROOT 55 | 30 | 56.7% |
| **Nores**<br>Mage<br>Ranged · 166 HP | Torrent · mana on strikes<br><br>Spotter · an ultimate reveals the impact area | Bronze Tempest · STORM 32<br>Sun Kindle · FLAME 37<br>Coral Briars · ROOT 30<br>Dawn Circuit · ARC 61 | 32 | 50.0% |
| **Echoa**<br>Mage<br>Ranged · 163 HP | Anchor · resist basic attacks<br><br>Undertow · the second skill slows a target | Dawn Circuit · ARC 26<br>Pearl Tempest · STORM 31<br>Snow Wake · NOVA 36<br>Mist Briars · ROOT 55 | 30 | 46.7% |
| **Fynn**<br>Mage<br>Ranged · 169 HP | Swell · faster third attack<br><br>Piercer · opener strips shields | Mist Briars · ROOT 32<br>Pine Tempest · STORM 37<br>Moon Circuit · ARC 30<br>Rose Kindle · FLAME 61 | 43 | 67.4% |
| **Zuri**<br>Mage<br>Ranged · 166 HP | Fault · extra siege damage<br><br>Confluence · a third skill refunds mana | Rose Circuit · ARC 26<br>Star Briars · ROOT 31<br>Rain Kindle · FLAME 36<br>Tide Wake · NOVA 55 | 32 | 37.5% |
| **Taren**<br>Mage<br>Ranged · 163 HP | Hunt · stronger neutral attacks<br><br>Riposte · basic attacks restore mana after a control effect | Tide Wake · NOVA 32<br>Dune Kindle · FLAME 37<br>Copper Tempest · STORM 30<br>Glass Briars · ROOT 61 | 27 | 44.4% |
| **Idra**<br>Mage<br>Ranged · 169 HP | Glimmer · longer sight<br><br>Tailwind · a third skill grants a short sprint | Glass Kindle · FLAME 26<br>Flint Briars · ROOT 31<br>Kelp Circuit · ARC 36<br>Rust Wake · NOVA 55 | 31 | 67.7% |
| **Pella**<br>Mage<br>Ranged · 166 HP | Lifeline · heal on strikes while wounded<br><br>Breakwater · gain a shield on the ultimate | Rust Circuit · ARC 32<br>Salt Tempest · STORM 37<br>Bronze Wake · NOVA 30<br>Sun Briars · ROOT 61 | 34 | 73.5% |
| **Kelm**<br>Assassin<br>Melee · 163 HP | Bastion · open with a barrier<br><br>Leech · recover health on a damaging ultimate | Sun Circuit · ARC 26<br>Coral Vault · DASH 31<br>Dawn Cleave · SLASH 36<br>Pearl Kindle · FLAME 55 | 43 | 30.2% |
| **Nira**<br>Assassin<br>Melee · 169 HP | Pursuit · extra damage against wounded targets<br><br>Spotter · an ultimate reveals the impact area | Pearl Vault · DASH 32<br>Snow Rime · ICE 37<br>Mist Kindle · FLAME 30<br>Pine Cleave · SLASH 61 | 46 | 28.3% |
| **Ilai**<br>Assassin<br>Melee · 166 HP | Hearth · stronger ally aid<br><br>Undertow · the second skill slows a target | Pine Kindle · FLAME 26<br>Moon Cleave · SLASH 31<br>Rose Circuit · ARC 36<br>Star Rime · ICE 55 | 46 | 26.1% |
| **Rimna**<br>Fighter<br>Melee · 194 HP | Torrent · mana on strikes<br><br>Piercer · opener strips shields | Star Vault · DASH 32<br>Rain Wake · NOVA 37<br>Tide Cleave · SLASH 30<br>Dune Kindle · FLAME 61 | 56 | 39.3% |
| **Selin**<br>Fighter<br>Melee · 200 HP | Anchor · resist basic attacks<br><br>Confluence · a third skill refunds mana | Dune Cleave · SLASH 26<br>Copper Briars · ROOT 31<br>Glass Kindle · FLAME 36<br>Flint Wake · NOVA 55 | 47 | 55.3% |

## Bot

| Character | Passive and specialty | Actions in slot order | Picks | Win rate |
| --- | --- | --- | --- | --- |
| **Larkin**<br>Marksman<br>Ranged · 164 HP | Glimmer · longer sight<br><br>Tailwind · a third skill grants a short sprint | Sunbolt · ARROW 32<br>Backdraft · FLAME 28<br>Tangle · ROOT 18<br>Sun shower · ARROW 68 | 31 | 48.4% |
| **Kest**<br>Marksman<br>Ranged · 161 HP | Lifeline · heal on strikes while wounded<br><br>Breakwater · gain a shield on the ultimate | Wind needle · ARROW 33<br>Ricochet · ARC 27<br>Cold string · ICE 23<br>Pierce · ARROW 68 | 28 | 42.9% |
| **Eloy**<br>Marksman<br>Ranged · 167 HP | Bastion · open with a barrier<br><br>Leech · recover health on a damaging ultimate | Rain Javelin · ARROW 35<br>Tide Circuit · ARC 28<br>Dune Rime · ICE 33<br>Copper Tempest · STORM 52 | 32 | 40.6% |
| **Xai**<br>Marksman<br>Ranged · 164 HP | Pursuit · extra damage against wounded targets<br><br>Spotter · an ultimate reveals the impact area | Copper Circuit · ARC 29<br>Glass Briars · ROOT 34<br>Flint Javelin · ARROW 27<br>Kelp Rime · ICE 58 | 35 | 57.1% |
| **Suri**<br>Marksman<br>Ranged · 161 HP | Hearth · stronger ally aid<br><br>Undertow · the second skill slows a target | Kelp Javelin · ARROW 35<br>Rust Tempest · STORM 28<br>Salt Rime · ICE 33<br>Bronze Briars · ROOT 52 | 44 | 50.0% |
| **Nyssa**<br>Marksman<br>Ranged · 167 HP | Torrent · mana on strikes<br><br>Piercer · opener strips shields | Bronze Briars · ROOT 29<br>Sun Circuit · ARC 34<br>Coral Tempest · STORM 27<br>Dawn Kindle · FLAME 58 | 27 | 59.3% |
| **Yven**<br>Marksman<br>Ranged · 164 HP | Anchor · resist basic attacks<br><br>Confluence · a third skill refunds mana | Dawn Briars · ROOT 35<br>Pearl Tempest · STORM 28<br>Snow Javelin · ARROW 33<br>Mist Rime · ICE 52 | 27 | 51.9% |
| **Lokki**<br>Marksman<br>Ranged · 161 HP | Swell · faster third attack<br><br>Riposte · basic attacks restore mana after a control effect | Mist Javelin · ARROW 29<br>Pine Circuit · ARC 34<br>Moon Rime · ICE 27<br>Rose Tempest · STORM 58 | 39 | 53.8% |
| **Ciren**<br>Marksman<br>Ranged · 167 HP | Fault · extra siege damage<br><br>Tailwind · a third skill grants a short sprint | Rose Circuit · ARC 35<br>Star Briars · ROOT 28<br>Rain Javelin · ARROW 33<br>Tide Rime · ICE 52 | 25 | 60.0% |
| **Faron**<br>Marksman<br>Ranged · 164 HP | Hunt · stronger neutral attacks<br><br>Breakwater · gain a shield on the ultimate | Tide Javelin · ARROW 29<br>Dune Tempest · STORM 34<br>Copper Rime · ICE 27<br>Glass Briars · ROOT 58 | 36 | 61.1% |
| **Hali**<br>Marksman<br>Ranged · 161 HP | Glimmer · longer sight<br><br>Leech · recover health on a damaging ultimate | Glass Briars · ROOT 35<br>Flint Circuit · ARC 28<br>Kelp Tempest · STORM 33<br>Rust Kindle · FLAME 52 | 31 | 35.5% |
| **Nerra**<br>Marksman<br>Ranged · 167 HP | Lifeline · heal on strikes while wounded<br><br>Spotter · an ultimate reveals the impact area | Rust Tempest · STORM 29<br>Salt Javelin · ARROW 34<br>Bronze Rime · ICE 27<br>Sun Kindle · FLAME 58 | 41 | 51.2% |
| **Petra**<br>Marksman<br>Ranged · 164 HP | Bastion · open with a barrier<br><br>Undertow · the second skill slows a target | Sun Rime · ICE 35<br>Coral Tempest · STORM 28<br>Dawn Kindle · FLAME 33<br>Pearl Briars · ROOT 52 | 23 | 65.2% |
| **Kessia**<br>Marksman<br>Ranged · 161 HP | Pursuit · extra damage against wounded targets<br><br>Piercer · opener strips shields | Pearl Circuit · ARC 29<br>Snow Briars · ROOT 34<br>Mist Javelin · ARROW 27<br>Pine Rime · ICE 58 | 37 | 56.8% |
| **Kaito**<br>Marksman<br>Ranged · 167 HP | Hearth · stronger ally aid<br><br>Confluence · a third skill refunds mana | Pine Tempest · STORM 35<br>Moon Javelin · ARROW 28<br>Rose Rime · ICE 33<br>Star Circuit · ARC 52 | 36 | 66.7% |
| **Rusa**<br>Marksman<br>Ranged · 164 HP | Torrent · mana on strikes<br><br>Riposte · basic attacks restore mana after a control effect | Star Briars · ROOT 29<br>Rain Circuit · ARC 34<br>Tide Tempest · STORM 27<br>Dune Kindle · FLAME 58 | 37 | 59.5% |
| **Soren**<br>Mage<br>Ranged · 161 HP | Anchor · resist basic attacks<br><br>Tailwind · a third skill grants a short sprint | Dune Circuit · ARC 35<br>Copper Wake · NOVA 28<br>Glass Rime · ICE 33<br>Flint Tempest · STORM 52 | 63 | 47.6% |
| **Ellin**<br>Fighter<br>Melee · 198 HP | Swell · faster third attack<br><br>Breakwater · gain a shield on the ultimate | Flint Wake · NOVA 29<br>Kelp Snare · HOOK 34<br>Rust Vault · DASH 27<br>Salt Briars · ROOT 58 | 40 | 35.0% |
| **Quorin**<br>Fighter<br>Melee · 195 HP | Fault · extra siege damage<br><br>Leech · recover health on a damaging ultimate | Salt Briars · ROOT 35<br>Bronze Vault · DASH 28<br>Sun Kindle · FLAME 33<br>Coral Cleave · SLASH 52 | 30 | 30.0% |
| **Somra**<br>Bruiser<br>Melee · 208 HP | Hunt · stronger neutral attacks<br><br>Spotter · an ultimate reveals the impact area | Coral Ward · SHIELD 29<br>Dawn Snare · HOOK 34<br>Pearl Vault · DASH 27<br>Snow Wake · NOVA 58 | 58 | 39.7% |

## Support

| Character | Passive and specialty | Actions in slot order | Picks | Win rate |
| --- | --- | --- | --- | --- |
| **Mirel**<br>Enchanter<br>Ranged · 165 HP | Pursuit · extra damage against wounded targets<br><br>Piercer · opener strips shields | Pearl veil · SHIELD 37<br>Reef bloom · HEAL 44<br>Undertow · HOOK 23<br>Harbour light · HEAL 56 | 43 | 55.8% |
| **Auri**<br>Enchanter<br>Ranged · 162 HP | Hearth · stronger ally aid<br><br>Confluence · a third skill refunds mana | Aurora · SHIELD 39<br>Dawn dew · HEAL 42<br>Halo · ROOT 21<br>Daybreak · SHIELD 48 | 54 | 50.0% |
| **Willow**<br>Enchanter<br>Ranged · 168 HP | Torrent · mana on strikes<br><br>Riposte · basic attacks restore mana after a control effect | Bronze Circuit · ARC 26<br>Sun Tempest · STORM 31<br>Coral Bloom · HEAL 36<br>Dawn Rime · ICE 55 | 39 | 61.5% |
| **Odel**<br>Enchanter<br>Ranged · 165 HP | Anchor · resist basic attacks<br><br>Tailwind · a third skill grants a short sprint | Dawn Ward · SHIELD 32<br>Pearl Rime · ICE 37<br>Snow Circuit · ARC 30<br>Mist Briars · ROOT 61 | 24 | 66.7% |
| **Eira**<br>Enchanter<br>Ranged · 162 HP | Swell · faster third attack<br><br>Breakwater · gain a shield on the ultimate | Mist Tempest · STORM 26<br>Pine Bloom · HEAL 31<br>Moon Rime · ICE 36<br>Rose Briars · ROOT 55 | 35 | 51.4% |
| **Halva**<br>Enchanter<br>Ranged · 168 HP | Fault · extra siege damage<br><br>Leech · recover health on a damaging ultimate | Rose Circuit · ARC 32<br>Star Briars · ROOT 37<br>Rain Ward · SHIELD 30<br>Tide Rime · ICE 61 | 33 | 51.5% |
| **Jori**<br>Enchanter<br>Ranged · 165 HP | Hunt · stronger neutral attacks<br><br>Spotter · an ultimate reveals the impact area | Tide Rime · ICE 26<br>Dune Tempest · STORM 31<br>Copper Ward · SHIELD 36<br>Glass Bloom · HEAL 55 | 28 | 50.0% |
| **Elow**<br>Enchanter<br>Ranged · 162 HP | Glimmer · longer sight<br><br>Undertow · the second skill slows a target | Glass Circuit · ARC 32<br>Flint Tempest · STORM 37<br>Kelp Bloom · HEAL 30<br>Rust Rime · ICE 61 | 36 | 41.7% |
| **Nelu**<br>Enchanter<br>Ranged · 168 HP | Lifeline · heal on strikes while wounded<br><br>Piercer · opener strips shields | Rust Ward · SHIELD 26<br>Salt Rime · ICE 31<br>Bronze Circuit · ARC 36<br>Sun Briars · ROOT 55 | 33 | 60.6% |
| **Shaya**<br>Enchanter<br>Ranged · 165 HP | Bastion · open with a barrier<br><br>Confluence · a third skill refunds mana | Sun Tempest · STORM 32<br>Coral Bloom · HEAL 37<br>Dawn Rime · ICE 30<br>Pearl Briars · ROOT 61 | 41 | 36.6% |
| **Airin**<br>Enchanter<br>Ranged · 162 HP | Pursuit · extra damage against wounded targets<br><br>Riposte · basic attacks restore mana after a control effect | Pearl Circuit · ARC 26<br>Snow Briars · ROOT 31<br>Mist Ward · SHIELD 36<br>Pine Rime · ICE 55 | 25 | 52.0% |
| **Ezren**<br>Enchanter<br>Ranged · 168 HP | Hearth · stronger ally aid<br><br>Tailwind · a third skill grants a short sprint | Pine Tempest · STORM 32<br>Moon Ward · SHIELD 37<br>Rose Bloom · HEAL 30<br>Star Circuit · ARC 61 | 29 | 44.8% |
| **Vireo**<br>Tank<br>Melee · 230 HP | Torrent · mana on strikes<br><br>Breakwater · gain a shield on the ultimate | Star Snare · HOOK 26<br>Rain Briars · ROOT 31<br>Tide Ward · SHIELD 36<br>Dune Wake · NOVA 55 | 35 | 37.1% |
| **Luma**<br>Tank<br>Melee · 227 HP | Anchor · resist basic attacks<br><br>Leech · recover health on a damaging ultimate | Dune Ward · SHIELD 32<br>Copper Cleave · SLASH 37<br>Glass Briars · ROOT 30<br>Flint Rime · ICE 61 | 37 | 67.6% |
| **Sastri**<br>Tank<br>Melee · 233 HP | Swell · faster third attack<br><br>Spotter · an ultimate reveals the impact area | Flint Rime · ICE 26<br>Kelp Snare · HOOK 31<br>Rust Briars · ROOT 36<br>Salt Wake · NOVA 55 | 28 | 57.1% |
| **Alna**<br>Tank<br>Melee · 230 HP | Fault · extra siege damage<br><br>Undertow · the second skill slows a target | Salt Cleave · SLASH 32<br>Bronze Wake · NOVA 37<br>Sun Ward · SHIELD 30<br>Coral Rime · ICE 61 | 35 | 28.6% |
| **Dulce**<br>Mage<br>Ranged · 162 HP | Hunt · stronger neutral attacks<br><br>Piercer · opener strips shields | Coral Wake · NOVA 26<br>Dawn Kindle · FLAME 31<br>Pearl Circuit · ARC 36<br>Snow Briars · ROOT 55 | 43 | 58.1% |
| **Remi**<br>Mage<br>Ranged · 168 HP | Glimmer · longer sight<br><br>Confluence · a third skill refunds mana | Snow Circuit · ARC 32<br>Mist Tempest · STORM 37<br>Pine Kindle · FLAME 30<br>Moon Rime · ICE 61 | 37 | 70.3% |
| **Belva**<br>Bruiser<br>Melee · 212 HP | Lifeline · heal on strikes while wounded<br><br>Riposte · basic attacks restore mana after a control effect | Moon Ward · SHIELD 26<br>Rose Wake · NOVA 31<br>Star Snare · HOOK 36<br>Rain Kindle · FLAME 55 | 35 | 37.1% |
| **Tali**<br>Bruiser<br>Melee · 209 HP | Bastion · open with a barrier<br><br>Tailwind · a third skill grants a short sprint | Rain Snare · HOOK 32<br>Tide Vault · DASH 37<br>Dune Wake · NOVA 30<br>Copper Kindle · FLAME 61 | 50 | 32.0% |

## Roamer

| Character | Passive and specialty | Actions in slot order | Picks | Win rate |
| --- | --- | --- | --- | --- |
| **Tovan**<br>Tank<br>Melee · 231 HP | Anchor · resist basic attacks<br><br>Leech · recover health on a damaging ultimate | Towline · HOOK 21<br>Current · DASH 33<br>Wake · ICE 24<br>Breaker · NOVA 53 | 40 | 57.5% |
| **Nacre**<br>Tank<br>Melee · 228 HP | Swell · faster third attack<br><br>Spotter · an ultimate reveals the impact area | Chain tide · HOOK 22<br>Foam rush · DASH 31<br>Backwash · ICE 24<br>Maelstrom · STORM 50 | 36 | 75.0% |
| **Yaro**<br>Tank<br>Melee · 234 HP | Fault · extra siege damage<br><br>Undertow · the second skill slows a target | Rose Rime · ICE 29<br>Star Snare · HOOK 34<br>Rain Briars · ROOT 27<br>Tide Wake · NOVA 58 | 32 | 43.8% |
| **Iro**<br>Tank<br>Melee · 231 HP | Hunt · stronger neutral attacks<br><br>Piercer · opener strips shields | Tide Cleave · SLASH 35<br>Dune Wake · NOVA 28<br>Copper Ward · SHIELD 33<br>Glass Rime · ICE 52 | 42 | 59.5% |
| **Senni**<br>Tank<br>Melee · 228 HP | Glimmer · longer sight<br><br>Confluence · a third skill refunds mana | Glass Rime · ICE 29<br>Flint Ward · SHIELD 34<br>Kelp Cleave · SLASH 27<br>Rust Snare · HOOK 58 | 40 | 47.5% |
| **Makoen**<br>Bruiser<br>Melee · 216 HP | Lifeline · heal on strikes while wounded<br><br>Riposte · basic attacks restore mana after a control effect | Rust Vault · DASH 35<br>Salt Wake · NOVA 28<br>Bronze Cleave · SLASH 33<br>Sun Kindle · FLAME 52 | 43 | 46.5% |
| **Orlan**<br>Bruiser<br>Melee · 213 HP | Bastion · open with a barrier<br><br>Tailwind · a third skill grants a short sprint | Sun Ward · SHIELD 29<br>Coral Wake · NOVA 34<br>Dawn Snare · HOOK 27<br>Pearl Kindle · FLAME 58 | 31 | 48.4% |
| **Vanja**<br>Bruiser<br>Melee · 210 HP | Pursuit · extra damage against wounded targets<br><br>Breakwater · gain a shield on the ultimate | Pearl Vault · DASH 35<br>Snow Wake · NOVA 28<br>Mist Kindle · FLAME 33<br>Pine Ward · SHIELD 52 | 31 | 61.3% |
| **Rooken**<br>Bruiser<br>Melee · 216 HP | Hearth · stronger ally aid<br><br>Leech · recover health on a damaging ultimate | Pine Kindle · FLAME 29<br>Moon Cleave · SLASH 34<br>Rose Snare · HOOK 27<br>Star Wake · NOVA 58 | 34 | 35.3% |
| **Vena**<br>Bruiser<br>Melee · 213 HP | Torrent · mana on strikes<br><br>Spotter · an ultimate reveals the impact area | Star Snare · HOOK 35<br>Rain Cleave · SLASH 28<br>Tide Ward · SHIELD 33<br>Dune Vault · DASH 52 | 33 | 42.4% |
| **Solan**<br>Fighter<br>Melee · 194 HP | Anchor · resist basic attacks<br><br>Undertow · the second skill slows a target | Dune Cleave · SLASH 29<br>Copper Vault · DASH 34<br>Glass Snare · HOOK 27<br>Flint Kindle · FLAME 58 | 31 | 35.5% |
| **Kesta**<br>Fighter<br>Melee · 200 HP | Swell · faster third attack<br><br>Piercer · opener strips shields | Flint Wake · NOVA 35<br>Kelp Briars · ROOT 28<br>Rust Kindle · FLAME 33<br>Salt Snare · HOOK 52 | 39 | 38.5% |
| **Ezri**<br>Assassin<br>Melee · 166 HP | Fault · extra siege damage<br><br>Confluence · a third skill refunds mana | Salt Vault · DASH 29<br>Bronze Circuit · ARC 34<br>Sun Snare · HOOK 27<br>Coral Rime · ICE 58 | 29 | 51.7% |
| **Zipha**<br>Assassin<br>Melee · 163 HP | Hunt · stronger neutral attacks<br><br>Riposte · basic attacks restore mana after a control effect | Coral Snare · HOOK 35<br>Dawn Kindle · FLAME 28<br>Pearl Cleave · SLASH 33<br>Snow Circuit · ARC 52 | 43 | 41.9% |
| **Lilac**<br>Assassin<br>Melee · 169 HP | Glimmer · longer sight<br><br>Tailwind · a third skill grants a short sprint | Snow Kindle · FLAME 29<br>Mist Cleave · SLASH 34<br>Pine Rime · ICE 27<br>Moon Vault · DASH 58 | 30 | 46.7% |
| **Brin**<br>Assassin<br>Melee · 166 HP | Lifeline · heal on strikes while wounded<br><br>Breakwater · gain a shield on the ultimate | Moon Cleave · SLASH 35<br>Rose Snare · HOOK 28<br>Star Kindle · FLAME 33<br>Rain Rime · ICE 52 | 27 | 40.7% |
| **Tovin**<br>Fighter<br>Melee · 194 HP | Bastion · open with a barrier<br><br>Leech · recover health on a damaging ultimate | Rain Wake · NOVA 29<br>Tide Briars · ROOT 34<br>Dune Kindle · FLAME 27<br>Copper Snare · HOOK 58 | 37 | 59.5% |
| **Silas**<br>Fighter<br>Melee · 200 HP | Pursuit · extra damage against wounded targets<br><br>Spotter · an ultimate reveals the impact area | Copper Cleave · SLASH 35<br>Glass Briars · ROOT 28<br>Flint Snare · HOOK 33<br>Kelp Wake · NOVA 52 | 49 | 49.0% |
| **Orris**<br>Enchanter<br>Ranged · 166 HP | Hearth · stronger ally aid<br><br>Undertow · the second skill slows a target | Kelp Briars · ROOT 29<br>Rust Tempest · STORM 34<br>Salt Ward · SHIELD 27<br>Bronze Rime · ICE 58 | 38 | 55.3% |
| **Fera**<br>Enchanter<br>Ranged · 163 HP | Torrent · mana on strikes<br><br>Piercer · opener strips shields | Bronze Circuit · ARC 35<br>Sun Ward · SHIELD 28<br>Coral Bloom · HEAL 33<br>Dawn Briars · ROOT 52 | 35 | 60.0% |
