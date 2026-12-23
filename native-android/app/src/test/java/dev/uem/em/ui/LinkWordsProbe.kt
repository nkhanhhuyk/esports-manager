package dev.uem.em.ui

import dev.uem.em.TestData
import dev.uem.em.game.BoxStore
import dev.uem.em.mgmt.Social
import dev.uem.em.model.NewsArchive
import dev.uem.em.persist.SaveStore
import dev.uem.em.titles.Catalogue
import org.junit.Assume
import org.junit.Test
import java.io.File

/**
 * Which words of a career's news, messages and social posts open a player's page, most frequent first: an ordinary word
 * of the game's own sentences there ("beat", "Will") belongs in data/Words.kt. The whole list goes to build/link-words.txt.
 * Opt-in: UEM_WORDS=<folder of a save "slot1">.
 */
class LinkWordsProbe {
    @Test
    fun words() {
        val src = System.getenv("UEM_WORDS"); Assume.assumeTrue(src != null)
        TestData.init(); BoxStore.clear()
        val dir = File("build/link-words").apply { deleteRecursively(); mkdirs() }
        File(src!!).copyRecursively(dir, overwrite = true)
        val store = SaveStore(dir); BoxStore.store = store.pages()
        try {
            val w = store.load("slot1")
            Catalogue.applyCustom(w); dev.uem.em.mgmt.Economy.ensureSetup(w, TestData.source)
            val texts = ArrayList<String>()
            for (i in 0 until NewsArchive.count(w)) NewsArchive.at(w, i)?.let { texts.add(it.title); texts.add(it.body) }
            val news = texts.size
            for (m in w.inbox) { texts.add(m.subject); texts.add(m.body) }
            val mail = texts.size
            for (id in w.titles) for (p in Social.feed(w, id)) { p.title?.let { texts.add(it) }; texts.add(p.text); p.comments.forEach { c -> texts.add(c.text); c.replies.forEach { texts.add(it.text) } } }
            val seen = HashMap<String, IntArray>(); val at = HashMap<String, String>()
            texts.forEachIndexed { i, t ->
                for ((a, b, target) in Links.find(w, t)) {
                    if (target !is Links.P) continue
                    val word = t.substring(a, b)
                    seen.getOrPut(word) { IntArray(3) }[if (i < news) 0 else if (i < mail) 1 else 2]++
                    at.putIfAbsent(word, t.substring(maxOf(0, a - 30), minOf(t.length, b + 40)).replace('\n', ' '))
                }
            }
            // For scripts/qa/text_lint.py (wrong plurals, values not filled in, doubled words …).
            File("build/career-texts.txt").writeText(texts.withIndex().filter { it.value.isNotBlank() }.joinToString("\n") { (i, t) -> "${if (i < news) "news" else if (i < mail) "message" else "post"}\t${t.replace('\n', '⏎').replace('\t', ' ')}" })
            println("${news / 2} news items, ${(mail - news) / 2} messages, ${texts.size - mail} social texts; ${seen.size} different player links")
            val lines = seen.entries.sortedByDescending { it.value.sum() }.map { (word, n) -> "${n.joinToString("/")}  $word  | ${at[word]}" }
            File("build/link-words.txt").writeText(lines.joinToString("\n"))
            lines.take(40).forEach { println(it) }
        } finally { BoxStore.store = null; BoxStore.clear() }
    }
}
