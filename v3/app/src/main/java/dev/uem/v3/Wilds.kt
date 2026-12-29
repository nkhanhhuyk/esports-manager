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
    CRAB("Reefclaw",72,"Gold and recovery",0xfff4947b),
    TOAD("Copper toad",73,"Recovery and mana",0xffbe8a36),
    FINCH("Lantern finch",54,"Recovery and vision",0xfff1d4a1),
    WOLF("Mist prowler",79,"Recovery and gold",0xffbfbbfb),
    LYNX("Dusk lynx",66,"Recovery and gold",0xfffda2bf),
    BEETLE("Pearl beetle",69,"Protective shell",0xff85fcce),
    EEL("Ink eel",61,"Recovery and mana",0xff868fff),
    YAK("Slate yak",81,"Protective shell",0xffc2e8ed),
    BRIAR("Cinder thorn",98,"Attack and recovery",0xfff8a069),
    WELL("Cloud well",91,"Mana flow and protective shell",0xff7beeff),
    GULL("Dawn gull",82,"Reveal the river approach",0xff99ffc4),
    PIKE("Flash pike",95,"Advance both lane fronts with a short surge",0xffffd77b),
    TURTLE("Plateback",101,"Team shield",0xffa6f283),
    OTTER("Mist runner",90,"Gold for every teammate",0xffe1ae84),
    SWARM("Shard swarm",113,"Empower waves and restore mana",0xff97eefb),
    BELL("Bell of frost",121,"Slow the opposing team",0xff9cd3ff),
    TEMPEST("Vortex ray",159,"Damage and a scouting window",0xff85f5ff),
    HYDRA("Winter crown",248,"Wave power and team shields",0xff6594ff);

    val buff get()=this==EMBER || this==SPRING || this==BRIAR || this==WELL

    companion object {
        val packs=arrayOf(MOTH,BOAR,CRAB,TOAD,FINCH,WOLF,LYNX,BEETLE,EEL,YAK)
        val buffs=arrayOf(EMBER,SPRING,BRIAR,WELL)
        val river=arrayOf(GULL,PIKE,TURTLE,OTTER)
        val minor=arrayOf(BROOD,SWARM,BELL,RAM)
        val major=arrayOf(FLARE,STONE,RAIN,TEMPEST)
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
internal class Formation(private val sturdy:Boolean=false) {
    val total get()=hp.sum()
    val hp=IntArray(5)
    var front=0
        private set
    fun reset() {
        front=0
        for (i in hp.indices) hp[i]=if(sturdy) (if(i<3) 48 else 32) else if(i<3) 30 else 19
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
