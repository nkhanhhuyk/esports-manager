package dev.uem.em.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.protobuf.ProtoBuf

/*
 * News and solo queue weekly snapshots from two or more seasons ago, packed inside the save (see [Blob]): a 2047 world
 * kept 28,000 news items (17 MB) and 7,300 weekly ladders (11 MB) in memory for pages that show one item or one season
 * at a time. They are moved, oldest first, when a season ends and when an older save loads; nothing is deleted.
 */

/** A run of old news ([count] items, oldest first), packed. */
@Serializable
class NewsBlock(val count: Int, val firstDay: Int, val lastDay: Int, val bytes: ByteArray)

/** One game's solo queue weeks of one season, packed. */
@Serializable
class SoloPack(val titleId: String, val season: Int, val count: Int, val bytes: ByteArray)

/**
 * Every news item has one number for good (its place in the whole history, oldest first): packed items first, then
 * [World.news]. Pages read items through [at] and [count], so links to old news keep working once they are packed.
 */
@OptIn(ExperimentalSerializationApi::class)
object NewsArchive {
    /** Items per packed block. */
    private const val BLOCK = 500
    private val ser = ListSerializer(News.serializer())
    private val cache = object : LinkedHashMap<NewsBlock, List<News>>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<NewsBlock, List<News>>?) = size > 3
    }

    fun archived(w: World): Int { var n = 0; for (b in w.newsArchive) n += b.count; return n }

    /** Number of news items ever written. */
    fun count(w: World): Int = archived(w) + w.news.size

    /** The news item with this number (null if there is none). */
    fun at(w: World, index: Int): News? {
        if (index < 0) return null
        var i = index
        val blocks = w.newsArchive
        for (b in blocks) {
            if (i < b.count) return items(b).getOrNull(i)
            i -= b.count
        }
        return w.news.getOrNull(i)
    }

    private fun items(b: NewsBlock): List<News> {
        synchronized(cache) { cache[b]?.let { return it } }
        val list = try { ProtoBuf.decodeFromByteArray(ser, Blob.decompress(b.bytes)) } catch (e: Exception) { emptyList() }
        synchronized(cache) { cache[b] = list }
        return list
    }

    /** Moves the news from two or more seasons ago into packed blocks (a season's end, an older save loading). */
    fun packOld(w: World): Int {
        val cutoff = dev.uem.em.comp.Season.endDay(w.season - 2)
        val live = w.news
        var n = 0
        while (n < live.size && live[n].day <= cutoff) n++
        if (n == 0) return 0
        val blocks = ArrayList(w.newsArchive)
        var at = 0
        while (at < n) {
            val part = ArrayList(live.subList(at, minOf(n, at + BLOCK)))
            blocks.add(NewsBlock(part.size, part.first().day, part.last().day, Blob.compress(ProtoBuf.encodeToByteArray(ser, part))))
            at += part.size
        }
        // New lists, each replaced at once (pages reading meanwhile see one or the other, never a list being changed).
        val rest = ArrayList<News>(maxOf(16, (live.size - n) * 5 / 4)).also { it.addAll(live.subList(n, live.size)) }
        w.newsArchive = blocks
        w.news = rest
        return n
    }

    fun clear() { synchronized(cache) { cache.clear() } }
}

/** Solo queue weeks: this season's and last season's in [World.soloWeeks], older seasons packed per game and season. */
@OptIn(ExperimentalSerializationApi::class)
object SoloArchive {
    private val ser = ListSerializer(SoloWeek.serializer())
    private val cache = object : LinkedHashMap<SoloPack, List<SoloWeek>>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<SoloPack, List<SoloWeek>>?) = size > 4
    }

    /** Seasons with weekly snapshots of a game (any order). */
    fun seasons(w: World, titleId: String): Set<Int> {
        val out = HashSet<Int>()
        for (p in w.soloArchive) if (p.titleId == titleId) out.add(p.season)
        for (s in w.soloWeeks) if (s.titleId == titleId) out.add(s.season)
        return out
    }

    /** A game's weekly snapshots of one season. */
    fun weeks(w: World, titleId: String, season: Int): List<SoloWeek> {
        val live = w.soloWeeks.filter { it.titleId == titleId && it.season == season }
        if (live.isNotEmpty()) return live
        val p = w.soloArchive.firstOrNull { it.titleId == titleId && it.season == season } ?: return emptyList()
        synchronized(cache) { cache[p]?.let { return it } }
        val list = try { ProtoBuf.decodeFromByteArray(ser, Blob.decompress(p.bytes)) } catch (e: Exception) { emptyList() }
        synchronized(cache) { cache[p] = list }
        return list
    }

    /** A week's ladder cut to its best [n] entries (with their servers). */
    fun top(s: SoloWeek, n: Int): SoloWeek {
        if (s.ids.size <= n) return s
        val sv = (0 until n).map { s.server(it) }
        val names = sv.distinct()
        return SoloWeek(s.titleId, s.season, s.week, s.day, s.ids.copyOf(n), s.mmr.copyOf(n), s.games.copyOf(n), s.wins.copyOf(n), s.delta.copyOf(n), s.teams.copyOf(n), emptyList(), names, sv.map { names.indexOf(it) }.toIntArray())
    }

    /** Moves the weeks of seasons two or more back into packs (a season's end, an older save loading). */
    fun packOld(w: World): Int {
        val old = w.soloWeeks.filter { it.season <= w.season - 2 }
        if (old.isEmpty()) return 0
        val packs = ArrayList(w.soloArchive)
        // Seasons before the last keep each week's top 30 (as the weekly snapshot does for them).
        for ((key, weeks0) in old.groupBy { it.titleId to it.season }) {
            val weeks = weeks0.map { top(it, 30) }
            // A season already packed (never expected) keeps its pack; these weeks go into a second one.
            packs.add(SoloPack(key.first, key.second, weeks.size, Blob.compress(ProtoBuf.encodeToByteArray(ser, weeks))))
        }
        val rest = ArrayList(w.soloWeeks.filter { it.season > w.season - 2 })
        w.soloArchive = packs
        w.soloWeeks = rest
        return old.size
    }

    fun clear() { synchronized(cache) { cache.clear() } }
}

/** One game's national squad selections of one calendar year (every recorded nation's), packed; [teams] holds each squad's team, in order. */
@Serializable
class SquadPack(val titleId: String, val year: Int, val count: Int, val teams: IntArray, val bytes: ByteArray)

/**
 * National squad selections: this year's and last year's in [World.squads], older years packed per game and year in
 * [World.squadArchive] (a 2047 career names about 590 squads a year: about 1 MB a year as they are, 60 KB packed).
 * Nothing is deleted (until 17 Dec 2026 selections older than two years were dropped); pages read every year through
 * [years], [of] and [all].
 */
@OptIn(ExperimentalSerializationApi::class)
object SquadArchive {
    private val ser = ListSerializer(SquadPick.serializer())
    private val cache = object : LinkedHashMap<SquadPack, List<SquadPick>>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<SquadPack, List<SquadPick>>?) = size > 8
    }

    private fun picks(p: SquadPack): List<SquadPick> {
        synchronized(cache) { cache[p]?.let { return it } }
        val list = try { ProtoBuf.decodeFromByteArray(ser, Blob.decompress(p.bytes)) } catch (e: Exception) { emptyList() }
        synchronized(cache) { cache[p] = list }
        return list
    }

    private fun year(sp: SquadPick) = dev.uem.em.core.Dates.year(sp.day)

    /** Years in which this national team named squads (kept or packed), latest first. */
    fun years(w: World, teamId: Int): List<Int> {
        val out = java.util.TreeSet<Int>()
        for (p in w.squadArchive) if (teamId in p.teams) out.add(p.year)
        for (sp in w.squads) if (sp.teamId == teamId) out.add(year(sp))
        return out.descendingSet().toList()
    }

    /** This national team's squads named in [year], in the order they were named. */
    fun of(w: World, teamId: Int, year: Int): List<SquadPick> {
        val out = ArrayList<SquadPick>()
        for (p in w.squadArchive) if (p.year == year && teamId in p.teams) picks(p).filterTo(out) { it.teamId == teamId }
        for (sp in w.squads) if (sp.teamId == teamId && year(sp) == year) out.add(sp)
        out.sortBy { it.day }
        return out
    }

    /** Every squad of a game with this person on its coaching staff, oldest first. */
    fun coachedBy(w: World, staffId: Int, titleId: String): List<SquadPick> {
        val out = ArrayList<SquadPick>()
        for (p in w.squadArchive) if (p.titleId == titleId) picks(p).filterTo(out) { staffId in it.coaches }
        for (sp in w.squads) if (sp.titleId == titleId && staffId in sp.coaches) out.add(sp)
        out.sortBy { it.day }
        return out
    }

    /** Every squad this national team named, oldest first. */
    fun all(w: World, teamId: Int): List<SquadPick> = years(w, teamId).asReversed().flatMap { of(w, teamId, it) }

    /** Moves the squads named two or more years before the season into packs (a season's end, an older save loading). */
    fun packOld(w: World): Int {
        val last = w.season - 2
        val old = w.squads.filter { year(it) <= last }
        if (old.isEmpty()) return 0
        val packs = ArrayList(w.squadArchive)
        for ((key, list) in old.groupBy { it.titleId to year(it) })
            packs.add(SquadPack(key.first, key.second, list.size, IntArray(list.size) { list[it].teamId }, Blob.compress(ProtoBuf.encodeToByteArray(ser, list))))
        w.squadArchive = packs
        w.squads.removeAll { year(it) <= last }
        return old.size
    }

    fun clear() { synchronized(cache) { cache.clear() } }
}
