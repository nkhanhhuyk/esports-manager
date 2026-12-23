package dev.uem.em

import dev.uem.em.core.Dates
import dev.uem.em.game.Advance
import dev.uem.em.game.BoxStore
import dev.uem.em.mgmt.Economy
import dev.uem.em.model.Competition
import dev.uem.em.model.News
import dev.uem.em.model.Org
import dev.uem.em.model.Player
import dev.uem.em.model.Staff
import dev.uem.em.model.Team
import dev.uem.em.model.World
import dev.uem.em.persist.SaveStore
import dev.uem.em.titles.Catalogue
import kotlinx.serialization.KSerializer
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.Assume
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * Opt-in (`UEM_SAME=<folder with a career>`, `UEM_SAME_SLOT`, `UEM_SAME_DAYS` 98, `UEM_SAME_STEP` 14): plays a copy of a
 * career on and prints a fingerprint of the world's lists every few days. Two versions of the code that only store or
 * remember things differently must print the same lines; the first list that differs says where to look. When both
 * versions run at the same time, give each its own `UEM_SAME_NAME` (the folder of the copy).
 */
class SameWorldProbe {
    @Test
    fun fingerprints() {
        val src = System.getenv("UEM_SAME"); Assume.assumeTrue(src != null)
        TestData.init()
        val work = File("build/same-world${System.getenv("UEM_SAME_NAME")?.let { "-$it" } ?: ""}").apply { deleteRecursively(); mkdirs() }
        File(src!!).copyRecursively(work, overwrite = true)
        val store = SaveStore(work); BoxStore.clear(); BoxStore.store = store.pages()
        try {
            val w = store.load(System.getenv("UEM_SAME_SLOT") ?: "slot1")
            Catalogue.applyCustom(w); Economy.ensureSetup(w, TestData.source); w.simDetail = "fast"
            val days = System.getenv("UEM_SAME_DAYS")?.toIntOrNull() ?: 98
            val step = System.getenv("UEM_SAME_STEP")?.toIntOrNull() ?: 14
            println(line(w, 0))
            for (d in step..days step step) { Advance.run(w, step); println(line(w, d)) }
        } finally { BoxStore.store = null; BoxStore.clear(); work.deleteRecursively() }
    }

    private fun line(w: World, day: Int) = "SAME day $day (${Dates.format(w.day)}): " + listOf(
        print("players", w.players, Player.serializer()), print("teams", w.teams, Team.serializer()), print("organisations", w.orgs, Org.serializer()),
        print("staff", w.staff, Staff.serializer()), print("events", w.comps, Competition.serializer()), print("news", w.news, News.serializer()),
    ).joinToString(" · ")

    private fun <T> print(name: String, list: Iterable<T>, by: KSerializer<T>): String {
        val md = MessageDigest.getInstance("SHA-256"); var n = 0L
        for (x in list) ProtoBuf.encodeToByteArray(by, x).let { md.update(it); n += it.size }
        return "$name ${md.digest().take(4).joinToString("") { "%02x".format(it) }}/$n"
    }
}
