# Word bank and syllable flavours for generated in-game names (IGNs). Ordinary words are what most professional handles
# are; pseudo-words take a flavour from the player's culture.
_W = """
Peanut Ruler Knight Scout Hope Breathe River Wise Lemon Biscuit Cookie Mango Pepper Ginger Pickle Noodle Dumpling Tofu Wasabi
Kimchi Sushi Taco Nacho Churro Waffle Pancake Muffin Bagel Pretzel Donut Cupcake Brownie Toast Butter Honey Syrup Caramel Mocha
Latte Cocoa Matcha Chai Boba Soda Melon Cherry Peach Plum Kiwi Lime Papaya Guava Lychee Coconut Pumpkin Turnip Radish Carrot
Potato Tomato Onion Garlic Basil Clover Lotus Maple Cedar Willow Birch Pine Acorn Pebble Stone Boulder Cliff Canyon Valley Ridge
Summit Peak Glacier Tundra Desert Oasis Island Harbor Reef Tide Wave Surf Shore Lagoon Marsh Meadow Forest Grove Jungle Savanna
Prairie Steppe Thunder Lightning Rain Drizzle Mist Fog Haze Cloud Sky Sun Moon Star Meteor Galaxy Cosmos Quasar Pulsar Nebula
Eclipse Solstice Equinox Aurora Zenith Horizon Dusk Twilight Midnight Noon Panda Tiger Lion Bear Fox Hawk Eagle Falcon Owl Sparrow
Robin Finch Swallow Heron Crane Swan Penguin Puffin Otter Beaver Badger Ferret Weasel Mole Hedgehog Rabbit Hare Squirrel Raccoon
Koala Kangaroo Wombat Sloth Lemur Gorilla Monkey Gibbon Zebra Giraffe Rhino Hippo Bison Moose Elk Deer Gazelle Cheetah Leopard
Jaguar Puma Cougar Ocelot Bobcat Coyote Jackal Hyena Dingo Husky Corgi Beagle Pug Shiba Akita Kitten Tabby Hamster Gecko Iguana
Turtle Frog Toad Newt Shark Whale Dolphin Orca Squid Octopus Kraken Crab Lobster Shrimp Eel Marlin Tuna Salmon Trout Pike Koi Bee
Wasp Hornet Beetle Mantis Cricket Moth Firefly Spider Scorpion Ant Dragonfly Blade Arrow Shield Hammer Anvil Forge Lantern Candle
Compass Anchor Rudder Sail Rocket Jet Glider Drone Radar Sonar Laser Glitch Ping Patch Combo Carry Gank Smurf Tilt Push Flank Peek
Spray Flick Strafe Blink Flash Ignite Smite Heal Barrier Cleanse Brave Calm Quiet Swift Lucky Silent Bold Sharp Lucid Vivid Mellow
Humble Gentle Fierce Wild Shy Lazy Sleepy Happy Sunny Cozy Fuzzy Fluffy Grumpy Crispy Spicy Salty Sweet Sour Frosty Chilly Toasty
Rusty Dusty Misty Stormy Rowdy Cheeky Sneaky Tricky Snappy Zippy Jolly Witty Nifty Quirky Dream Wander Riddle Rhyme Poem Sonnet
Lyric Melody Harmony Rhythm Chorus Encore Solo Duet Remix Vinyl Radio Static Signal Puzzle Enigma Paradox Vertex Vector Matrix
Kernel Syntax Logic Binary Quantum Photon Neutron Proton Atom Fusion Plasma Magnet Spectrum Chroma Hue Tint Cinder Soot Smoke
Flame Inferno Fuse Ignis Rime Sleet Hail Snow Flurry Avalanche Icicle Odin Thor Loki Freya Tyr Baldur Fenrir Ymir Ares Apollo
Artemis Athena Hermes Hades Kronos Gaia Helios Selene Anubis Osiris Horus Bastet Sobek Raijin Fujin Inari Tengu Oni Kitsune Tanuki
Kappa Garuda Naga Wukong Nezha Quetzal Inti Kukulkan Odyssey Jack Max Leo Finn Milo Teddy Felix Oscar Hugo Otto Ivy Ruby Luna Boss
Chief Captain Major Sarge Doc Prof Mister Sir Lord King Queen Prince Duke Baron Count Bishop Rook Pawn Joker Jester Bard Monk
Sensei Shogun Samurai Ninja Pirate Viking Spartan Gladiator Ranger Hunter Archer Gunner Pilot Admiral Marshal Sheriff Outlaw
Bandit Thief Rascal Scamp Goblin Gremlin Troll Ogre Imp Pixie Elf Dwarf Golem Giant Cyclops Minotaur Centaur Griffin Phoenix
Dragon Wyvern Basilisk Chimera Sphinx Pegasus Unicorn Wendigo Banshee Shadow Reaper Revenant Lich Zombie Vampire Corsair Nomad
Drifter Rover Voyager Pioneer Settler Hermit Sage Oracle Prophet Mystic Shaman Druid Warlock Wizard Sorcerer Alchemist Tinker
Smith Mason Carver Weaver Painter Sketch Doodle Crayon Marker Ink Quill Scroll Tome Atlas Globe Chart Map Rune Glyph Sigil Totem
Idol Relic Artifact Talisman Amulet Charm Trinket Bauble Marble Domino Dice Token Chip Card Ace Jackpot Bingo Lotto Gambit Bluff
Fold Raise Check Tempo Beat Bass Treble Drum Snare Cymbal Banjo Cello Viola Oboe Flute Piano Organ Harp Lute Kazoo Echo Whisper
Murmur Rumble Roar Howl Growl Hiss Purr Chirp Tweet Buzz Hum Click Clack Snap Pop Boom Bang Zap Zing Whiz Fizz Spin Twirl Swirl
Loop Hoop Bounce Hop Skip Jump Leap Vault Climb Dive Glide Soar Float Hover Coast Cruise Sprint Jog Stride March Wobble Stomp
Crunch Munch Nibble Gobble Slurp Sip Gulp Snack Feast Brunch Supper Picnic Bento Ramen Udon Soba Mochi Dango Taiyaki Gyoza Bao
Pho Banh Satay Laksa Rendang Adobo Sisig Lumpia Halo Ube Calamansi Arepa Empanada Tamale Mole Salsa Queso Paella Tapas Gelato
Pesto Risotto Gnocchi Strudel Kebab Falafel Hummus Baklava Borscht Pierogi Goulash Blini Kvass Mead Cider Tonic Nectar Elixir
Potion Tonic Remedy Cure Virus Pixel Byte Bit Kilo Mega Giga Tera Nano Micro Macro Ultra Hyper Super Turbo Nitro Diesel Piston
Gear Cog Bolt Rivet Wrench Socket Valve Pulse Surge Volt Watt Amp Ohm Joule Tesla Edison Newton Kepler Galileo Darwin Euler Gauss
Pascal Turing Ada Lovelace Hopper Curie Bohr Planck Hubble Sagan Halley Copernicus Archimedes Pythagoras Plato Socrates Homer Virgil
"""
WORDS = sorted(set(_W.split()), key=_W.split().index)

FLAVOURS = {
    'gen': "ka ri zel sis mi kyx za yo ve ro ny lo bra kel dor mar vin tor zen ly xi ra no ve ta kai rin lex vo dex nix zo".split(),
    'ko': "min jun ha seo ki ri ra ye zeu ka na ru pyo sik hyun ji yu beo bi deo ral ke gu ma si do ran kel lin hoon chae".split(),
    'zh': "xiao hu ming tian jie hao wei yu bo lin kai zi yao shan ji xun le an yi qi bin ning hang ping rui long kun sheng chen".split(),
    'ja': "ka ki ku ke ko sa shi su se so ta chi tsu te to na ni ne no ha hi fu ho ma mi mo ya yu yo ra ri ru re ro ga ryu kyo sho".split(),
    'lat': "lo bo ri to ca ra mi chu pa ne li fe rro gui za ta ni ro ma ve dro ce le ti nho xa".split(),
    'sla': "sha ko vo ra ni ka za dra mi ro yo sto ya li te bo na ze gro ve zhe kha sla tor mir".split(),
    'mea': "ka ra za ha mi al fa sa di ya ze ku mo ri en ar el na sh ah ib ham".split(),
    'sea': "ka ri ya sa ni po ton ji ra bo ma nu ki li da pi na yo ru bi ko ta an el bon".split(),
    'nor': "kul bjer sen rek kle jan ko ny berg stro mat lar nil fro ha ro ste kel vik ulf sva".split(),
    'af': "ba ko la mu ze ni ta ka sa wa du bu ji ya nde mbe tu lo fe wu".split(),
}
CULT_FLAVOUR = {
    'korean': 'ko', 'chinese': 'zh', 'taiwanese': 'zh', 'cantonese': 'zh', 'japanese': 'ja',
    'spanish': 'lat', 'portuguese': 'lat', 'italian': 'lat', 'french': 'lat', 'romanian': 'lat', 'filipino': 'sea',
    'russian': 'sla', 'polish': 'sla', 'czech': 'sla', 'slavic_south': 'sla', 'baltic': 'sla', 'central_asian': 'sla', 'caucasus': 'sla', 'mongolian': 'sla',
    'arabic': 'mea', 'persian': 'mea', 'turkish': 'mea', 'pakistani': 'mea', 'indian': 'mea', 'bengali': 'mea',
    'vietnamese': 'sea', 'thai': 'sea', 'indonesian': 'sea', 'malay': 'sea', 'khmer': 'sea', 'burmese': 'sea',
    'nordic': 'nor', 'german': 'nor', 'dutch': 'nor', 'hungarian': 'nor', 'greek': 'lat',
    'african_west': 'af', 'african_east': 'af', 'african_south': 'af',
}
FLAVOURS['map'] = [f"{k}={v}" for k, v in CULT_FLAVOUR.items()]

# First halves of two-word handles ("BrokenBlade", "DoubleLift" style).
ADJ = """Double Broken Super Mega Little Big Lone Lost Last First Dark Bright Red Blue Black White Golden Silver Iron Steel Crazy
Mad Lazy Happy Sad Angry Lucky Holy Royal Wild Young Old Tiny Giga Hyper Ultra Pure True Dead Night Frozen Burning Flying
Dancing Sleepy Silent Hidden Secret Rapid Brave Calm Quiet Swift Bold Sharp Lucid Humble Fierce Shy Grumpy Spicy Salty Sweet
Frosty Rusty Misty Stormy Sneaky Tricky Jolly Captain Lord King Mister Baby Uncle Papa Sir Doctor Kid Boy Lil Big Cool Hot Icy
Mighty Noble Rogue Savage Shining Smooth Solar Lunar Cosmic Atomic Electric Neon Pink Green Purple Crimson Scarlet Azure""".split()
