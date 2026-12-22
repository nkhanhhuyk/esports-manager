package dev.uem.em.model

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.util.RandomAccess

/**
 * Transfers are immutable. Keep their stable indices, with one offset per row, one pooled
 * string per kind and one season number per run. Non-chronological imports keep file order.
 * No disk handles or cache shared across careers. Only requested rows become objects.
 */
class TransferLog : AbstractMutableList<Transfer>(), RandomAccess {
    private class Run(val year:Int,val start:Int) {
        private var data=VarOut(256)
        @Volatile private var frozen: FrozenRows? = null
        val bytes get() = frozenBytes + data.n
        private var frozenBytes = 0

        fun archive(batch: HistoryBatch) {
            if (frozen != null || batch.unavailable != null) return
            val packed = FrozenRows(offsets.copyOf(n), data.bytes())
            packed.archive(batch) {
                frozenBytes = data.n
                frozen = it
                data = VarOut(0)
                offsets = EMPTY_INTS
            }
        }
        fun reader(index: Int): VarIn {
            val a = data.a
            val o = offsets
            val table = frozen
            return if (table == null) VarIn(a, o[index]) else table.reader(table.offset(index))
        }
        var offsets=IntArray(16)
        var n=0
        fun add(x:Transfer,kind:Int) {
            if (n==offsets.size) offsets=offsets.copyOf(n*2)
            offsets[n++]=data.n
            data.int(x.day)
            data.int(x.playerId)
            data.int(x.fromTeam)
            data.int(x.toTeam)
            data.int(kind)
            if (VarOut.wholeNumber(x.fee)) {
                data.int(0)
                data.long(x.fee.toLong())
            } else {
                data.int(1)
                data.double(x.fee)
            }
        }
        fun read(index:Int,kinds:List<String>):Transfer {
            val input=reader(index)
            val day=input.int()
            val player=input.int()
            val from=input.int()
            val to=input.int()
            val kind=kinds[input.int()]
            val fee=if (input.int()==0) input.long().toDouble() else input.double()
            return Transfer(day,year,player,from,to,fee,kind)
        }
    }
    private val runs=ArrayList<Run>()
    private val kinds=ArrayList<String>()
    override var size=0
        private set
    internal val payloadBytes get()=runs.sumOf { it.bytes+it.n*4 }
    internal fun archive(batch: HistoryBatch) {
        // Only the tail run can still receive new deals.
        for (i in 0 until runs.lastIndex) runs[i].archive(batch)
    }
    val firstSeason get()=runs.minOfOrNull { it.year }
    fun season(year:Int):Sequence<Transfer> = sequence {
        for (run in runs) if (run.year==year) for (i in 0 until run.n) yield(run.read(i,kinds))
    }
    /** Check packed IDs first. Only materialise moves needed by the open player or club page. */
    internal fun matching(id: Int, byPlayer: Boolean): List<Transfer> = buildList {
        for (run in runs) for (i in 0 until run.n) {
            val row = run.reader(i)
            row.int() // day
            val player = row.int()
            val match = if (byPlayer) player == id else row.int() == id || row.int() == id
            if (match) add(run.read(i, kinds))
        }
    }
    override fun get(index:Int):Transfer {
        if (index !in 0 until size) throw IndexOutOfBoundsException(index.toString())
        val tail=runs.last()
        val run=if (index>=tail.start) tail else {
            val found=runs.binarySearchBy(index) { it.start }
            runs[if (found<0) -found-2 else found]
        }
        return run.read(index-run.start,kinds)
    }
    private fun append(x:Transfer) {
        val run=runs.lastOrNull()?.takeIf { it.year==x.season } ?: Run(x.season,size).also { runs.add(it) }
        val k=kinds.indexOf(x.kind)
        run.add(x,if (k<0) { kinds.add(x.kind); kinds.lastIndex } else k)
        size++
    }
    override fun clear() { runs.clear(); kinds.clear(); size=0; modCount++ }
    // Gameplay appends. Preserve the full mutable-list API for editors and import tools.
    private fun replace(rows:List<Transfer>) {
        clear()
        for (x in rows) append(x)
    }
    override fun add(index:Int,element:Transfer) {
        if (index==size) { append(element); modCount++ }
        else replace(toMutableList().apply { add(index,element) })
    }
    override fun set(index:Int,element:Transfer):Transfer {
        val before=modCount
        val rows=toMutableList()
        val old=rows.set(index,element)
        replace(rows)
        modCount=before
        return old
    }
    override fun removeAt(index:Int):Transfer {
        val rows=toMutableList()
        val old=rows.removeAt(index)
        replace(rows)
        return old
    }
}

fun List<Transfer>.inSeason(year:Int):Sequence<Transfer> =
    if (this is TransferLog) season(year) else asSequence().filter { it.season==year }

internal fun List<Transfer>.forPlayer(id: Int) =
    if (this is TransferLog) matching(id, true) else filter { it.playerId == id }

internal fun List<Transfer>.forTeam(id: Int) =
    if (this is TransferLog) matching(id, false) else filter { it.fromTeam == id || it.toTeam == id }

/** Switching esports does not move an earlier deal to the player's new game. */
internal fun Transfer.gameAtMove(w: World): String {
    val club = w.teams.getOrNull(toTeam) ?: w.teams.getOrNull(fromTeam)
    if (club != null) return club.titleId
    val p = w.players[playerId]
    return p.path?.gameChange?.takeIf { day < it.day }?.from ?: p.titleId
}

object TransferLogSerializer : KSerializer<MutableList<Transfer>> {
    private val plain=ListSerializer(Transfer.serializer())
    override val descriptor get()=plain.descriptor
    override fun serialize(encoder:Encoder,value:MutableList<Transfer>)=encoder.encodeSerializableValue(plain,value)
    override fun deserialize(decoder:Decoder):MutableList<Transfer> =
        TransferLog().apply { addAll(decoder.decodeSerializableValue(plain)) }
}
