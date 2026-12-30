package dev.uem.em.persist

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.encoding.Decoder
import java.util.concurrent.ConcurrentHashMap

/**
 * Decoding a save creates a new String for every string in it: a 12-season world held about 2.4 million strings in
 * memory, most of them copies of the same ids and keys ("lol", "lol-ahri", "signed", team and character ids). This
 * wrapper hands every short string decoded through it to one shared instance, which cuts the memory a long career
 * needs on the phone by about a hundred megabytes. Long texts (news, messages) are left as they are.
 */
@OptIn(ExperimentalSerializationApi::class)
class Interner {
    private val pool = ConcurrentHashMap<String, String>(1 shl 14)
    fun intern(s: String): String = if (s.length > MAX) s else pool[s] ?: pool.putIfAbsent(s, s) ?: s

    /** Maps go to protobuf's own map decoding (it recognises the map deserializer itself); see [internKeys]. */
    fun <T> wrap(d: DeserializationStrategy<T>): DeserializationStrategy<T> {
        val desc = d.descriptor
        if (desc.kind == kotlinx.serialization.descriptors.StructureKind.MAP || d is dev.uem.em.model.UniqueStrings) return d
        // Primitive arrays and numeric lists cannot contain repeated strings. Keep protobuf's fast paths.
        if (desc.kind == kotlinx.serialization.descriptors.StructureKind.LIST && desc.elementsCount == 1) {
            val kind = desc.getElementDescriptor(0).kind
            if (kind is kotlinx.serialization.descriptors.PrimitiveKind && kind != kotlinx.serialization.descriptors.PrimitiveKind.STRING) return d
        }
        return Deser(d)
    }

    /** A map with its string keys shared (maps are decoded without the wrapper). */
    fun <V> internKeys(m: MutableMap<String, V>): MutableMap<String, V> {
        if (m.isEmpty()) return m
        val out = LinkedHashMap<String, V>(maxOf(4, m.size * 4 / 3 + 1))
        for ((k, v) in m) out[intern(k)] = v
        return out
    }

    private inner class Deser<T>(val d: DeserializationStrategy<T>) : DeserializationStrategy<T> {
        override val descriptor: SerialDescriptor get() = d.descriptor
        override fun deserialize(decoder: Decoder): T = d.deserialize(Dec(decoder))
    }

    private inner class Dec(val d: Decoder) : Decoder by d {
        override fun decodeString(): String = intern(d.decodeString())
        override fun beginStructure(descriptor: SerialDescriptor): CompositeDecoder = Comp(d.beginStructure(descriptor))
        override fun decodeInline(descriptor: SerialDescriptor): Decoder = Dec(d.decodeInline(descriptor))
        override fun <T> decodeSerializableValue(deserializer: DeserializationStrategy<T>): T =
            if (deserializer.descriptor.kind == kotlinx.serialization.descriptors.StructureKind.MAP) d.decodeSerializableValue(deserializer) else deserializer.deserialize(this)
    }

    private inner class Comp(val c: CompositeDecoder) : CompositeDecoder by c {
        override fun decodeStringElement(descriptor: SerialDescriptor, index: Int): String = intern(c.decodeStringElement(descriptor, index))
        override fun <T> decodeSerializableElement(descriptor: SerialDescriptor, index: Int, deserializer: DeserializationStrategy<T>, previousValue: T?): T =
            c.decodeSerializableElement(descriptor, index, wrap(deserializer), previousValue)
        override fun <T : Any> decodeNullableSerializableElement(descriptor: SerialDescriptor, index: Int, deserializer: DeserializationStrategy<T?>, previousValue: T?): T? =
            c.decodeNullableSerializableElement(descriptor, index, wrap(deserializer), previousValue)
    }

    /** Share repeated player and team keys after the protobuf library read a save or a part of one ([Wire] shares them as it reads). */
    fun players(w: dev.uem.em.model.World) {
        // Protobuf decodes maps itself, so it bypasses Dec.decodeString. Share the
        // repeated character, map and style IDs but keep order and each team's own stats.
        for (team in w.teams) {
            team.scrimStats.internKeys(::intern)
            team.shown.internKeys(::intern)
        }
        for (p in w.players) {
            p.roles = dev.uem.em.model.RoleLists.of(p.roles)
            p.profTitle = compact(p.profTitle); p.profRole = compact(p.profRole); p.profChar = compact(p.profChar)
            p.profMap = compact(p.profMap); p.profWeapon = compact(p.profWeapon)
        }
    }

    /** A proficiency map as a compact [dev.uem.em.model.StrDoubleMap] with shared keys. */
    private fun compact(m: MutableMap<String, Double>): MutableMap<String, Double> =
        dev.uem.em.model.StrDoubleMap.of(m).also { it.internKeys(::intern); it.trim() }

    companion object { const val MAX = 40 }
}
