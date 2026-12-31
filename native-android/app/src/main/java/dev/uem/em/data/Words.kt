package dev.uem.em.data

import dev.uem.em.titles.Catalogue

/**
 * Words that the game's own sentences use, so that a player of that name cannot be told from them in a text: free text does not
 * link them (ui/Links), and no generated player gets one as an in-game name. Real players keep theirs.
 */
object Words {
    /** In any case: "They signed …", "Career milestone", "Watch the gold lane". */
    val COMMON: Set<String> = (
        "the and for you are but not all any can had her was one our out day get has him his how man new now old see two way who boy did its let put say she " +
            "too use win won lost loss game games team teams map maps round match season split final finals group stage week month year years gold blue red top " +
            "mid bot jungle support carry tank mage best good great bad high low first last next more most less king queen lord star stars fire ice storm ghost " +
            "shadow light dark night sun moon wolf fox bear lion tiger eagle hawk dragon snake viper phoenix titan giant hero heroes legend legends ace max pro " +
            "zero chief boss master captain coach player players fan fans home away world worlds league cup open major minor patch patches buff nerf buffs nerfs " +
            "meta pick picks ban bans draft side sides kill kills death deaths assist assists rank ranked solo queue rookie veteran prodigy talent free agent " +
            "agents trade trades loan loans deal deals offer offers sign signs signed contract contracts board money cash prize prizes title titles trophy " +
            "trophies award awards mvp all-pro lead leads chance form peak rising young news report reports road path happy sad angry calm nervous furious buzzing " +
            "hyped mouse keyboard touch controller event events back front left right up down fast slow quick hot cold lucky smile joy hope dream dreams silent " +
            "quiet loud brave bold valve riot moonton tencent method formula standings regional qualifier qualifiers invitation invitations format formats ruleset " +
            "circuit strength bounty spring summer autumn winter rival rivals masters extreme premier global " +
            "challenge invitational championship rounds robin swiss blood data they career watch proud absolute funny imagine somebody fix key panic " +
            "safe baron roshan turtle tyrant tactical rune runes time mon tue wed thu fri sat only nobody " +
            "remind chat sniper rifle pistol shotgun smg bo1 bo2 bo3 bo5 bo7 " +
            // Words of the pages and news that syllables can happen to form as well ("Live: you draft …", 23 Dec 2026).
            "this from that when what then end ends wins live elo level tier box longer shorter early later plan bid cap fee tax five ten none many few " +
            "step steps run hard cost costs call set sets guns kda local msi buy sell sells gets make goes went came take pay fit fits give lets even " +
            "saves total auto app ask asks clean counter item slot very also again ago half ones part parts logo log mode sale wards ward eco igl met " +
            "reads vod haste chain eye fun hand newer younger tip yes aim press pull pros rows shares subs ult bars body drew miss skins turns matter " +
            "camps cores pass tab folder itself lands marks node odds race fail fell flop jobs kids laner lows mine non prices ranges rates talk visa " +
            "army band cards doors flag hater knows led mix pane party shaky sharper sit til vary votes ways woke " +
            // Found by the link check on 23 Dec 2026: real players' names that are words of the app's own sentences.
            "about after anyone attacker basic competitive control cool copy core damage epic expect focus follow four heads hide leave makes " +
            "mental missing move nothing own pace perfect potential quality random rest save self shooter sim space spawn spike steal straight " +
            "triple variety view chirp lens " +
            // 25 Dec 2026: "Elite head coach", Dota 2's side, MLBB's qualifier for the world championship, League's last building, "CLUTCH!".
            "elite dire wildcard nexus clutch"
        ).split(' ').toHashSet()

    /** In lower case only ("a lineup can beat …", "a jump"): a player called "Beat" is still found in news. */
    val LOWER: Set<String> = (
        "advance allow alpha among arc archer arrow art bal ball bar barrier beat big bingo black block bolt bounce bright broken bubble burns camp card carrier " +
            "charity chart chase check cliff climb clutch comfort comment cool count crazy cross cruise cyan czech dash date dead decoy deep delta desert destroy " +
            "die dive done double drake drone drop due dynamic easy echo edit else era ever every exit fame far favour feast field fields flame flash floor flying " +
            "fold forget forum frozen gank gear glow glyph grace grant green gun hall harsh hay heal heat held hidden history hop human hunter hurt hype hyper " +
            "icon jade job jump joke just kind kit knowledge lance lane lazy lie lightning line link little long loop lot love loyal macro made mall mana mark mass " +
            "magic math may mean memory men min mini misty molly moment must neon nobody noodle nothing oak once org page pages pan parent past patience per pin ping png post " +
            "price pure purple push raise ramen ran rate read rich rim ring river roots rule said sales same scout secret semi sense seven shark shield short silk " +
            "sim ski skip slowly slump small smoke snow sold something splash steady stomp story str style tap tempo than tien ties tiny tour traded trick tried " +
            "true try turkish tweet ultimate val vision vivid void wage wait wall warrior waters wave were whale white power hok lol mlbb dota posting going"
        ).split(' ').toHashSet()

    /**
     * The other words of the app's sentences that the generator of in-game names can form ("Role metas", "a club of their own"; the test
     * ui/FixedTextTest draws millions of names to find them). Nobody new gets one, and a text does not mean the generated player of an older
     * career who has one. Real players keep theirs.
     */
    private val OWN: Set<String> = (
        "add adds adr age agree ally ammo api apps area atoms avg bags ball balls bank base beats began begin better bias bids bigger blow bonus boots " +
            "buyer buys byes calls caps care case casts cell cents chaos chill class clear club code cover cpu cut cuts danger dates days deeper devs " +
            "diff dmg dot dpr drag drags drakes duos each earn east ego egos elim enc entry eras face fades fall falls farm faster feels fill " +
            "fills find flat fps fresher full fully ganks gap gaps gate gives gone gooo got grand grey grow guess hair halls hawks heals here " +
            "hire hit holds honor host hosts hub hurts icons ideas into items july junior kandy kast keys kinds know kpr lag lanes latin life " +
            "lines lions lists logos looks lords loser loses lower lowers mages main majors margin means mega meh memes micro mind moba modes " +
            "monday mpl msc much nah name net never nine note noted notes obj okay order over pain pair pairs paper paso paths pays plans play " +
            "poke pools pos poster posts pot pots prayer pts quarter ranks rather reach ready rely rests retain rip rise risk robins role roles room roster route row " +
            "runs safer saints saver saw says send shift shot show sits six skin slower soak some soon sort spot stat stats stay stop stops strain " +
            "strats sub such sure surer taken takes tanks tell tells term test them tiers toss tours tower traps tree used user vents wages wake " +
            "walk walls want warm why wider wiki will wire yet " +
            // (What an amateur makes of a name that is taken: NameBank.variant, 25 Dec 2026.)
            "allies arena been bite book break browser bytes carries claim comms cooler denies diaries does drama duo fair fees gain gonna " +
            "hangs hear hint holder hour index knew lobby look manager merger metas parties penta person plants plus points poor pour " +
            "prior rhinos roam rotate rotates safely salary series skill slows smaller sorry study sustain their times victory waits weak " +
            "well with word zoom " +
            // 30 Dec 2026: coaches "on the brink", dragon "soul", a written match ("dies to a tower"), a club of your own, What's new.
            "bit brain brink dies door fear soul tabs " +
            // (This season's shirt and the clubs' meeting.)
            "camera dear disk earlier fashion grid hands harder idea lean leans once other plain polo puts raw shop slays tally thin vote wear wish zip " +
            "arcana champs charts closer company cotton family have january join ladder links lmao noting polls ratios region sooner staff taxes trap trip upper warms"
        ).split(' ').toHashSet()

    /** Teams of the past whose name in one word reads as an ordinary word or a place in a sentence, or is half of a made-up club's name ("Harbour Vipers"). */
    private val ORDINARY: Set<String> = (
        "absolute absolved adverse aegis affirmation alliance anarchy apogee architect barrage bombers bonkers busan cheetahs chungbuk color complexity daejeon " +
            "defenders demise dusty elements ember enclave endpoint enemy eruption exalty fireball fusion gangwon gravitas griffin gyeonggi gyeongnam hawks heroic " +
            "hungry immortals impunity incheon infinite infinity insilio intuition invaders jeju jeonnam katana legion leonard liberty lotus louvre magnetic mammoth " +
            "maze mega memo miners monte nerv neurons nouns omega order outplayed outsiders overused pampas pathos peace penguins pentagram primate racoon radiance " +
            "rampage rebels reject rejected renegades resolve resurgence revenger rise rogue savage sejong seoul sharks skyline slick solid spirituals sprout stardust " +
            "stormbringers submarines supernova talon teamless tempest tricked trinity twelve ulsan unpaid valiants valorous vault venom verdant vestigial vipers vortex " +
            "winners witchcraft wizards hands magic"
        ).split(' ').toHashSet()

    /** Whether the name of a club that few texts mean can be told from their other words: several words, or one that is none itself. */
    fun telling(name: String): Boolean = !spoken(name) && (' ' in name.trim() || name.length >= 4) &&
        (' ' in name.trim() || name.lowercase().let { it !in LOWER && it !in ORDINARY && it !in characters && it !in positions } && GameData.countries.values.none { it.name.equals(name, true) })

    /** Whether a club's name is a word of the texts in its own spelling ("Only", "Storm", "MVP"); "LOUD" and "BOSS" in capitals are the clubs. */
    fun unclear(name: String): Boolean = name in SPOKEN || name != name.uppercase() && common(name)

    /** Whether an organisation's name is a word of the texts in any spelling. */
    fun spoken(name: String): Boolean = name in SPOKEN || name.lowercase() in COMMON

    /** What the texts say in these letters and a club of the past has as its name. */
    private val SPOKEN = setOf("MVP", "OK", "AM", "Hall of Fame")

    /** Names of characters and maps in one word (lower case): "13/0/6 on Viktor", "(Mirage)". */
    val characters: Set<String> by lazy {
        val out = HashSet<String>()
        for (id in Catalogue.IDS) Catalogue.get(id).let { t -> (t.characters.map { it.name } + t.allMaps.map { it.name }).forEach { if (' ' !in it) out.add(it.lowercase()) } }
        out
    }

    /** Positions in one word and their short labels (lower case): "the unsigned Roamer field", "brasa and spark at drg". */
    val positions: Set<String> by lazy {
        val out = HashSet<String>()
        for (id in Catalogue.IDS) Catalogue.get(id).roles.forEach { r -> out.add(r.short.lowercase()); if (' ' !in r.name) out.add(r.name.lowercase()) }
        out
    }

    /**
     * Phrases that are read as a whole and name no one: "Twisted Fate", "Dust II", "Baron Lane", "Wild Rift", "Saint Helena",
     * "Ho Chi Minh City", "Mountain Drakes", "Sword of the Divine", "Atlas Apparel".
     */
    val phrases: Set<String> by lazy {
        val out = hashSetOf("Bang on", "bang on", "Wisdom Rune", "Wisdom Runes")
        for (id in Catalogue.IDS) Catalogue.get(id).let { t ->
            for (n in listOf(t.name, t.short) + t.characters.map { it.name }) { out.add(n); out.add(n.lowercase()) }
            t.allMaps.forEach { out.add(it.name) }
            t.roles.forEach { out.add(it.name); out.add(it.name.substringBefore(" (")) }
            dev.uem.em.titles.Items.of(null, id).forEach { out.add(it.name) }
            dev.uem.em.titles.Runes.of(null, id).forEach { out.add(it.name) }
            dev.uem.em.titles.Spells.of(null, id).forEach { out.add(it.name) }
            dev.uem.em.titles.Neutrals.of(null, id).forEach { out.add(it.name); out.add(it.name + "s") }
        }
        for (r in GameData.regions.values) out.add(r.name)
        out.addAll(GameData.macroNames())
        // First words of the texts' own sentences and labels that a real player goes by (Drop, Will, Pure, Simple …).
        out.addAll(listOf("Upset rivals", "Upset city", "Winter Series", "Clear your", "Drop your", "Long season", "Stay together", "Mark it", "Pure quality", "Simple and", "Simple as",
            "Strong lead", "Will they", "Winners and", "Comeback Player", "Golden Road", "Energy drinks",
            // 25 Dec 2026: every fixed sentence of the app read against the names of a new world.
            "Full games", "Flash assists", "Ultra Kill", "SEASON IS OVER", "Moves in", "Legacy (GOAT", "Magic power", "magic power", "Magic resist", "magic resistance", "magic items",
            "physical, magic", "Magic damage", "Magic burst", "Dragon Soul", "Base Crystal", "the Aegis", "for Aegis", "Roshan (Aegis)", "Smoke hides", "Smoke approach", "Clear filters", "Clear rule", "Clear all", "Clear my", "Route one", "Route two", "Reach the",
            "Clear slot", "Clear plan", "Google Cloud", "Google Gemini", "Decade through", "Kit: control", "Long hair", "Mark all", "May play", "Nova Stats", "Pride and", "Raise adds", "Scout further",
            "Scout the", "Scroll across", "Seven games", "Special routes", "Upset of", "Wild Card", "Winner first", "Combo Execution", "Flick Aim", "Peek Mechanics", "Infinite (until", "SSG 08",
            "the third's element", "hands the", "The hands"))
        for (cc in GameData.countries.keys) out.addAll(Cities.of(cc))
        dev.uem.em.comp.Hosts.ALL.forEach { out.add(it.name) }
        out.addAll(dev.uem.em.mgmt.Commerce.companies()); out.addAll(dev.uem.em.mgmt.Brands.COMPANIES)
        // (In small letters too, as fans write: "big night for hong kong" is not about a player called hong.)
        GameData.countries.values.forEach { out.add(it.name); out.add(it.name.lowercase()) }
        out.filterTo(HashSet()) { ' ' in it }
    }

    /** Whether a name is written the way an ordinary word is, and is one: "Perfect" and "perfect", not "PerfecT". */
    fun common(name: String): Boolean {
        val low = name.lowercase()
        return low in COMMON && (name == low || name == name.uppercase() || name.drop(1) == low.drop(1))
    }

    /** Whether a generated player's name is one of the app's own words ([OWN]), written the way a word is. */
    fun own(name: String): Boolean {
        val low = name.lowercase()
        return low in OWN && (name == low || name == name.uppercase() || name.drop(1) == low.drop(1))
    }

    /** Towns by name: a player called like one is meant only where the name stands alone ("Masters Toronto 2025"). */
    val cities: Set<String> by lazy {
        val out = HashSet<String>()
        for (cc in GameData.countries.keys) out.addAll(Cities.of(cc))
        dev.uem.em.comp.Hosts.ALL.forEach { out.add(it.name) }
        out
    }

    /** In-game names no generated player gets (lower case, without spaces). */
    val reserved: Set<String> by lazy {
        val out = HashSet(COMMON); out.addAll(LOWER); out.addAll(OWN); out.addAll(characters); out.addAll(positions)
        for (id in Catalogue.IDS) Catalogue.get(id).let { t ->
            out.add(t.id); out.add(t.short.lowercase())
            t.characters.forEach { c -> out.add(c.name.lowercase().filter { it.isLetterOrDigit() }) }
        }
        out
    }
}
