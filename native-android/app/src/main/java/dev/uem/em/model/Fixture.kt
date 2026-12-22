package dev.uem.em.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.nio.ByteBuffer

/** Original wire layout. Keep field order, serial name and defaults stable for both save formats. */
@Serializable
@SerialName("dev.uem.em.model.Fixture")
internal class FixtureRow(
    val id: Int, val compId: Int, val stageIdx: Int, val titleId: String,
    var day: Int, val a: Int, val b: Int, val bestOf: Int, val round: Int = 0, val group: Int = 0,
    val nodeId: String = "", var done: Boolean = false, var winner: Int = -1,
    var scoreA: Int = 0, var scoreB: Int = 0, var mvp: Int = -1, var page: Int = -1,
    var winnerOdds: Int = 0,
)

/**
 * Keep identity and the fields used to filter the calendar resident. In a completed match, the
 * remaining numbers can share a mapped page. Read one number without allocating a match. Editing
 * a result restores only that row. Box retention can move a report without restoring even that.
 */
@Serializable(with = FixtureSerializer::class)
class Fixture internal constructor(row: FixtureRow) {
    constructor(
        id: Int, compId: Int, stageIdx: Int, titleId: String, day: Int, a: Int, b: Int, bestOf: Int,
        round: Int = 0, group: Int = 0, nodeId: String = "", done: Boolean = false, winner: Int = -1,
        scoreA: Int = 0, scoreB: Int = 0, mvp: Int = -1, page: Int = -1, winnerOdds: Int = 0,
    ) : this(FixtureRow(id, compId, stageIdx, titleId, day, a, b, bestOf, round, group, nodeId, done,
        winner, scoreA, scoreB, mvp, page, winnerOdds))

    val id = row.id
    val compId = row.compId
    val titleId = row.titleId
    val nodeId = row.nodeId
    var day = row.day
    /** Box-score page, or -1 for in memory / none. */
    var page = row.page
    private var start = 0
    private var block: HistorySlice? = null
    @Volatile private var live: FixtureRow? = row

    internal val mapped get() = live == null
    private fun field(i: Int) = block!!.int(start + i * 4)
    val stageIdx get() = live?.stageIdx ?: field(0)
    val a get() = live?.a ?: field(1)
    val b get() = live?.b ?: field(2)
    val bestOf get() = live?.bestOf ?: field(3)
    val round get() = live?.round ?: field(4)
    val group get() = live?.group ?: field(5)
    var done: Boolean
        get() = live?.done ?: true
        set(value) { edit().done = value }
    var winner: Int
        get() = live?.winner ?: field(6)
        set(value) { edit().winner = value }
    var scoreA: Int
        get() = live?.scoreA ?: field(7)
        set(value) { edit().scoreA = value }
    var scoreB: Int
        get() = live?.scoreB ?: field(8)
        set(value) { edit().scoreB = value }
    var mvp: Int
        get() = live?.mvp ?: field(9)
        set(value) { edit().mvp = value }
    /** Pre-series Elo expectation of eventual winner per thousand. Zero for older results. */
    var winnerOdds: Int
        get() = live?.winnerOdds ?: field(10)
        set(value) { edit().winnerOdds = value }

    val teams get() = intArrayOf(a, b)

    internal fun wire() = FixtureRow(id, compId, stageIdx, titleId, day, a, b, bestOf, round,
        group, nodeId, done, winner, scoreA, scoreB, mvp, page, winnerOdds)

    private fun edit() = live ?: wire().also { live = it }

    internal companion object {
        private const val WIDTH = 11 * 4

        fun archive(w: World, batch: HistoryBatch) {
            val group = ArrayList<Fixture>(4096)
            fun submit() {
                if (group.isEmpty()) return
                val targets = group.toTypedArray()
                group.clear()
                val bytes = ByteBuffer.allocate(targets.size * WIDTH)
                for (f in targets) {
                    bytes.putInt(f.stageIdx).putInt(f.a).putInt(f.b).putInt(f.bestOf).putInt(f.round)
                    bytes.putInt(f.group).putInt(f.winner).putInt(f.scoreA).putInt(f.scoreB)
                    bytes.putInt(f.mvp).putInt(f.winnerOdds)
                }
                batch.offer(bytes.array()) { slice ->
                    for ((i, f) in targets.withIndex()) {
                        f.start = i * WIDTH
                        f.block = slice
                        f.live = null
                    }
                }
            }
            for (f in w.fixtures) {
                if (batch.unavailable != null) return
                if (f.mapped || !f.done || f.day >= w.day - 7) continue
                group.add(f)
                if (group.size == 4096) submit()
            }
            submit()
        }
    }
}

object FixtureSerializer : KSerializer<Fixture> {
    private val plain = FixtureRow.serializer()
    override val descriptor get() = plain.descriptor
    override fun serialize(encoder: Encoder, value: Fixture) = plain.serialize(encoder, value.wire())
    override fun deserialize(decoder: Decoder) = Fixture(plain.deserialize(decoder))
}
