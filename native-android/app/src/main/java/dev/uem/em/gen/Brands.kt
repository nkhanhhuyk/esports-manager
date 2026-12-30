package dev.uem.em.gen

import dev.uem.em.mgmt.Careers
import dev.uem.em.mgmt.Supporters
import dev.uem.em.model.Org
import dev.uem.em.model.World

/**
 * Real organisations that field several clubs under one name: branches in other countries (Impunity in Singapore and Cambodia), a second
 * squad in the same game (CJ Entus Blaze and Frost), the same club with a sponsor in its name (Papara SuperMassive) or under an
 * abbreviation in another game (BIG, Berlin International Gaming). The data list each of them on its own, so each was an organisation of
 * its own until 30 Dec 2026 (the owner: "these 3 impunity why are they not considered from the same organization").
 *
 * A club that changed its name for good stays apart from the one it became, as the owner asked on 23 Dec 2026 (SK Telecom T1 beside T1,
 * Samsung Galaxy beside Gen.G). Every club keeps its own team, players, history and trophies; only the organisation behind them is one.
 */
object Brands {
    /** Raised when the list below grows: careers from before then join once more. */
    private const val VERSION = 1

    /** What a world whose organisations are all joined remembers: the list it was done by, and how many there were. */
    private fun mark(w: World) = VERSION * 1_000_000 + w.orgs.size

    /** The organisation's name, where it is at home if its clubs play in several countries (@ID), = the names of the others that belong to it. */
    private const val LIST = """
        9z @AR = 9z Globant
        Absolute Legends @AU = Absolute Legends NA | Absolute Legends SG
        Ahq e-Sports Club = ahq Korea
        Alienware Arena = Alienware Rangers | Alienware Andromeda
        ALTERNATE aTTaX = Team ALTERNATE
        Arctic Gaming = Arctic Gaming Mexico
        AURA Esports @ID = AURA Fire | Aura PH
        Aurora Gaming @RS = Aurora Young Blud
        AXIZ = Axiz Crest
        Azubu = Azubu Frost | Azubu Blaze
        Beşiktaş Esports = Beşiktaş Oyun Hizmetleri
        BIG = Berlin International | Berlin International Gaming
        Bigetron Esports = BIGETRON BY VIT | Bigetron Infinity | BIGETRON ALPHA | Bigetron Player Kill | Bigetron Arctic
        Blacklist International = Blacklist Rivalry
        Brave e-Sports = Remo Brave e-Sports
        Bren Esports = AP BREN
        Bushido Wildcats = Istanbul Wildcats
        CJ Entus = CJ Entus Blaze | CJ Entus Frost
        Complexity = compLexity Gaming
        Counter Logic Gaming @US = Counter Logic Gaming Europe
        Cube Adonis = V Gaming Adonis
        Descuydado Esports = Descuydado Aucas Esports
        DetonatioN FocusMe = DetonatioN RabbitFive
        Dignitas @US = Team Dignitas EU
        Dire Wolves = Dire Cubs
        DN SOOPers = DN Freecs | Kwangdong Freecs | Afreeca Freecs
        DWG KIA = DWG KIA Challengers | DAMWON Gaming
        E-corp Gaming = E-corp Gentle
        ECLOT = Dynamo Eclot
        Enigma Esports = Enigma Esports Benelux
        Envy @US = Team EnVyUs
        ESC Ever = ESC Shane
        Ever8 Winners = Winners
        EVOS Esports @ID = EVOS | EVOS SG | EVOS GLORY | EVOS Legends
        FaZe Clan @US = FaZe
        Flamengo = Flamengo Los Grandes
        Flash Wolves = Flash Husky
        Fluxo W7M = Fluxo | w7m esports
        Gambit Esports = Gambit Gaming
        Geek Fam @MY = Geek Fam MY
        GIGABYTE Marines = Boba Marines
        GTZ Esports = GTZ
        HANJIN BRION = Fredit BRION | OKSavingsBank BRION | Fredit BRION Challengers | Brion Blade
        Hong Kong Attitude = Hong Kong Attitude Mage
        Immortals @US = Immortals Progressive
        Impunity @SG = Impunity KH | Impunity SG
        Inner Circle = Inner Circle x Insanity
        Isurus @AR = Isurus Estral
        JD Gaming = JDG | Beijing JDG Esports
        Jin Air Green Wings = Jin Air Green Wings Falcons | Jin Air Green Wings Stealths
        KaBuM! = KaBuM! Orange | KaBuM! Esports
        KING-ZONE DragonX = DragonX | Kingzone DragonX
        kt Rolster = KT Rolster Y | KT Rolster Bullets | KT Rolster Arrows
        LGD Gaming = LGD | PSG.LGD
        Liberty = Havan Liberty | Vorax Liberty | Vorax
        Liga del Mal = LDM Esports
        Liiv SANDBOX = Sandbox Gaming
        LYON = Lyon Gaming
        Machi Esports = Machi 17 | MachiX
        MAD Lions = MAD Lions KOI
        MGN Blue Esports = MGN Box Esports
        MiG = MiG Blaze | MiG Frost | MiG Wicked
        Monte = Monte Gen
        MOUZ @DE = MOUZ NXT | mousesports
        Movistar KOI @ES = KOI | Movistar KOI (KOI)
        MVP = MVP Ozone | MVP Blue | MVP White
        myRevenge = myRevenge Australia
        NaJin e-mFire = NaJin Sword | NaJin White Shield | NaJin Shield
        Natus Vincere @UA = NAVI Junior
        Nexplay Esports = Nexplay EVOS
        Nova Esports @HK = Nova Esports China
        Omega Esports = Smart Omega
        ONIC @ID = ONIC PH | ONIC G
        Partizan Esports = Partizan
        Pathos = CTU Pathos
        QLASH @IT = QLASH Spain | QLASH Forge
        Qiao Gu Reapers = QGhappy
        Rampage = Ozone Rampage
        Real Betis = Cream Real Betis | Herbalife Real Betis
        RED Canids = RED Kalunga
        Renegades = Renegades: Banditos
        Rex Regum Qeon @ID = RRQ Akira | RRQ O2 | RRQ
        ROX Tigers = KOO Tigers | GE Tigers | HUYA Tigers | ROX Phoenix
        RSG @SG = RSG SG | RSG MY | RSG PH | Resurgence
        Saigon Buffalo = Phong Vũ Buffalo | Dashing Buffalo
        Samsung Galaxy = Samsung White | Samsung Blue | Samsung Ozone
        SBENU Sonicboom = SBENU Korea
        SeolHaeOne Prince = APK Prince
        Seven Wars e-Sports @BR = Seven Wars Giants | Seven Wars Lyon
        Shadow Corp = Shadow Anyche | Shadow Battlica | Shadow Cool | Shadow Dawn | Shadow Deeplol | Shadow EK | Shadow LCPMM
        Sharks Esports = Sharks | Sharks Esports Team
        SK Gaming @DE = SK
        SK Telecom T1 = SK Telecom T1 1 | SK Telecom T1 2 | SK Telecom T1 K | SK Telecom T1 S
        Star Horn Royal Club = Royal Club
        SuperMassive Esports = Papara SuperMassive
        Taipei Assassins = Taipei Snipers
        Talon Esports @HK = PSG Talon
        Team Flash @SG = NIP Flash | Burn x Flash
        Team LDLC = LDLC OL | Team-LDLC
        Team Liquid @NL = Team Liquid PH | LIQUID AURA | Liquid Echo | Team Liquid First
        Team NXL = NXL LIGAGAME
        Team Secret @GB = Team Secret Whales
        Team Spirit = Spirit Academy
        TEAM4NOT = TEAM4NOT OCE | TEAM4NOT.NA
        TNC Pro Team = TNC Predator
        Tricked Esport = Tricked
        UCAM Esports Club = UCAM Tokiers | UCAM Penguins
        Unicorns of Love @DE = Unicorns of Love Sexy Edition | Unicorns of Love CIS
        Valiants = Oxygen Valiants
        VARREL = VARREL YOUTH
        VGJ @CN = VGJ Thunder | VGJ Storm
        Vici Gaming = Vici Potential Gaming | Vici Star Gaming | Xiamen VG
        Vikings Esports = Vikings Gaming
        Vivo Keyd Stars = Vivo Keyd | Keyd Stars | Keyd Warriors
        Wayi Spider = Wayi Spider China
        Weibo Gaming = WeiboGaming
        Wildcard @US = Wildcard Gaming
        Wizards e-Sports Club = Wizards
        Xenics = Xenics Storm | Xenics Blast
        Zwan Gaming = Zwan Gaming Colombia
    """

    /** Every name, letters and digits only, with the name of its organisation. */
    private val homes: Map<String, String> by lazy {
        val out = HashMap<String, String>()
        for (line in LIST.lines()) {
            val name = line.substringBefore(" = ").substringBefore(" @").trim(); if (name.isEmpty()) continue
            for (n in line.substringAfter(" = ").split(" | ") + name) out[Careers.norm(n)] = name
        }
        out
    }

    /** Where an organisation with clubs in several countries is at home. */
    private val seats: Map<String, String> by lazy {
        LIST.lines().map { it.substringBefore(" = ").trim() }.filter { " @" in it }.associate { it.substringBefore(" @") to it.substringAfter(" @") }
    }

    /** The organisation a club or an organisation of this name belongs to, when it is one of several of its brand. */
    fun home(name: String): String? = homes[Careers.norm(name)]

    /** The organisation behind this number today: one that was joined with others of its brand leads to them. */
    fun now(w: World, id: Int): Int {
        var at = id; var steps = 0
        while (at in w.orgs.indices && w.orgs[at].joined >= 0 && steps++ < 8) at = w.orgs[at].joined
        return at
    }

    private fun league(w: World, o: Org) = o.teams.count { w.teams[it].active && w.teams[it].parentId < 0 && w.teams[it].leagueId >= 0 }

    /**
     * Joins the organisations of a brand: at the end of a new world, and in a career when it opens (once, and again only when
     * organisations came since). Yours, and one with an owner behind it, stay as they are: nobody finds another club's
     * salaries in their books. Returns how many were joined.
     */
    fun join(w: World): Int {
        if (w.brands == mark(w)) return 0
        w.brands = mark(w)
        if (w.fictional) return 0
        val groups = LinkedHashMap<String, MutableList<Org>>()
        for (o in w.orgs) {
            if (!o.real || o.joined >= 0 || o.ownerOrg >= 0) continue
            val name = home(o.name) ?: continue
            // (Once you work somewhere else, this one is looked at again.)
            if (o.id == w.userOrg) { w.brands = 0; continue }
            groups.getOrPut(name) { ArrayList(2) }.add(o)
        }
        var n = 0
        for ((name, all) in groups) {
            if (all.size < 2) continue
            // The one with the most clubs in a league carries on, then the one of that name, then the best known.
            val main = all.maxWith(compareBy<Org> { league(w, it) }.thenBy { Careers.norm(it.name) == Careers.norm(name) }.thenBy { it.rep }.thenByDescending { it.id })
            for (o in all) if (o !== main) { take(w, main, o); n++ }
            if (w.orgs.none { it !== main && it.joined < 0 && it.name.equals(name, ignoreCase = true) }) main.name = name
            // (Whichever of them carries on: ONIC is Indonesian, also where the club in the Philippines had become the bigger one.)
            seats[name]?.let { settle(w, main, it) }
        }
        return n
    }

    /** The organisation is at home in this country; its clubs stay where they are. */
    private fun settle(w: World, o: Org, country: String) {
        if (o.country == country) return
        for (id in o.teams) w.teams[id].let { t -> if (t.country.isEmpty() && t.parentId < 0 && t.nationalOf.isEmpty()) t.country = o.country }
        o.country = country
        dev.uem.em.data.GameData.countries[country]?.region?.let { o.region = it }
    }

    /** [from] becomes a part of [into]: its clubs, people, supporters, money and sponsors. Its own record stays, with the books it kept until today. */
    private fun take(w: World, into: Org, from: Org) {
        for (id in from.teams) {
            val t = w.teams[id]
            // (A club without a country of its own was at home where its organisation was.)
            if (t.country.isEmpty() && t.parentId < 0 && t.nationalOf.isEmpty()) t.country = from.country
            t.orgId = into.id
            into.teams.add(id)
        }
        val moved = from.teams.toList()
        from.teams.clear()
        for (s in w.staff) if (s.orgId == from.id) s.orgId = into.id
        Supporters.join(into, from)
        into.balance += from.balance; from.balance = 0.0
        into.withdrawn += from.withdrawn; from.withdrawn = 0.0
        into.rep = maxOf(into.rep, from.rep); into.prestige = maxOf(into.prestige, from.prestige)
        for (i in into.facilities.indices) into.facilities[i] = maxOf(into.facilities[i], from.facilities.getOrElse(i) { 0 })
        into.venue = maxOf(into.venue, from.venue); into.merchLevel = maxOf(into.merchLevel, from.merchLevel)
        for (s in from.sponsors) if (into.sponsors.none { it.name == s.name || (s.industry.isNotEmpty() && it.industry == s.industry) }) into.sponsors.add(s)
        from.sponsors.clear()
        into.creators.addAll(from.creators); from.creators.clear()
        if (from.fanEvents.isNotEmpty()) { into.fanEvents.addAll(from.fanEvents); into.fanEvents.sortBy { it.day }; from.fanEvents.clear() }
        into.honours.addAll(from.honours); from.honours.clear()
        if (into.teams.any { w.teams[it].active }) into.closedSeason = 0
        for (o in w.orgs) if (o.ownerOrg == from.id) o.ownerOrg = into.id
        w.crests.remove(from.id)?.let { w.crests.putIfAbsent(into.id, it) }
        // (A picture link for an organisation shows on all its clubs: from now on only on those it was meant for.)
        w.images.remove("org:${from.id}")?.let { link -> for (id in moved) w.images.putIfAbsent("team:$id", link) }
        from.slotTarget = -1; from.slotBid = 0.0
        from.joined = into.id
    }
}
