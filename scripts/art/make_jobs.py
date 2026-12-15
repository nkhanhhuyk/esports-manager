#!/usr/bin/env python3
"""Writes jobs.json: every picture of the bundled art library, with its prompt.

The library mirrors what the game can create (mgmt/Meta.kt): fictional heroes by game and class, items by the object
word of their names, runes / emblem talents / arcana / facets by name word, the new spells, elemental drakes and guns by
name, plus fictional players' portraits by region and gender and team mascot emblems (drawn in white on black and
coloured on the phone with each club's colours).
"""
import json
import re
import sys

# "artist name, autograph, seal stamp, monogram" (and the same in NEG_ICON) since a few first drawings had a made-up
# signature or seal in a corner; "app icon, ..., sprite sheet" for an icon drawn in a rounded frame or as a grid of several;
# "white background" (in both) for a round medallion drawn on white, whose corners showed in the app's square frames.
NEG_ART = ("text, watermark, logo, signature, letters, words, frame, border, blurry, lowres, jpeg artifacts, deformed, disfigured, extra limbs, "
           "extra fingers, bad anatomy, cropped head, nsfw, nude, cleavage, artist name, autograph, seal stamp, monogram, white background")
NEG_ICON = ("text, watermark, logo, letters, words, hands, person, face, frame, border, blurry, lowres, multiple objects, cluttered background, "
            "signature, artist name, autograph, seal stamp, caption, label, app icon, rounded corners, white background, sprite sheet, set of icons")
NEG_PHOTO = "text, logo, watermark, letters, words, cartoon, painting, illustration, 3d render, deformed, disfigured, blurry, lowres, extra fingers, bad anatomy, sunglasses, hat, nsfw"
NEG_SCENE = "city, street, buildings, crowd, landscape, scenery, room, busy background"
# "white background, card, ..." since a few first drawings put the gun on a light card inside a dark frame; "white disc,
# moon, sun" since a redraw put one in front of a big white disc.
NEG_GUN = ("cropped, cut off, multiple weapons, loose parts, floating pieces, magazines on the side, scope only, hands, "
           "white background, card, product photo, picture frame, spotlight circle, white disc, moon, sun")
# The first emblems ("esports team mascot logo of ...") often came with made-up lettering, banners or white corners;
# this wording and negative prompt drew the rest and the redrawn ones without them.
NEG_LOGO = ("(text, letters, words, typography:1.3), banner, ribbon, scroll, wordmark, team name, caption, numbers, watermark, signature, "
            "photo, realistic, gradient background, white background, colorful, frame, border, cropped, blurry, lowres")
LOGO_PROMPT = ("{m}, mascot emblem, bold white vector illustration on a plain solid black background, thick clean outlines, "
               "simple flat shapes, symmetrical, centered, isolated")

def slug(s):
    return re.sub(r"[^a-z0-9]+", "-", s.lower()).strip("-")

STYLE = {
    "lol": "painterly high-fantasy splash art, semi-realistic proportions, cinematic lighting with warm key light and cool rim light, rich saturated colours, detailed armour, cloth and magic effects",
    "wildrift": "polished high-fantasy mobile game splash art, semi-realistic proportions, bright clean lighting, crisp details, vivid but balanced colours",
    "dota2": "gritty dark-fantasy painted illustration, weathered battle-worn materials, muted earthy palette with fiery accents, strong chiaroscuro",
    "mlbb": "vibrant anime-influenced mobile game splash art, bold saturated colours, glossy highlights, sparkling magic effects, stylish",
    "hok": "eastern fantasy wuxia splash art, flowing silk robes, jade and gold ornaments, ethereal glow, ornate details",
    "valorant": "stylised near-future hero shooter character art, clean cel-shading, flat colour blocks, bold graphic shapes, hard shadows, contemporary tactical streetwear",
}

CLASS = {
    "lol": {"Fighter": "a warrior with a greatsword and sturdy plate armour", "Tank": "a massive armoured guardian with a tower shield",
            "Mage": "a sorcerer holding a glowing arcane staff", "Assassin": "a hooded masked assassin with twin daggers",
            "Marksman": "a sharpshooter with an ornate crossbow", "Enchanter": "a radiant healer with a crystal staff and light magic"},
    "wildrift": {"Fighter": "a duelist warrior with a broadsword", "Tank": "a towering armoured knight with a great shield",
                 "Mage": "a spellcaster conjuring a sphere of magic", "Assassin": "a stealthy blade assassin with a scarf mask",
                 "Marksman": "an archer with a gleaming longbow", "Enchanter": "a gentle enchanter with floating glowing charms"},
    "dota2": {"Agility Carry": "an agile swordsman with curved twin blades", "Strength Core": "a hulking brute with a huge war axe",
              "Intelligence Nuker": "an arcane sorcerer crackling with lightning", "Initiator": "a charging warlord in horned armour",
              "Support": "a mystic shaman with bone totems and spirit light", "Pusher": "a summoner commanding spectral beasts"},
    "mlbb": {"Tank": "a heavily armoured defender with a giant shield", "Fighter": "a fierce fighter with a glowing spear",
             "Assassin": "a swift ninja assassin with energy blades", "Mage": "a spellcaster surrounded by swirling elemental magic",
             "Marksman": "a gunslinger with a stylish ornate rifle", "Support": "a cheerful healer with a magic staff and light wings"},
    "hok": {"Tank": "an imperial general in heavy lacquered armour", "Warrior": "a wandering swordsman with a jian sword",
            "Assassin": "a shadow assassin with a fan of blades", "Mage": "a celestial sage casting talisman magic",
            "Marksman": "an archer with a dragon-carved bow", "Support": "a serene healer with a lotus and jade flute"},
    "valorant": {"Duelist": "an agile fighter with blazing energy powers", "Initiator": "a recon specialist with a hovering drone",
                 "Controller": "a tactician summoning clouds of smoke", "Sentinel": "a defensive engineer with a tech turret and shield"},
}

VARIANT = [("a young woman", "crimson"), ("a young man", "azure"), ("a fierce woman", "emerald"), ("a battle-hardened man", "golden")]

ITEM_TYPE = {"physical": ["cleaver", "edge", "reaver", "saber", "halberd", "bow", "fang", "talon"],
             "magical": ["codex", "orb", "scepter", "grimoire", "focus", "crown", "wand", "lens"],
             "defense": ["aegis", "plate", "mantle", "carapace", "bulwark", "cuirass", "ward", "shroud"],
             "support": ["censer", "charm", "banner", "locket", "chime", "seal"]}
ITEM_NOUN = {
    "cleaver": "a heavy curved cleaver blade", "edge": "a sleek longsword", "reaver": "a jagged war axe", "saber": "a curved saber",
    "halberd": "a halberd polearm head", "bow": "an ornate longbow", "fang": "a fang-shaped dagger", "talon": "a gauntlet with talon claws",
    "codex": "a thick spell tome with glowing runes", "orb": "a glowing crystal orb in a metal cradle", "scepter": "an ornate scepter topped with a gem",
    "grimoire": "an ancient locked grimoire", "focus": "a floating crystal focus prism", "crown": "an arcane crown set with gems",
    "wand": "a slender magic wand", "lens": "a mystic lens in a brass frame",
    "aegis": "a round shield with a radiant emblem", "plate": "a steel chest plate armour standing empty on an armour stand, nobody wearing it", "mantle": "a fur-lined mantle cloak draped over a wooden stand, nobody wearing it",
    "carapace": "a beetle-shell armour", "bulwark": "a large tower shield", "cuirass": "a polished breastplate cuirass standing empty on an armour stand, nobody wearing it",
    "ward": "a protective amulet ward", "shroud": "an empty hooded cloak hanging on a hook, nobody wearing it",
    "censer": "a swinging incense censer with smoke", "charm": "a lucky charm talisman", "banner": "a war banner on a pole",
    "locket": "a golden locket pendant", "chime": "a single ornate hand bell with a carved handle", "seal": "a wax seal stamp",
}
ITEM_FAMILY = {
    "fantasy": "painterly fantasy game item icon, ornate metal, gems and glowing runes",
    "vivid": "glossy vibrant mobile game item icon, bright gems and gold trim",
    "eastern": "eastern fantasy artefact icon, jade, gold and silk details",
}

RUNE = {
    "keystone": {"covenant": "a ring of joined hands, a sacred pact", "onslaught": "a charging spearhead", "requiem": "a skull with a tolling bell",
                 "bastion": "a fortress tower", "surge": "a surging lightning wave", "pact": "a blood oath ring"},
    "core": {"fury": "a flaming fist", "resolve": "a heart inside a shield", "overdrive": "a gear wreathed in lightning",
             "sanctum": "a temple sanctuary", "hunt": "a hunter's eye with an arrow", "momentum": "a spiralling wind arrow"},
    "arcana": {"sigil": "a glowing magic circle", "omen": "an eye of fate", "tide": "a cresting ocean wave",
               "crest": "a winged heraldic crest", "ward": "a protective ward rune", "fang": "a beast fang"},
    "facet": {"aspect": "a cut crystal facet", "path": "a winding path toward a star", "form": "a shapeshifting silhouette", "way": "a four-pointed star with arrow-shaped tips"},
}

SPELL = {
    "Rift Step": "a blinking dash through a torn rift with a shield shimmer", "Overcharge": "a fist crackling with overcharged energy",
    "Hex Lock": "purple runic chains rooting the ground", "Bulwark": "a glowing protective shield bubble",
    "Soul Brand": "a burning soul flame brand", "Windwalk": "swirling wind trails around running feet",
    "Mend": "soothing green healing light", "Drain": "red life-draining tendrils",
    "Warp Gate": "a swirling teleport portal", "Reprisal": "a mirror shard reflecting a blast",
}

DRAKE = {"Glacial": "ice crystals and frost breath", "Storm": "crackling lightning and storm clouds", "Verdant": "living vines, moss and leaves",
         "Shadow": "shadowy smoke and violet eyes", "Solar": "golden sun-fire scales", "Iron": "heavy riveted iron plates", "Void": "cosmic void energy and tentacles"}

GUNS = {"Rifle": ["Harrow", "Lancer", "Verdict", "Halcyon"], "SMG": ["Wasp", "Ripple", "Hornet"], "Sniper": ["Longbow", "Meridian", "Spire"],
        "Shotgun": ["Breaker", "Hammer"], "Pistol": ["Ember", "Quill", "Talon"], "Heavy": ["Bastion", "Torrent"]}
GUN_DESC = {"Rifle": "an assault rifle", "SMG": "a compact submachine gun", "Sniper": "a bolt-action sniper rifle with a long scope",
            "Shotgun": "a pump-action shotgun", "Pistol": "a handgun pistol", "Heavy": "a light machine gun with a drum magazine"}
GUN_STYLE = {"valorant": "stylised near-future hero shooter weapon art, clean cel-shading, bold colour accents, sleek sci-fi design",
             "cs2": "realistic modern firearm, product photography, matte black and tan finish, studio lighting"}

FACE = {
    "korea": ["South Korea"], "china": ["China", "Taiwan"], "japan": ["Japan"],
    "sea": ["the Philippines", "Vietnam", "Indonesia", "Thailand", "Malaysia"],
    "south-asia": ["India", "Pakistan", "Bangladesh"], "mena": ["Turkey", "Saudi Arabia", "Egypt", "Morocco"],
    "europe": ["Germany", "France", "Spain", "Poland", "Sweden", "Denmark", "Italy", "Russia"],
    "latam": ["Brazil", "Mexico", "Argentina", "Chile", "Peru"], "africa": ["Nigeria", "Kenya", "Senegal", "Ghana"],
}
HAIR_M = ["short black hair", "neat undercut", "messy fringe", "buzz cut", "wavy hair tied back", "short curly hair", "side-parted hair", "short spiky hair"]
HAIR_F = ["long straight hair", "shoulder-length bob", "ponytail", "wavy shoulder-length hair", "short pixie cut", "hair tied in a bun"]
# (men's, women's) portraits per region. No women's portraits since 15 Dec 2026: the game's players and staff are men
# (the owner's choice), so the 46 drawn earlier were removed from the app.
FACE_COUNT = {"korea": (16, 0), "china": (16, 0), "sea": (16, 0), "europe": (16, 0), "latam": (16, 0), "japan": (10, 0), "south-asia": (10, 0), "mena": (10, 0), "africa": (10, 0)}
EXTRA = ["", "thin glasses", "", "slight smile", "", "focused expression"]
# "thin glasses" turned every woman into a man in a first run, so the women's portraits use earrings there instead.
EXTRA_F = ["", "small stud earrings", "", "slight smile", "", "focused expression"]
# Sports-kit pictures pull in real sportswear marks. The first portraits said "a plain ... team jersey without logos" and
# about one in five came out with a real brand's logo or stripes even with these words in the negative prompt, so the
# portraits drawn after that (the redrawn ones included) wear a plain t-shirt. "South Africa" gave a portrait that did
# not match the region's name pools (the game's African names), so that country is now Senegal.
NEG_BRAND = "adidas, nike, puma, sponsor logo, brand logo, crest, badge, three stripes, printed text"
NEG_MAN = "man, male, beard, moustache, stubble"
JERSEY = ["navy", "charcoal", "black", "dark red", "dark green", "dark purple"]

MASCOTS = ["a snarling wolf head", "a roaring lion head", "a tiger head", "an eagle head", "a diving falcon", "a raven with spread wings",
           "an owl face", "a grizzly bear head", "a fox head", "a panther head", "a shark", "a dragon head", "a phoenix rising",
           "a coiled serpent", "a scorpion", "a spider", "a charging bull head", "a ram head with curled horns", "a stag head with antlers",
           "a wild boar head", "a rhino head", "a gorilla head", "a cobra", "a kraken", "a griffin", "a wyvern", "a three-headed hydra",
           "a knight helmet", "a spartan helmet", "a samurai mask", "an oni demon mask", "a viking helmet with horns", "a ninja mask",
           "a skull", "a crown", "a sword through a shield", "crossed battle axes", "a lightning bolt", "a flame", "a five-pointed star",
           "a rocket", "a comet", "a ringed planet", "a crystal", "a diamond", "an anchor", "a trident", "a bow and arrow",
           "crossed swords", "a mech robot helmet", "a robot head", "a cyber skull", "a ghost", "a grim reaper hood", "a wizard hat and staff",
           "a valkyrie helmet with wings", "a nine-tailed fox", "a hornet", "a mantis", "a jaguar head"]

# One mascot per word clubs are named after (gamedata.json orgWords "b"); words without a creature get a symbol.
LOGO_WORDS = {
    "alliance": "a round shield with two interlocking rings", "angels": "a pair of spread feathered angel wings with a glowing halo between them", "arrows": "a bundle of three arrows tied with a cord, pointing upwards",
    "aurora": "a radiant star over flowing aurora ribbons", "bears": "a roaring bear head", "bison": "a charging bison head", "blades": "two crossed swords",
    "bolts": "a lightning bolt inside a circle", "brigade": "two crossed cavalry sabres, blades up, above a five-pointed star", "bulls": "a fierce bull head with horns",
    "coalition": "three interlocking chevrons", "collective": "linked hexagons", "comets": "a comet with a long tail", "corsairs": "a ship's helm wheel with crossed sabres",
    "crows": "a crow head", "crusaders": "a great helm knight with a plume", "dragons": "a dragon head", "dynasty": "an ornate crown with a pearl",
    "eagles": "an eagle head", "empire": "an ornate imperial crown above two crossed laurel branches", "falcons": "a diving falcon", "foxes": "a fox head", "giants": "a stone golem head",
    "gladiators": "a gladiator helmet", "griffins": "a griffin head with an eagle beak and pointed ears, side view", "guardians": "a shield with wings", "hawks": "a hawk head", "heroes": "a winged helmet",
    "hornets": "a hornet insect with a striped body and spread wings, seen from above", "horizon": "a sun rising over a horizon line", "hounds": "a hound head", "hunters": "a hooded hunter with a bow",
    "hydra": "a three-headed hydra", "jaguars": "a jaguar head", "kings": "a king's crown", "knights": "a knight helmet", "legends": "a laurel wreath around a star",
    "legion": "a roman legion eagle standard", "leopards": "a leopard head", "lions": "a roaring lion head", "lynx": "a lynx head with ear tufts", "mantis": "a praying mantis",
    "monarchs": "a single monarch butterfly with open wings, seen from above", "mustangs": "a galloping wild mustang horse with a flowing mane, side view", "ninjas": "a ninja mask", "nomads": "a hooded nomad with a scarf",
    "owls": "an owl face", "panthers": "a panther head", "phoenix": "a phoenix rising with flaming wings", "pirates": "a pirate skull with crossed swords",
    "pumas": "a puma head", "raiders": "a viking raider helmet", "rams": "a ram head with curled horns", "ravens": "a raven with spread wings",
    "rebels": "a flaming torch", "rhinos": "a rhino head", "rockets": "a rocket", "rogues": "a hooded rogue with a dagger", "sentinels": "a helmeted sentinel with a spear",
    "serpents": "a coiled cobra with its head raised and hood spread", "sharks": "a shark", "spartans": "a spartan helmet", "stallions": "a stallion head", "storm": "a storm cloud with lightning",
    "syndicate": "a mask with a fedora hat", "tigers": "a tiger head", "titans": "an armoured titan head", "tribe": "a spear and a round shield",
    "union": "two interlocked rings", "valkyries": "a valkyrie helmet with wings", "vipers": "a viper head with fangs", "vortex": "a swirling vortex",
    "warriors": "a warrior helmet with crossed axes", "wolves": "a snarling wolf head", "wyverns": "a wyvern", "zenith": "a star above a mountain peak",
}
# Extra negatives for words whose first drawings showed a person, a rider, a hand or two animals instead of the symbol, a
# grainy background, or a faint stock-photo watermark ("dreamstime"). Alliance keeps the drawing from this description
# and these negatives: two later tries ("two large interlocking chain links", then "a round shield with two crossed
# swords behind it", with more negatives) drew a faint watermark, then a sword with a cross on its pommel.
STOCK = "stock photo, dreamstime, shutterstock, faint text"
LOGO_NEG_EXTRA = {"angels": "woman, girl, person, face, body", "empire": "woman, girl, person, face",
                  "brigade": "soldier, person, face, animal, dog, deer, texture, noise, " + STOCK, "mustangs": "rider, person, saddle, coin",
                  "rebels": "hand, fingers, fist, person, " + STOCK, "alliance": "texture, grunge, noise",
                  "arrows": "compass, " + STOCK}
# Generic emblems whose first drawings had a stock-photo watermark, a faint word or a lettered banner.
EMBLEM_NEG_EXTRA = {4: "texture, grunge, noise, stock photo", 10: "stock photo, faint text", 12: "stock photo, dreamstime, shutterstock, faint text"}
GENERIC_EMBLEMS = ["a heraldic shield with a chevron", "a five-pointed star", "a cut diamond", "a single stylised fire flame", "a skull", "a mech robot helmet", "a ghost",
                   "a wizard hat with a staff", "a crossed sword and key", "a ringed planet like saturn, tilted", "an anchor", "a trident with three sharp prongs, upright", "a samurai mask", "an oni mask",
                   "a cyber skull", "a chess knight piece"]

def jobs():
    out = []
    for tid, classes in CLASS.items():
        for cls, desc in classes.items():
            for n, (who, colour) in enumerate(VARIANT, 1):
                kind = "champion" if tid in ("lol", "wildrift") else "agent" if tid == "valorant" else "hero"
                p = (f"head and shoulders portrait of an original {cls.lower()} {kind}, {who}, {desc}, {colour} colour accents, "
                     f"{STYLE[tid]}, expressive face, simple dark studio backdrop with soft glow, no scenery, centered")
                out.append({"key": f"char/{tid}/{slug(cls)}-{n}", "prompt": p, "negative": NEG_ART + ", " + NEG_SCENE, "size": 256})
    for fam, style in ITEM_FAMILY.items():
        for noun, desc in ITEM_NOUN.items():
            typ = next(t for t, ns in ITEM_TYPE.items() if noun in ns)
            out.append({"key": f"item/{fam}/{typ}-{noun}", "prompt": f"game item icon of {desc}, {style}, a single object centered, no people, dark vignette background", "negative": NEG_ICON, "size": 192})
    for slot, words in RUNE.items():
        for noun, desc in words.items():
            out.append({"key": f"rune/{slot}/{noun}", "prompt": f"glowing magical emblem icon of {desc}, metallic sigil with luminous accents, painted fantasy game icon, symmetrical, centered, dark background", "negative": NEG_ICON, "size": 192})
    for name, desc in SPELL.items():
        out.append({"key": f"spell/{slug(name)}", "prompt": f"spell icon of {desc}, a single dynamic magical effect, painted fantasy game icon, centered, dark background", "negative": NEG_ICON, "size": 192})
    for el, desc in DRAKE.items():
        out.append({"key": f"obj/drake/{slug(el)}", "prompt": f"portrait of a fearsome {el.lower()} dragon with {desc}, head and shoulders, painterly high-fantasy creature art, cinematic lighting, dark background, centered", "negative": NEG_ART, "size": 192})
    for tid, style in GUN_STYLE.items():
        for cat, names in GUNS.items():
            for name in names:
                out.append({"key": f"weapon/{tid}/{slug(cat)}-{slug(name)}",
                            "prompt": f"side view of {GUN_DESC[cat]}, the whole weapon in frame from muzzle to stock, {style}, one single weapon isolated on a plain dark background",
                            "negative": NEG_ICON + ", " + NEG_GUN, "size": 192, "wide": True})
    for region, countries in FACE.items():
        nm, nf = FACE_COUNT[region]
        for g, hairs, count in (("m", HAIR_M, nm), ("f", HAIR_F, nf)):
            for n in range(1, count + 1):
                country = countries[(n - 1 + (3 if g == "f" else 0)) % len(countries)]
                who = "young man" if g == "m" else "young woman"
                extra = (EXTRA if g == "m" else EXTRA_F)[(n * 2 + (1 if g == "f" else 0)) % len(EXTRA)]
                jersey = JERSEY[(n + len(region)) % len(JERSEY)]
                p = (f"studio portrait photo of a {who} from {country}, a professional esports player, {hairs[(n - 1) % len(hairs)]}"
                     f"{', ' + extra if extra else ''}, wearing a plain {jersey} t-shirt, gaming headset around the neck, "
                     f"soft studio lighting, dark grey background, head and shoulders, sharp focus, natural skin texture")
                neg = NEG_PHOTO + ", " + NEG_BRAND + (", " + NEG_MAN if g == "f" else "")
                out.append({"key": f"face/{region}/{g}-{n}", "prompt": p, "negative": neg, "size": 256})
    for word, m in LOGO_WORDS.items():
        out.append({"key": f"logo/{word}", "prompt": LOGO_PROMPT.format(m=m), "size": 256, "gray": True,
                    "negative": NEG_LOGO + (", " + LOGO_NEG_EXTRA[word] if word in LOGO_NEG_EXTRA else "")})
    for i, m in enumerate(GENERIC_EMBLEMS, 1):
        out.append({"key": f"logo/emblem-{i:02d}", "prompt": LOGO_PROMPT.format(m=m), "size": 256, "gray": True,
                    "negative": NEG_LOGO + (", " + EMBLEM_NEG_EXTRA[i] if i in EMBLEM_NEG_EXTRA else "")})
    # Stable Diffusion 1.5 models (the ones with workers on the horde most of the time), several per job so any of
    # their workers can take it: painted fantasy art, and photographic ones for faces and real-world guns.
    for j in out:
        kind = j["key"].split("/")[0]
        j.update({"w": 512, "h": 512, "steps": 28, "cfg": 7, "sampler": "k_dpmpp_2m", "karras": True})
        if j.pop("wide", False):  # guns: drawn wide, then centred on a square of their background
            j.update({"w": 768, "h": 384, "pad": True})
        if kind not in ("face", "char"):
            # Objects and emblems: the horde's nudity filter keeps flagging harmless icons (censers, codices, sabres), so
            # it is off for them; every picture is checked by eye before it ships. People keep the filter.
            j["censor"] = False
        if kind == "face" or j["key"].startswith("weapon/cs2"):
            j.update({"models": PHOTO, "cfg": 6})
        else:
            j.update({"models": FANTASY, "clip_skip": 2})
    return out

FANTASY = ["Dreamshaper", "Rev Animated", "Deliberate 3.0"]
# Deliberate (a general SD 1.5 model) joined when every worker of the four photo models went offline during the run;
# the portraits drawn after that could come from it (none of the shipped ones did: the photo models' workers came back).
PHOTO = ["Realistic Vision", "Photon", "AbsoluteReality", "Edge Of Realism", "Deliberate"]

if __name__ == "__main__":
    js = jobs()
    json.dump(js, open(sys.argv[1], "w"), indent=1)
    from collections import Counter
    print(len(js), dict(Counter(j["key"].split("/")[0] for j in js)))
