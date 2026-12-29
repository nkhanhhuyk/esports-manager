package dev.uem.em.ui

import dev.uem.em.TestData
import dev.uem.em.core.Dates
import dev.uem.em.core.Rng
import dev.uem.em.data.Words
import dev.uem.em.game.Advance
import dev.uem.em.gen.GenCtx
import dev.uem.em.gen.PlayerGen
import dev.uem.em.gen.WorldGen
import dev.uem.em.model.CareerEntry
import dev.uem.em.model.Org
import dev.uem.em.model.Team
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sentences link the people and clubs they name, not the ordinary words, heroes, maps and places that a player's name can also be. */
class LinkWordsTest {
    @Test
    fun wordsAreNoNames() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "linkwords", "Words", Dates.day(2026, 11, 21))
        val taken = w.players.filter { !it.real && it.handle.lowercase() in Words.reserved }.map { it.handle }
        assertEquals("generated players named like a word of the game", emptyList<String>(), taken)

        // An older career's players may have such names.
        val names = listOf("They", "beat", "Beat", "Viktor", "Mirage", "Chi", "Atlas", "Roamer", "Rift", "SEN", "Huifan", "Smoky")
        val free = w.players.filter { !it.real && it.teamId >= 0 }.take(names.size)
        free.forEachIndexed { i, p -> p.handle = names[i] }
        val coach = w.staff.first { it.teamId >= 0 && it.handle.isEmpty() && it.first.isNotBlank() && it.last.isNotBlank() }
        // A club whose short name is also a position's ("LRK" is the lurker). (Anubis is a map, and a real club goes by that name.)
        val club = w.teams.first { it.active && it.titleId == "cs2" }.also { it.short = "LRK" }
        fun named(text: String, help: Boolean = false) = Links.find(w, text, help).map { (a, b, t) -> text.substring(a, b) to t }
        fun words(text: String, help: Boolean = false) = named(text, help).map { it.first }
        assertEquals(emptyList<String>(), words("They led the unsigned Roamer field and can beat a stronger side."))
        assertEquals(listOf("Beat"), words("Beat joins the squad for $24K a month."))
        assertEquals(listOf("Smoky"), words("Smoky: 13/0/6 on Viktor against them, game 1 of the final, won"))
        assertEquals(emptyList<String>(), words("38 kills, 2 clutches (Mirage) · Viktor: nerfed, cooldowns lengthened"))
        assertEquals(listOf("Viktor"), words("Viktor signs a new contract."))
        assertEquals("the map", emptyList<String>(), words("26 kills, 3 clutches, 4 multi-kills (Anubis) against them, won"))
        assertEquals("a map's title", emptyList<String>(), words("Map 1 — Anubis"))
        assertEquals("the club", listOf("Anubis"), words("Anubis win the final."))
        assertEquals(emptyList<String>(), words("Minor patch Wild Rift 27.1, played in Ho Chi Minh City, shown by Atlas Apparel."))
        assertEquals("a position, then a name", listOf("Smoky"), words("All-Pro 1st Team: LRK Smoky"))
        assertEquals("a position behind a game or a club", emptyList<String>(), words("CS2 · LRK · 24 years old"))
        assertEquals("a position beside its game", emptyList<String>(), words("CS2 LRK · 24 years old"))
        assertEquals("a position before a rating", emptyList<String>(), words("  LRK · rating 1.32 over 3 games · 51/37/28"))
        for (s in listOf("LRK", "LRK · age 24 · 38 games in 3 events", "  LRK · 61.2 · $240K", "plays LRK usually")) assertEquals("a position by itself", emptyList<String>(), words(s))
        assertEquals("the club, handed over", listOf(0), Links.find(w, "LRK · Masters I", clubs = listOf(club.id)).map { it.first })
        assertEquals("the club", Links.T(club.id).screen, named("Finals: LRK, then the rest").singleOrNull()?.second?.screen)
        assertEquals("the club", Links.T(club.id).screen, named("LRK beat the rest 2–0").singleOrNull()?.second?.screen)
        assertEquals("a coach's page", Screen.Staff(coach.id), named("Head coach ${coach.name()} stays.").singleOrNull()?.second?.screen)
        assertEquals("a new agent's abilities are nobody", emptyList<String>(), words("• New agent: Naedek (Duelist) — C: Dash; Q: Smoky; E: Beat Wall; X: Overdrive"))
        assertEquals("the line after it", listOf("Smoky"), words("New item — Smoky Blade (Attack, 3000 gold): +40 damage.\nSmoky signs a new contract."))
        assertEquals("help sentences name no one", emptyList<String>(), words("Beat the best and play with Smoky.", help = true))
    }

    /** A name that is taken gets a number, but "Bo" does not become "Bo5", the length of a match; an older career's "Bo5" is no link in a text. */
    @Test
    fun aNumberMakesNoWord() {
        TestData.init()
        assertEquals("Bo", dev.uem.em.data.NameBank.numbered("Bo") { false })
        assertEquals("Bo4", dev.uem.em.data.NameBank.numbered("Bo") { it == "bo" })
        assertEquals("Bo6", dev.uem.em.data.NameBank.numbered("Bo") { it == "bo" || it == "bo4" })
        assertEquals("Vector2", dev.uem.em.data.NameBank.numbered("Vector") { it == "vector" })
        // What an amateur makes of a name that is gone: always another one, recognisable, seldom with a number.
        val rng = dev.uem.em.core.Rng.of("variants"); val taken = setOf("boom", "ivy", "myth90", "harmony")
        val made = List(3_000) { i -> listOf("Boom", "ivy", "Myth90", "HARMONY")[i % 4].let { n -> n to dev.uem.em.data.NameBank.variant(rng, n) { it in taken } } }
        println("NAMES that are gone: ${made.map { it.second }.distinct().take(60)}")
        assertTrue(made.all { (n, h) -> h.lowercase() !in taken && h.contains(n, true) && h.length <= 14 && h.lowercase() !in dev.uem.em.data.Words.reserved })
        assertTrue("${made.count { (n, h) -> h.last().isDigit() && !n.last().isDigit() }} of ${made.size} with a number", made.count { (n, h) -> h.last().isDigit() && !n.last().isDigit() } < made.size / 4)
        assertEquals("a free name stays", "Boom", dev.uem.em.data.NameBank.variant(rng, "Boom") { false })
        assertEquals(listOf("ZE", "Vector8"), listOf("Bo5", "Mid", "ZE", "Vector8", "game").filter { Links.tells(it) })
    }

    /** "RL 2028 Split 3 awards" opens that very split, and "relegated to CD" the league with that tag. */
    @Test
    fun aSplitOpensItsOwnEditionAndAShortTagIsALeagueWhereTheWordsSaySo() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "linkleagues", "Leagues", Dates.day(2026, 11, 21), titles = listOf("lol"))
        Advance.run(w, 45)
        Links.forget()
        fun found(text: String) = Links.find(w, text).map { (x, y, t) -> text.substring(x, y) to t.screen }
        fun splits(id: Int) = w.comps.filter { it.leagueId == id && it.split > 0 }
        val short = w.leagues.first { it.short.length == 2 && splits(it.id).size > 1 }; val lck = w.leagues.first { it.short == "LCK" }
        for (l in listOf(short, lck)) for (c in splits(l.id)) {
            val said = "${l.short} ${c.season} Split ${c.split}"
            assertEquals(listOf(said to Screen.Comp(c.id)), found("$said awards"))
        }
        val tag = short.short
        for (text in listOf("The Old Boys relegated to $tag", "$tag playoffs: 4 → 6 teams", "over 39 games ($tag S1)", "$tag Split 2 awards"))
            assertEquals(text, listOf(tag), found(text).filter { it.second is Screen.Comp }.map { it.first })
        assertEquals("by itself it says nothing", emptyList<Any>(), found("$tag is a tag."))
        // A list of positions: the support, not the club with that tag.
        val clubs = w.teams.filter { it.active && it.leagueId == lck.id && it.parentId < 0 }
        clubs[0].short = "SUP"; clubs[1].short = "ZQX"
        val on = w.players.first { it.teamId == clubs[1].id }.also { it.handle = "ON" }
        // Two clubs of the game with one tag: the one of the league.
        val other = w.teams.first { it.active && it.leagueId >= 0 && it.leagueId != lck.id && it.parentId < 0 }
        clubs[2].short = "QQV"; other.short = "QQV"
        Links.forget()
        assertEquals(listOf("ON" to Screen.Player(on.id), "ZQX" to Screen.Team(clubs[1].id), "QQV" to Screen.Team(clubs[2].id)), found("SUP ON (ZQX): 10/0/9 on Qiyana against QQV, game 1 of the final"))
    }

    /**
     * "MrNiboma (BOOM)": the tag in brackets is the club, also when a player is called like it, when it is short and when clubs of two games share it;
     * but only a club the player or coach is or was with (someone of another game may have the same name).
     */
    /** A record of real events leaves the city or sponsor in front of a club's name away; what is left has to tell the club. */
    @Test
    fun aClubIsKnownWithoutItsCity() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "linkclubs", "Clubs", Dates.day(2026, 11, 21), titles = listOf("lol"))
        fun club(name: String) = w.teams.getOrNull(Links.club(w, "lol", name))?.name
        assertEquals("Suzhou LNG Esports", club("LNG Esports"))
        assertEquals("Suzhou LNG Esports", club("Suzhou LNG Esports"))
        for (nobody in listOf("Esports", "Gaming", "Academy", "Team", "")) assertEquals(null, club(nobody))
        // Two clubs that differ in the first word only: neither is meant.
        val two = w.teams.filter { it.real && it.active && it.nationalOf.isEmpty() }.take(2)
        two[0].name = "North Lantern Guild"; two[1].name = "South Lantern Guild"
        Links.forget()
        assertEquals(null, club("Lantern Guild"))
        assertEquals("South Lantern Guild", club("south lantern guild"))
        Links.forget()
    }

    @Test
    fun theTagBehindAPersonIsTheirClub() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "linktags", "Tags", Dates.day(2026, 11, 21), titles = listOf("hok", "lol"))
        fun clubs(game: String) = w.teams.filter { it.active && it.titleId == game && it.leagueId >= 0 && it.parentId < 0 }
        val (a, b) = clubs("hok"); val c = clubs("lol").first()
        a.short = "ZQX"; c.short = "ZQX"; b.short = "Z1"
        fun of(club: Team, handle: String) = w.players.first { it.teamId == club.id }.also { it.handle = handle }
        val first = of(a, "Zzyvaro"); val second = of(b, "Vuldrax"); val third = of(c, "Quorbix")
        val fourth = w.players.first { it.teamId == b.id && it.id != second.id }.also { it.handle = "ZQX" }
        first.career.clear(); third.career.clear(); first.nat = "KR"
        val coach = w.staff.first { it.teamId == c.id }.also { it.handle = "Naldurim" }
        val korea = Team(w.teams.size, a.orgId, "hok", "South Korea", "KR", "KR", active = false, country = "KR", nationalOf = "KR").also { w.teams.add(it) }
        Links.forget()
        fun found(text: String) = Links.find(w, text).map { (x, y, t) -> text.substring(x, y) to t.screen }
        val one = "Zzyvaro" to Screen.Player(first.id)
        assertEquals("each game's own club", listOf(one, "ZQX" to Screen.Team(a.id), "Quorbix" to Screen.Player(third.id), "ZQX" to Screen.Team(c.id)), found("All-Pro 1st Team: Zzyvaro (ZQX), Quorbix (ZQX)"))
        assertEquals("a short tag", listOf("Vuldrax" to Screen.Player(second.id), "Z1" to Screen.Team(b.id)), found("Player of the Split: Vuldrax (Z1)"))
        assertEquals("a coach's club", listOf("Naldurim" to Screen.Staff(coach.id), "ZQX" to Screen.Team(c.id)), found("Coach of the Split: Naldurim (ZQX)"))
        assertEquals("a national team", listOf(one, "KR" to Screen.Team(korea.id)), found("First Team: TOP Zzyvaro (KR)"))
        assertEquals("the player called like a club", listOf("ZQX" to Screen.Player(fourth.id)), found("ZQX signs a new contract."))
        assertEquals("a tag behind a name that is no link", emptyList<Any>(), found("Rookie of the Split: jo (ZQX)"))
        assertEquals("a club they never played for", listOf(one), found("Zzyvaro (Z1): 9/0/11"))
        first.career.add(CareerEntry(2026, 0, b.id, "join"))
        assertEquals("a former club", listOf(one, "Z1" to Screen.Team(b.id)), found("Zzyvaro (Z1): 9/0/11"))
        // The other side of a match has only its tag: the club of that game. Two players compared have their numbers behind them.
        assertEquals("the club they played", listOf("Vuldrax" to Screen.Player(second.id), "Z1" to Screen.Team(b.id), "ZQX" to Screen.Team(a.id)), found("Play of the Split: Vuldrax (Z1): 8/0/11 on Zilong against ZQX, game 2 of the final"))
        assertEquals("in another game", listOf("Quorbix" to Screen.Player(third.id), "ZQX" to Screen.Team(c.id)), found("Quorbix: 8/0/11 against ZQX, game 2 of the final"))
        assertEquals("nobody says which game", emptyList<Any>(), found("8/0/11 against ZQX, game 2 of the final"))
        val kr = clubs("hok")[2]; val was = kr.short
        kr.short = "KR"; Links.forget()
        assertEquals("a national team plays national teams", listOf(one, "KR" to Screen.Team(korea.id), "KR" to Screen.Team(korea.id)), found("Zzyvaro (KR): 8/0/11 against KR, game 2 of the final"))
        assertEquals("a club plays clubs", listOf("Vuldrax" to Screen.Player(second.id), "Z1" to Screen.Team(b.id), "KR" to Screen.Team(kr.id)), found("Vuldrax (Z1): 8/0/11 against KR, game 2 of the final"))
        kr.short = was; Links.forget()
        assertEquals("a player against a player", listOf("Vuldrax" to Screen.Player(second.id), "ZQX" to Screen.Player(fourth.id)), found("Vuldrax 3/1/2 against ZQX 0/4/1."))
        // A name that is a word, a number or a better known player's: the club behind it tells who it is.
        for (name in listOf("Career", "13", "Jo")) {
            fourth.handle = name; Links.forget()
            assertEquals(name, listOf(name to Screen.Player(fourth.id), "Z1" to Screen.Team(b.id)), found("SUP $name (Z1), then the rest"))
            assertEquals("$name alone", emptyList<Any>(), found("$name is one for the scouts."))
        }
        third.ca = 99.0; fourth.ca = 40.0; fourth.handle = "Quorbix"; Links.forget()
        assertEquals("the namesake", listOf("Quorbix" to Screen.Player(fourth.id), "Z1" to Screen.Team(b.id)), found("ROM Quorbix (Z1)"))
        assertEquals("the better known one", listOf("Quorbix" to Screen.Player(third.id), "ZQX" to Screen.Team(c.id)), found("ADC Quorbix (ZQX)"))
        assertEquals("the better known one", listOf("Quorbix" to Screen.Player(third.id)), found("Quorbix signs a new contract."))
        // A coach who played there under the same name, a word or not.
        for (name in listOf("Naldurim", "Career")) {
            coach.handle = name; fourth.handle = name; fourth.career.add(CareerEntry(2026, 0, c.id, "join")); Links.forget()
            assertEquals("the coach", listOf(name to Screen.Staff(coach.id), "ZQX" to Screen.Team(c.id)), found("Coach of the Split: $name (ZQX)"))
            assertEquals("the player", listOf(name to Screen.Player(fourth.id), "Z1" to Screen.Team(b.id)), found("SUP $name (Z1)"))
        }
        // The end of a folded club's name is not the player called like it.
        fourth.handle = "Sharks"; Links.forget()
        assertEquals("a club that is no more", emptyList<Any>(), found("Tema Sharks fold"))
        assertEquals("the player", listOf("Sharks" to Screen.Player(fourth.id)), found("SEN Sharks, then the rest"))
        assertEquals("the player", listOf("Sharks" to Screen.Player(fourth.id)), found("In: Sharks; out: none."))
        // Nor is its beginning. (The best known player called Summit: there is a real one as well.)
        fourth.handle = "Summit"; fourth.ca = 99.0; Links.forget()
        for (s in listOf("Summit Stags fold", "Summit Stags leave after 2 seasons: the money ran out.", "Summit Hill Golems fold")) assertEquals(s, emptyList<Any>(), found(s))
        for (s in listOf("In: Summit, Zzz; out: none.", "Summit joins them", "SEN Summit (free agent)", "Key matchup: Summit vs Zzz")) assertEquals(s, listOf("Summit" to Screen.Player(fourth.id)), found(s))
        for (s in listOf("Zzyvaro (24)", "Zzyvaro (MID)", "Zzyvaro (US)", "Zzyvaro (out for a week)", "Zzyvaro (")) assertEquals(s, listOf(one), found(s))
    }

    /** A patch's notes are about the game: a hero, a spell, a weapon or an ability called like a player opens no player's page, whether the notes stand on lines or in a row. */
    @Test
    fun aPatchNoteNamesNobody() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "linknotes", "Notes", Dates.day(2026, 11, 21), titles = listOf("lol", "valorant"))
        val names = listOf("Kayn", "Flash", "Ares", "Flare", "Warden", "Roar", "hong", "Iron", "Summit")
        val pros = w.players.filter { it.teamId >= 0 && it.titleId == "lol" }.take(names.size)
        w.players.filter { it.handle in names }.forEach { it.handle = "Zz" + it.id }
        pros.forEachIndexed { i, p -> p.handle = names[i]; p.ca = 99.0 }
        Links.forget()
        fun found(text: String) = Links.find(w, text).map { (x, y, t) -> text.substring(x, y) to t.screen }
        for (n in names) assertEquals("$n is a player", listOf(n to Screen.Player(pros[names.indexOf(n)].id)), found("$n signs a new contract."))
        val notes = listOf("Kayn: now playable in the mid lane too — roams faster after a wave", "Spell — Flash: buffed (cooldown 300 s → 270 s; strength +11%)", "Spell — Flash removed from the game.",
            "Ares: nerfed — price raised", "Kayn: no longer played in the jungle — damage to monsters down", "New agent: Kalla (Duelist) — C: Dash; Q: Flare; E: Blaze Wall; X: Overdrive",
            "New champion: Sordek, the Ember Warden (Mage, Mid) — Skill 1: Arc Lance; Skill 3: Taunting Roar; Ultimate: Cataclysm", "Kayn: nerfed — base stats down (-2.8 meta)")
        for (n in notes) assertEquals(n, emptyList<Any>(), found(n))
        for (s in listOf("\n", "; ", " · ")) assertEquals("in a row", emptyList<Any>(), found(notes.joinToString(s)))
        assertEquals("a post", emptyList<Any>(), found("1 buff, 5 nerfs. Biggest changes: Kayn: nerfed — engage cooldown longer · Ares: buffed — range increased"))
        val maps = "Lotus, Sunset, Summit, Corrode, Haven, Ascent, Breeze — Ascent in, Abyss out; Breeze in, Bind out"
        assertEquals("the maps of a season", emptyList<Any>(), found(maps))
        for (line in listOf("Map pool: Haven returns to the competitive pool from season 2028, replacing Summit.", "Map pool: Summit joins the competitive pool from season 2028, replacing Haven.")) {
            assertEquals("a map takes another one's place", emptyList<Any>(), found(line))
            assertEquals("a player behind it", listOf("Summit"), found("$line\nSummit signs a new contract.").map { it.first })
        }
        assertEquals("a rank of the ladder", listOf("Kayn"), found("The academy staff signed Kayn (19, Iron 4) off the solo queue ladder.").map { it.first })
        assertEquals("a country in small letters", emptyList<Any>(), found("honestly big night for hong kong: carrying them abroad imo"))
        // Behind the notes the players are themselves again.
        val kayn = "Kayn" to Screen.Player(pros[0].id); val flare = "Flare" to Screen.Player(pros[3].id)
        assertEquals("after the notes", listOf(kayn, flare), found(notes.joinToString("\n") + "\nIn: Kayn; out: Flare."))
    }

    /** "na is back: keep Hope?": a message's title tells that these are names and whose, though one is a word and the other also a better known player elsewhere. */
    @Test
    fun aMessageKnowsWhomItIsAbout() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "linkmail", "Mail", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val mine = w.teams.first { it.titleId == "lol" && it.name == "T1" }; w.userOrg = mine.orgId
        val (a, b) = mine.roster.map { w.players[it] }.sortedBy { it.ca }
        val star = w.players.filter { it.titleId == "lol" && it.teamId >= 0 && it.teamId != mine.id && !it.retired }.maxBy { it.ca }
        a.handle = "na"; b.handle = "Hope"; star.handle = "Hope"
        Links.forget()
        fun mail(from: String, subject: String, body: String) = dev.uem.em.model.Message(w.day, from, subject, body)
        fun links(text: String, people: List<Int>) = Links.find(w, text, people = people).map { (x, y, t) -> text.substring(x, y) to t.screen }
        val back = mail("Head coach", "na is back: keep Hope?", "na is available again. Hope played 3 games for T1. Keep them in the main team.")
        val about = MessagePeople.of(w, back)
        assertEquals(listOf(a.id, b.id), about)
        assertEquals(listOf("na" to Screen.Player(a.id), "Hope" to Screen.Player(b.id)), links(back.subject, about))
        assertEquals(listOf("na" to Screen.Player(a.id), "Hope" to Screen.Player(b.id)), links(back.body, MessagePeople.inBody(w, back, about)).filter { it.first != "T1" })
        for (s in listOf("Offer for Hope", "Rival bid for Hope", "Stand-in: Hope", "Report: Hope", "Bid accepted: Hope", "Hope wants to leave", "New players: na, Hope"))
            assertEquals(s, listOf("Hope" to Screen.Player(b.id)), links(s, MessagePeople.of(w, mail("Club", s, ""))).filter { it.first == "Hope" })
        assertEquals(listOf("na" to Screen.Player(a.id)), links("na: wrist strain", MessagePeople.of(w, mail("Medical staff", "na: wrist strain", ""))))
        assertEquals(listOf(b.id), MessagePeople.of(w, mail("Contracts", "Hope's contract ends on 31 December", "Offer Hope an extension from their page, or they leave as a free agent on 1 January.")))
        assertEquals("a coach called like a player", emptyList<Int>(), MessagePeople.of(w, mail("Contracts", "Hope's contract ends on 31 December", "Hope (assistant coach) leaves on 1 January unless you extend the contract from their page.")))
        assertEquals("a title that names nobody", emptyList<Int>(), MessagePeople.of(w, mail("Board", "Contract renewed", "")))
        // A name that is a word and stands in the text more than once may be the word.
        a.handle = "wait"
        val again = mail("Head coach", "Stand-in: wait", "wait joins for a week. The others wait for theirs.")
        assertEquals(listOf(a.id), MessagePeople.of(w, again))
        assertEquals(emptyList<Int>(), MessagePeople.inBody(w, again, listOf(a.id)))
    }

    /** The names are read once for a career; people who join it later are added, and a rename is read again. */
    @Test
    fun aCommentOnADraftNamesOnlyItsPlayers() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "linkdraft", "Draft", Dates.day(2026, 11, 21), titles = listOf("lol"))
        val club = w.teams.first { it.active && it.leagueId >= 0 && it.roster.size >= 5 }
        val five = club.roster.take(5)
        w.players[five[0]].handle = "Bin"; w.players[five[1]].handle = "Bi"; w.players[five[2]].handle = "Kayn"
        w.players.first { it.id !in five }.handle = "Orianna"
        val text = "Your analyst would have done the same: Orianna counters Kayn, denies Bin a comfort pick, Bin's third, Bing."
        assertEquals("the player of the match, not the heroes nor a word that begins like a name",
            listOf("Bin" to Screen.Player(five[0]), "Bin" to Screen.Player(five[0])), Links.only(w, text, five).map { (x, y, t) -> text.substring(x, y) to t.screen })
        assertEquals("nobody given, nobody linked", 0, Links.only(w, text, emptyList()).size)
    }

    @Test
    fun namesFollowTheWorld() {
        TestData.init()
        val w = WorldGen.create(TestData.source, "linkgrow", "Grow", Dates.day(2026, 11, 21), titles = listOf("hok"))
        fun target(text: String) = Links.find(w, text).singleOrNull()?.third?.screen
        assertEquals(null, target("Zzyvaro signs a contract."))
        val ctx = GenCtx(w, Rng.of("linkgrow"))
        fun join(handle: String, ca: Double) = PlayerGen.generate(ctx, "hok", null, "KR", 20, ca).also { it.handle = handle; it.ca = ca }
        val first = join("Zzyvaro", 60.0)
        assertEquals("a new player's page", Screen.Player(first.id), target("Zzyvaro signs a contract."))
        join("Zzyvaro", 50.0)
        assertEquals("the better known of two", Screen.Player(first.id), target("Zzyvaro signs a contract."))
        val star = join("Zzyvaro", 80.0)
        assertEquals("the better known of two", Screen.Player(star.id), target("Zzyvaro signs a contract."))
        assertEquals("the one the page names", Screen.Player(first.id), Links.find(w, "Zzyvaro in for someone at Mid Lane", people = listOf(first.id)).singleOrNull()?.third?.screen)
        val club = w.teams.first { it.active && it.leagueId >= 0 && it.parentId < 0 }
        club.short = "ZQ"; Links.forget()
        assertEquals("a tag of two letters is no name by itself", null, target("Head coach, ZQ"))
        assertEquals("the club the page names", Screen.Team(club.id), Links.find(w, "Head coach, ZQ", clubs = listOf(club.id)).singleOrNull()?.third?.screen)
        val league = w.leagues[club.leagueId]
        val tag = league.short; league.short = "QZ"; Links.forget()
        assertEquals("a league's tag of two letters is no name by itself", null, target("promotion and relegation with QZ"))
        val event = Links.find(w, "promotion and relegation with QZ", leagues = listOf(league.id)).singleOrNull()?.third?.screen as? Screen.Comp
        assertEquals("the league the page names", league.id, event?.let { w.comps[it.id].leagueId })
        league.short = tag
        club.name = "Quorbix Nine"
        Links.forget()
        assertEquals("a renamed club", Screen.Team(club.id), target("Quorbix Nine win the final."))
        // An amateur club gets a record when its page is opened: its name leads there from then on.
        assertEquals(null, target("Vuldrax Harbour win the amateur league."))
        val org = Org(w.orgs.size, "Vuldrax Harbour", "VDX", "KR", "KR").also { w.orgs.add(it) }
        val amateurs = Team(w.teams.size, org.id, "hok", org.name, org.short, "KR", active = false, country = "KR").also { w.teams.add(it); org.teams.add(it.id) }
        assertEquals("an amateur club's page", Screen.Team(amateurs.id), target("Vuldrax Harbour win the amateur league."))
        // The same names as an index read afresh.
        val texts = w.news.map { it.title + " " + it.body } + w.players.takeLast(300).map { "${it.handle} (${w.teams.getOrNull(it.teamId)?.name})" }
        val grown = texts.map { t -> Links.find(w, t).map { Triple(it.first, it.second, it.third.screen) } }
        Links.forget()
        assertEquals(texts.map { t -> Links.find(w, t).map { Triple(it.first, it.second, it.third.screen) } }, grown)
    }
}
