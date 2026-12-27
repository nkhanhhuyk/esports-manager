package dev.uem.v3

/** Timings use the compressed match clock (four ticks per second). */
enum class Creature(val title: String, val life: Int, val reward: String, val color: Long) {
    EMBER("Emberback",86,"+6 attack for 20s",0xffff803a),
    SPRING("Moonfin",85,"Faster mana and skills for 20s",0xff67d8ff),
    MOTH("Silkmoth",55,"Gold and recovery",0xffef9ade),
    BOAR("Briarhog",65,"Gold and recovery",0xffa7d95b),
    BROOD("Shellbrood",105,"Permanent wave damage",0xffd99bff),
    RAM("Breakhorn",155,"Structure damage for 20s",0xffffaa49),
    LEVIATHAN("Leviathan",215,"Empowered siege for 16s",0xff53f0b1),
    FLARE("Sunray",115,"Permanent attack",0xffff6f52),
    STONE("Ironray",125,"Permanent armour",0xfff8d871),
    RAIN("Mistray",110,"Team recovery and mana",0xff72daff),
    CRAB("Reefclaw",72,"Gold and recovery",0xfff4947b);

    companion object {
        val shoals = arrayOf(FLARE,STONE,RAIN)
        val vault = arrayOf(BROOD,RAM,LEVIATHAN)
        val camps = arrayOf(EMBER,SPRING,MOTH,BOAR)
        val route=arrayOf(EMBER,MOTH,BOAR,CRAB,SPRING,MOTH,BOAR,CRAB)
        val forest=intArrayOf(Battlefield.cell(8,13),Battlefield.cell(4,6),
            Battlefield.cell(8,8),Battlefield.cell(4,11),Battlefield.cell(14,16),
            Battlefield.cell(10,18),Battlefield.cell(17,18),Battlefield.cell(19,16))
        val nests = intArrayOf(Battlefield.cell(8,13), Battlefield.cell(14,16),
            Battlefield.cell(7,8), Battlefield.cell(21,18))
    }
}

/** Five separate bodies in one formation. A hit only hurts the living front target.
 * Reuse the same slots for the next wave, including in off-screen fixtures. */
internal class Formation {
    val hp=IntArray(5)
    var front=0
        private set
    fun reset() {
        front=0
        for (i in hp.indices) hp[i]=if (i<3) 30 else 19
    }
    fun take(amount: Int): Int {
        if (front==5) return 0
        val loss=minOf(amount,hp[front])
        hp[front]-=loss
        if (hp[front]==0) front++
        return loss
    }
    init { reset() }
}
