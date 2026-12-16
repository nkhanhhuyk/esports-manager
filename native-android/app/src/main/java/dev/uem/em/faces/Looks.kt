package dev.uem.em.faces

/**
 * How the world's peoples look in drawn faces (December 2026): about forty look profiles, each with its range of skin
 * tones (a person's tone lies anywhere between the profile's lightest and darkest), its natural hair colours, hair
 * textures (straight, wavy or curly, coily) and how common beards, baldness, early grey hair, freckles and dyed hair
 * are. Eyes, noses, mouths and head shapes are the same for everyone (no profile gets its "own" features), so what
 * makes a face is the person, not a stereotype.
 *
 * Every country and territory of the game (all 250 of GameData) has its own mix of profiles, and every name pool of
 * NameBank (107: the pool a person's names come from says more about their background than their passport: a
 * Korean-American's names come from the Asian-American pool, a Swede's from the Arabic one) has one too; the pool
 * comes first. The mixes are rough shares of the people of each place, not exact census figures.
 */
object Looks {
    /**
     * A look profile. [light] and [dark]: the range of skin tones; [hair]: natural hair colour groups ([HAIR]) and
     * their weights; [texture]: weights of straight, wavy/curly and coily hair; [beard]: how many men wear a beard or
     * moustache at a time; [bald] and [grey]: how early and how often men go bald and grey (1 = average); [freckles]:
     * the share with freckles; [dye]: how often a young man dyes his hair in a given period; [east]: the hairstyles
     * common in East and Southeast Asia (fringes, middle parts) weigh more.
     */
    class Profile(
        val id: String, val light: String, val dark: String, val hair: Map<String, Double>, val texture: DoubleArray,
        val beard: Double, val bald: Double = 1.0, val grey: Double = 1.0, val freckles: Double = 0.0, val dye: Double = 0.03,
        val east: Boolean = false,
    )

    /** Natural hair colours by group, a few shades each. */
    val HAIR: Map<String, List<String>> = mapOf(
        "black" to listOf("#15110f", "#1d1816", "#272421"),
        "darkbrown" to listOf("#2c1608", "#3d2314", "#33201a"),
        "brown" to listOf("#5a3825", "#6b4630", "#4f3020"),
        "lightbrown" to listOf("#8a6642", "#7d5b3b", "#9b774f"),
        "darkblonde" to listOf("#b08d5f", "#a3825a", "#bf9c6a"),
        "blonde" to listOf("#cc9966", "#d7bf91", "#e9c67b", "#e1c89c"),
        "red" to listOf("#b55239", "#9c4424", "#c2693c"),
    )

    /** Hair dyes young players wear now and then: platinum, bleached gold, silver, burgundy, copper, ash blue, pink. */
    val DYES = listOf("#e8e2d0", "#d9b25e", "#b0b6bf", "#7d2f35", "#a85c32", "#4b5d8c", "#c44d7a")

    private fun p(id: String, light: String, dark: String, hair: String, tex: String, beard: Double, bald: Double = 1.0, grey: Double = 1.0,
                  freckles: Double = 0.0, dye: Double = 0.03, east: Boolean = false) =
        Profile(id, light, dark, weights(hair), tex.split(',').map { it.trim().toDouble() }.toDoubleArray(), beard, bald, grey, freckles, dye, east)

    val PROFILES: Map<String, Profile> = listOf(
        // Europe
        p("nordic", "#fbe8de", "#edcfbd", "blonde:32,darkblonde:22,lightbrown:20,brown:14,darkbrown:8,red:4", "72,28,0", 0.45, 1.15, freckles = 0.12, dye = 0.04),
        p("celtic", "#fde9df", "#efd1c0", "brown:30,darkbrown:22,lightbrown:14,red:13,darkblonde:10,blonde:5,black:6", "55,45,0", 0.45, 1.1, freckles = 0.3, dye = 0.04),
        p("westeuro", "#f9e1d3", "#e4bea5", "brown:30,darkbrown:26,lightbrown:14,darkblonde:12,blonde:7,black:7,red:4", "55,45,0", 0.45, 1.15, freckles = 0.08, dye = 0.05),
        p("centraleuro", "#f8dfd0", "#e3bfa6", "brown:34,darkbrown:26,lightbrown:15,darkblonde:12,blonde:7,black:5,red:1", "62,38,0", 0.4, 1.05, freckles = 0.05, dye = 0.04),
        p("easteuro", "#f9e2d4", "#e6c3aa", "lightbrown:25,brown:30,darkblonde:16,blonde:10,darkbrown:14,black:3,red:2", "70,30,0", 0.35, 1.0, freckles = 0.06, dye = 0.04),
        p("baltic", "#fbe6db", "#ecccb9", "blonde:28,darkblonde:26,lightbrown:26,brown:14,red:3,darkbrown:3", "72,28,0", 0.35, 1.0, freckles = 0.1, dye = 0.04),
        p("iberian", "#f0cfb5", "#d1a17d", "darkbrown:46,black:30,brown:19,lightbrown:5", "42,58,0", 0.55, 1.1, freckles = 0.02, dye = 0.04),
        p("mediterranean", "#eecbb0", "#cd9b76", "darkbrown:46,black:36,brown:15,lightbrown:3", "38,62,0", 0.6, 1.1, dye = 0.04),
        p("balkan", "#f1d3bd", "#d4a784", "darkbrown:45,black:26,brown:24,lightbrown:5", "55,45,0", 0.5, 1.05, dye = 0.04),
        p("romani", "#d8aa84", "#9d6a48", "black:70,darkbrown:30", "35,65,0", 0.5, 1.0),
        p("jewish", "#f3d6c2", "#c99874", "darkbrown:45,black:30,brown:15,lightbrown:6,red:4", "30,60,10", 0.55, 1.15, freckles = 0.04),
        // The Caucasus, the Middle East and North Africa
        p("caucasus", "#ecc8ac", "#c99672", "black:56,darkbrown:40,brown:4", "45,55,0", 0.72, 1.15, grey = 1.2, dye = 0.02),
        p("turkish", "#eac5a5", "#c4906b", "black:50,darkbrown:40,brown:10", "50,50,0", 0.62, 1.05),
        p("levantine", "#e8c3a2", "#bd8862", "black:56,darkbrown:40,brown:4", "35,55,10", 0.7, 1.05),
        p("gulfarab", "#dcb08a", "#a3704e", "black:82,darkbrown:18", "35,50,15", 0.8, 0.95, dye = 0.02),
        p("persian", "#e7c1a0", "#bd8a64", "black:64,darkbrown:34,brown:2", "45,55,0", 0.7, 1.05, grey = 1.15),
        p("northafrican", "#dbae8a", "#9a6847", "black:76,darkbrown:24", "25,55,20", 0.6, 0.95),
        p("egyptian", "#d3a37e", "#8f5b3c", "black:85,darkbrown:15", "20,55,25", 0.62, 1.0),
        // Sub-Saharan Africa
        p("horn", "#a06a4d", "#5a3829", "black:100", "0,30,70", 0.45, 0.8),
        p("sahel", "#74483a", "#3e271f", "black:100", "0,8,92", 0.42, 0.75),
        p("westafrican", "#6f4434", "#3c251e", "black:100", "0,0,100", 0.35, 0.75, dye = 0.03),
        p("centralafrican", "#6c4232", "#3d2520", "black:100", "0,0,100", 0.35, 0.75),
        p("eastafrican", "#714636", "#3e2620", "black:100", "0,0,100", 0.35, 0.75),
        p("nilotic", "#573529", "#33201a", "black:100", "0,0,100", 0.3, 0.75),
        p("southernafrican", "#76493a", "#40281f", "black:100", "0,0,100", 0.35, 0.75),
        p("creole", "#c28d6a", "#7c4e36", "black:70,darkbrown:30", "15,45,40", 0.45, 0.9),
        p("malagasy", "#a8724f", "#5f3c2b", "black:90,darkbrown:10", "25,35,40", 0.3, 0.85),
        // South, Central and East Asia
        p("southasian_north", "#d5a680", "#92603e", "black:85,darkbrown:15", "55,45,0", 0.66, 1.1, grey = 1.2),
        p("southasian_south", "#a46c4a", "#5b3828", "black:95,darkbrown:5", "45,50,5", 0.6, 1.05, grey = 1.15),
        p("bengali", "#b98261", "#6e432e", "black:95,darkbrown:5", "50,50,0", 0.6, 1.0, grey = 1.1),
        p("himalayan", "#dfb38b", "#ad7d57", "black:95,darkbrown:5", "85,15,0", 0.25, 0.7, east = true),
        p("centralasian", "#eec9a8", "#c5956e", "black:72,darkbrown:26,brown:2", "75,25,0", 0.42, 0.9),
        p("mongolian", "#edc7a2", "#c7986d", "black:90,darkbrown:10", "95,5,0", 0.25, 0.7, east = true),
        p("eastasian", "#fbe2ca", "#e2b690", "black:74,darkbrown:26", "95,5,0", 0.12, 0.6, grey = 0.9, dye = 0.14, east = true),
        p("seasia_mainland", "#ebc39d", "#b28058", "black:85,darkbrown:15", "90,10,0", 0.15, 0.7, dye = 0.1, east = true),
        p("maritimesea", "#dcaf89", "#9e6b49", "black:88,darkbrown:12", "78,20,2", 0.18, 0.7, dye = 0.08, east = true),
        // Oceania
        p("polynesian", "#c38f62", "#845536", "black:85,darkbrown:15", "30,60,10", 0.45, 0.9),
        p("melanesian", "#714635", "#3e271f", "black:88,darkbrown:7,blonde:5", "0,15,85", 0.45, 0.8),
        p("micronesian", "#b9845d", "#7c4f33", "black:90,darkbrown:10", "40,50,10", 0.3, 0.8),
        p("aboriginal", "#704534", "#3d261e", "black:55,darkbrown:33,darkblonde:12", "0,60,40", 0.55, 0.9),
        // The Americas
        p("indigenous_americas", "#c98f63", "#8b5737", "black:95,darkbrown:5", "95,5,0", 0.12, 0.5),
        p("inuit", "#dfb38b", "#b28155", "black:95,darkbrown:5", "100,0,0", 0.15, 0.6),
        p("mestizo", "#e1b694", "#a06b48", "black:60,darkbrown:35,brown:5", "60,40,0", 0.38, 0.9),
        p("afrocaribbean", "#8b5741", "#45291f", "black:100", "0,10,90", 0.42, 0.8, dye = 0.04),
        p("caribbean_mixed", "#c99570", "#86563a", "black:70,darkbrown:30", "15,50,35", 0.42, 0.9, dye = 0.04),
        p("africanamerican", "#a46d50", "#4b2e23", "black:94,darkbrown:6", "0,10,90", 0.52, 0.85, dye = 0.05),
    ).associateBy { it.id }

    private fun lum(hex: String): Double {
        val c = hex.removePrefix("#").toInt(16)
        return 0.2126 * (c shr 16 and 255) + 0.7152 * (c shr 8 and 255) + 0.0722 * (c and 255)
    }

    /** Skin tones for the face editor: 24 from the lightest to the darkest of all the profiles' ranges. */
    val SKIN_SWATCHES: List<String> by lazy {
        val all = PROFILES.values.flatMap { listOf(it.light, FaceGen.mixHex(it.light, it.dark, 0.5), it.dark) }.map { it.lowercase() }.distinct().sortedByDescending { lum(it) }
        (0 until 24).map { all[it * (all.size - 1) / 23] }.distinct()
    }

    /** Hair colours for the face editor: the natural shades, the dyes and the greys. */
    val HAIR_SWATCHES: List<String> by lazy { (HAIR.values.flatten() + DYES + FaceGen.GREY_RAMP).map { it.lowercase() }.distinct() }

    /** "a:30,b:70" → weights. */
    fun weights(s: String): Map<String, Double> {
        val out = LinkedHashMap<String, Double>()
        for (part in s.split(',')) { val k = part.substringBefore(':').trim(); if (k.isNotEmpty()) out[k] = part.substringAfter(':').trim().toDouble() }
        return out
    }

    /**
     * Every country and territory (GameData's 250 codes): its people by look profile, in rough shares.
     * Multi-ethnic places have several (the United States, Brazil, Malaysia, Trinidad, Fiji, Suriname...).
     */
    private val COUNTRY_TEXT = """
        AD=iberian:85,westeuro:15
        AE=gulfarab:70,southasian_north:12,levantine:8,persian:5,egyptian:5
        AF=persian:40,southasian_north:35,centralasian:15,mongolian:10
        AG=afrocaribbean:87,caribbean_mixed:8,westeuro:3,southasian_north:2
        AI=afrocaribbean:85,caribbean_mixed:10,westeuro:5
        AL=balkan:98,mediterranean:2
        AM=caucasus:98,easteuro:1,persian:1
        AO=centralafrican:80,southernafrican:15,creole:3,iberian:2
        AQ=westeuro:40,easteuro:20,nordic:10,eastasian:15,mestizo:10,celtic:5
        AR=mediterranean:35,iberian:30,mestizo:25,indigenous_americas:4,easteuro:2,levantine:2,westeuro:2
        AS=polynesian:90,maritimesea:4,eastasian:3,westeuro:3
        AT=westeuro:55,centraleuro:30,balkan:6,turkish:4,easteuro:3,levantine:1,persian:1
        AU=westeuro:55,celtic:15,eastasian:9,mediterranean:5,southasian_north:5,maritimesea:3,aboriginal:3,levantine:2,polynesian:2,balkan:1
        AW=caribbean_mixed:60,mestizo:20,afrocaribbean:10,westeuro:10
        AX=nordic:100
        AZ=caucasus:85,persian:8,turkish:5,easteuro:2
        BA=balkan:100
        BB=afrocaribbean:90,caribbean_mixed:5,westeuro:3,southasian_north:2
        BD=bengali:97,himalayan:2,seasia_mainland:1
        BE=westeuro:82,northafrican:6,turkish:3,centralafrican:3,mediterranean:3,easteuro:2,iberian:1
        BF=sahel:50,westafrican:50
        BG=balkan:85,turkish:9,romani:6
        BH=gulfarab:70,southasian_north:15,persian:10,maritimesea:5
        BI=eastafrican:98,nilotic:2
        BJ=westafrican:97,sahel:3
        BL=westeuro:90,caribbean_mixed:5,afrocaribbean:5
        BM=afrocaribbean:53,westeuro:31,caribbean_mixed:9,iberian:4,celtic:3
        BN=maritimesea:85,eastasian:10,southasian_south:5
        BO=mestizo:50,indigenous_americas:40,iberian:8,afrocaribbean:1,westeuro:1
        BQ=caribbean_mixed:50,afrocaribbean:30,mestizo:10,westeuro:10
        BR=caribbean_mixed:35,iberian:25,mediterranean:15,afrocaribbean:12,westeuro:5,mestizo:4,eastasian:2,levantine:1,indigenous_americas:1
        BS=afrocaribbean:88,westeuro:7,caribbean_mixed:5
        BT=himalayan:75,southasian_north:25
        BV=nordic:100
        BW=southernafrican:97,creole:2,westeuro:1
        BY=easteuro:98,centraleuro:1,baltic:1
        BZ=mestizo:52,afrocaribbean:22,indigenous_americas:11,caribbean_mixed:8,westeuro:4,southasian_north:2,eastasian:1
        CA=westeuro:50,celtic:12,eastasian:8,southasian_north:7,easteuro:6,indigenous_americas:5,afrocaribbean:3,maritimesea:2,levantine:2,mediterranean:2,inuit:1,africanamerican:2
        CC=maritimesea:75,westeuro:25
        CD=centralafrican:95,nilotic:3,eastafrican:2
        CF=centralafrican:80,sahel:20
        CG=centralafrican:98,westafrican:2
        CH=westeuro:70,mediterranean:10,balkan:6,iberian:5,turkish:2,easteuro:2,centraleuro:2,northafrican:1,southasian_south:1,horn:1
        CI=westafrican:85,sahel:13,levantine:2
        CK=polynesian:85,westeuro:10,celtic:5
        CL=mestizo:55,iberian:30,indigenous_americas:9,westeuro:4,levantine:2
        CM=centralafrican:55,westafrican:30,sahel:15
        CN=eastasian:92,seasia_mainland:3,centralasian:2,himalayan:2,mongolian:1
        CO=mestizo:50,iberian:20,caribbean_mixed:15,afrocaribbean:9,indigenous_americas:4,levantine:2
        CR=mestizo:50,iberian:35,afrocaribbean:5,caribbean_mixed:5,indigenous_americas:2,westeuro:2,eastasian:1
        CU=iberian:58,caribbean_mixed:27,afrocaribbean:10,westeuro:4,eastasian:1
        CV=creole:70,westafrican:28,iberian:2
        CW=afrocaribbean:65,caribbean_mixed:20,westeuro:10,mestizo:5
        CX=eastasian:65,maritimesea:20,westeuro:15
        CY=mediterranean:75,turkish:18,levantine:4,easteuro:2,celtic:1
        CZ=centraleuro:94,easteuro:3,seasia_mainland:1,romani:1,westeuro:1
        DE=westeuro:75,easteuro:6,turkish:5,balkan:3,levantine:3,centraleuro:2,mediterranean:2,persian:1,westafrican:1,northafrican:1,seasia_mainland:1
        DJ=horn:90,gulfarab:8,westeuro:2
        DK=nordic:88,westeuro:3,turkish:2,levantine:2,easteuro:2,southasian_north:1,northafrican:1,horn:1
        DM=afrocaribbean:85,caribbean_mixed:9,indigenous_americas:4,westeuro:2
        DO=caribbean_mixed:70,afrocaribbean:16,iberian:13,eastasian:1
        DZ=northafrican:95,sahel:3,westeuro:2
        EC=mestizo:72,indigenous_americas:8,afrocaribbean:7,iberian:7,caribbean_mixed:5,levantine:1
        EE=baltic:70,easteuro:28,nordic:2
        EG=egyptian:97,horn:1,levantine:2
        EH=northafrican:75,sahel:25
        ER=horn:97,sahel:3
        ES=iberian:85,northafrican:4,mestizo:4,easteuro:3,westeuro:3,afrocaribbean:1
        ET=horn:92,nilotic:6,eastafrican:2
        FI=nordic:94,easteuro:3,horn:1,levantine:1,baltic:1
        FJ=melanesian:57,southasian_north:20,southasian_south:18,polynesian:3,eastasian:1,westeuro:1
        FK=westeuro:60,celtic:30,mestizo:10
        FM=micronesian:95,westeuro:3,eastasian:2
        FO=nordic:100
        FR=westeuro:75,northafrican:9,mediterranean:4,westafrican:3,afrocaribbean:2,iberian:2,eastasian:1,turkish:1,easteuro:1,seasia_mainland:1,levantine:1
        GA=centralafrican:95,westafrican:3,westeuro:2
        GB=westeuro:65,celtic:18,southasian_north:7,afrocaribbean:2,westafrican:2,eastasian:2,easteuro:2,mediterranean:1,levantine:1
        GD=afrocaribbean:82,caribbean_mixed:13,westeuro:3,southasian_north:2
        GE=caucasus:93,easteuro:4,turkish:3
        GF=caribbean_mixed:40,afrocaribbean:20,westeuro:12,mestizo:10,indigenous_americas:8,eastasian:5,southasian_north:5
        GG=westeuro:80,celtic:15,iberian:5
        GH=westafrican:95,sahel:5
        GI=iberian:50,westeuro:25,mediterranean:15,jewish:5,northafrican:5
        GL=inuit:88,nordic:12
        GM=westafrican:70,sahel:30
        GN=westafrican:60,sahel:40
        GP=afrocaribbean:65,caribbean_mixed:20,southasian_south:8,westeuro:7
        GQ=centralafrican:93,westafrican:5,iberian:2
        GR=mediterranean:85,balkan:10,romani:2,easteuro:1,levantine:1,southasian_north:1
        GS=westeuro:70,celtic:30
        GT=mestizo:56,indigenous_americas:41,iberian:2,afrocaribbean:1
        GU=micronesian:44,maritimesea:30,westeuro:10,eastasian:6,polynesian:5,mestizo:3,africanamerican:2
        GW=westafrican:70,sahel:28,creole:2
        GY=southasian_north:40,afrocaribbean:30,caribbean_mixed:20,indigenous_americas:10
        HK=eastasian:92,maritimesea:3,southasian_north:2,westeuro:2,seasia_mainland:1
        HM=westeuro:70,celtic:30
        HN=mestizo:85,indigenous_americas:7,afrocaribbean:3,iberian:3,levantine:2
        HR=balkan:70,centraleuro:30
        HT=afrocaribbean:95,caribbean_mixed:5
        HU=centraleuro:88,romani:7,balkan:3,easteuro:2
        ID=maritimesea:90,eastasian:5,melanesian:5
        IE=celtic:85,westeuro:8,easteuro:4,westafrican:1,southasian_north:1,eastasian:1
        IL=jewish:74,levantine:21,easteuro:3,horn:2
        IM=celtic:50,westeuro:50
        IN=southasian_north:50,southasian_south:33,bengali:8,himalayan:7,seasia_mainland:2
        IO=westeuro:40,creole:30,southasian_south:30
        IQ=levantine:77,persian:18,turkish:5
        IR=persian:84,caucasus:10,levantine:2,centralasian:2,southasian_north:2
        IS=nordic:92,easteuro:5,celtic:2,maritimesea:1
        IT=mediterranean:85,westeuro:7,balkan:2,northafrican:2,easteuro:1,westafrican:1,eastasian:1,southasian_north:1
        JE=westeuro:80,celtic:10,iberian:10
        JM=afrocaribbean:92,caribbean_mixed:6,southasian_north:1,eastasian:1
        JO=levantine:95,egyptian:3,caucasus:2
        JP=eastasian:98,westeuro:1,maritimesea:1
        KE=eastafrican:80,nilotic:15,horn:3,southasian_north:2
        KG=centralasian:92,easteuro:6,persian:2
        KH=seasia_mainland:95,eastasian:3,maritimesea:2
        KI=micronesian:98,westeuro:2
        KM=eastafrican:65,malagasy:15,gulfarab:15,creole:5
        KN=afrocaribbean:92,caribbean_mixed:5,westeuro:3
        KP=eastasian:100
        KR=eastasian:99,maritimesea:1
        KW=gulfarab:75,southasian_north:10,levantine:8,persian:5,egyptian:2
        KY=caribbean_mixed:40,afrocaribbean:40,westeuro:20
        KZ=centralasian:70,easteuro:25,eastasian:2,caucasus:1,turkish:1,centraleuro:1
        LA=seasia_mainland:90,eastasian:10
        LB=levantine:95,caucasus:3,westeuro:2
        LC=afrocaribbean:85,caribbean_mixed:11,southasian_north:3,westeuro:1
        LI=westeuro:90,mediterranean:4,balkan:3,turkish:3
        LK=southasian_south:98,westeuro:1,maritimesea:1
        LR=westafrican:98,africanamerican:2
        LS=southernafrican:100
        LT=baltic:87,easteuro:12,centraleuro:1
        LU=westeuro:82,iberian:12,mediterranean:3,balkan:3
        LV=baltic:63,easteuro:35,centraleuro:2
        LY=northafrican:85,sahel:10,turkish:3,egyptian:2
        MA=northafrican:97,sahel:2,iberian:1
        MC=westeuro:55,mediterranean:35,celtic:5,easteuro:5
        MD=easteuro:50,balkan:45,turkish:3,romani:2
        ME=balkan:100
        MF=afrocaribbean:65,caribbean_mixed:20,westeuro:10,mestizo:5
        MG=malagasy:98,southasian_north:1,eastasian:1
        MH=micronesian:95,westeuro:3,eastasian:2
        MK=balkan:92,turkish:8
        ML=sahel:85,westafrican:10,northafrican:5
        MM=seasia_mainland:87,himalayan:5,bengali:4,eastasian:4
        MN=mongolian:95,centralasian:5
        MO=eastasian:90,maritimesea:5,seasia_mainland:3,iberian:2
        MP=maritimesea:40,micronesian:35,eastasian:20,westeuro:5
        MQ=afrocaribbean:65,caribbean_mixed:20,southasian_south:10,westeuro:5
        MR=sahel:65,northafrican:35
        MS=afrocaribbean:88,caribbean_mixed:8,westeuro:4
        MT=mediterranean:95,celtic:3,northafrican:2
        MU=southasian_north:68,creole:27,eastasian:3,westeuro:2
        MV=southasian_south:90,gulfarab:5,eastafrican:5
        MW=southernafrican:50,eastafrican:50
        MX=mestizo:65,indigenous_americas:15,iberian:15,westeuro:3,afrocaribbean:1,levantine:1
        MY=maritimesea:68,eastasian:23,southasian_south:7,southasian_north:1,seasia_mainland:1
        MZ=southernafrican:75,eastafrican:22,southasian_north:1,creole:1,iberian:1
        NA=southernafrican:87,creole:7,westeuro:6
        NC=melanesian:41,westeuro:30,polynesian:11,creole:10,maritimesea:4,seasia_mainland:4
        NE=sahel:85,northafrican:10,westafrican:5
        NF=westeuro:50,polynesian:25,celtic:25
        NG=westafrican:75,sahel:25
        NI=mestizo:69,iberian:17,afrocaribbean:9,indigenous_americas:5
        NL=westeuro:77,turkish:3,northafrican:3,afrocaribbean:3,maritimesea:3,easteuro:3,caribbean_mixed:2,southasian_north:1,westafrican:1,levantine:1,eastasian:1,horn:1,celtic:1
        NO=nordic:86,easteuro:3,horn:2,southasian_north:2,levantine:2,westeuro:2,maritimesea:1,seasia_mainland:1,celtic:1
        NP=southasian_north:55,himalayan:45
        NR=micronesian:90,eastasian:5,westeuro:5
        NU=polynesian:90,westeuro:10
        NZ=westeuro:52,polynesian:22,celtic:12,eastasian:10,southasian_north:4
        OM=gulfarab:75,southasian_north:12,horn:5,persian:4,eastafrican:4
        PA=mestizo:65,indigenous_americas:12,afrocaribbean:9,caribbean_mixed:7,iberian:6,eastasian:1
        PE=mestizo:60,indigenous_americas:26,iberian:6,afrocaribbean:4,eastasian:2,westeuro:2
        PF=polynesian:78,westeuro:12,eastasian:10
        PG=melanesian:98,polynesian:1,eastasian:1
        PH=maritimesea:92,eastasian:5,iberian:2,melanesian:1
        PK=southasian_north:92,persian:3,himalayan:3,gulfarab:2
        PL=centraleuro:50,easteuro:50
        PM=westeuro:90,celtic:10
        PN=polynesian:50,westeuro:50
        PR=caribbean_mixed:50,iberian:35,afrocaribbean:12,westeuro:2,indigenous_americas:1
        PS=levantine:100
        PT=iberian:92,creole:2,caribbean_mixed:2,centralafrican:2,easteuro:2
        PW=micronesian:73,maritimesea:17,eastasian:7,westeuro:3
        PY=mestizo:85,iberian:7,westeuro:5,indigenous_americas:2,eastasian:1
        QA=gulfarab:70,southasian_north:15,persian:5,levantine:5,maritimesea:3,egyptian:2
        RE=creole:45,southasian_south:25,westeuro:20,eastasian:4,southasian_north:3,malagasy:3
        RO=balkan:80,romani:8,centraleuro:7,easteuro:3,turkish:1,westeuro:1
        RS=balkan:95,centraleuro:5
        RU=easteuro:78,centralasian:8,caucasus:6,mongolian:2,baltic:1,centraleuro:1,eastasian:1,jewish:1,nordic:1,persian:1
        RW=eastafrican:100
        SA=gulfarab:85,southasian_north:7,horn:3,levantine:3,egyptian:2
        SB=melanesian:95,polynesian:3,micronesian:1,eastasian:1
        SC=creole:85,southasian_south:8,westeuro:4,eastasian:3
        SD=sahel:45,egyptian:30,horn:15,nilotic:10
        SE=nordic:80,levantine:5,easteuro:3,balkan:3,horn:2,persian:2,westeuro:2,turkish:1,mestizo:1,seasia_mainland:1
        SG=eastasian:75,maritimesea:14,southasian_south:9,westeuro:1,creole:1
        SH=creole:60,westeuro:40
        SI=centraleuro:70,balkan:30
        SJ=nordic:85,easteuro:15
        SK=centraleuro:88,romani:8,easteuro:4
        SL=westafrican:98,caribbean_mixed:2
        SM=mediterranean:95,westeuro:5
        SN=westafrican:60,sahel:40
        SO=horn:97,eastafrican:3
        SR=afrocaribbean:37,southasian_north:27,maritimesea:14,caribbean_mixed:13,indigenous_americas:4,eastasian:2,mestizo:2,westeuro:1
        SS=nilotic:90,eastafrican:8,sahel:2
        ST=centralafrican:80,creole:18,iberian:2
        SV=mestizo:86,iberian:12,indigenous_americas:1,afrocaribbean:1
        SX=afrocaribbean:70,caribbean_mixed:15,westeuro:7,mestizo:4,southasian_north:4
        SY=levantine:85,persian:9,turkish:3,caucasus:3
        SZ=southernafrican:98,westeuro:1,creole:1
        TC=afrocaribbean:85,caribbean_mixed:8,westeuro:7
        TD=sahel:75,centralafrican:15,northafrican:10
        TF=westeuro:100
        TG=westafrican:95,sahel:5
        TH=seasia_mainland:85,eastasian:12,maritimesea:3
        TJ=persian:80,centralasian:18,easteuro:2
        TK=polynesian:100
        TL=maritimesea:58,melanesian:40,iberian:2
        TM=centralasian:85,persian:5,easteuro:5,turkish:5
        TN=northafrican:97,sahel:2,mediterranean:1
        TO=polynesian:97,westeuro:2,eastasian:1
        TR=turkish:75,persian:18,caucasus:3,levantine:2,balkan:2
        TT=southasian_north:36,afrocaribbean:34,caribbean_mixed:24,mestizo:3,westeuro:1,eastasian:1,levantine:1
        TV=polynesian:97,micronesian:3
        TW=eastasian:97,maritimesea:2,seasia_mainland:1
        TZ=eastafrican:92,gulfarab:3,southasian_north:3,horn:2
        UA=easteuro:95,turkish:1,caucasus:1,jewish:1,centraleuro:1,balkan:1
        UG=eastafrican:80,nilotic:18,southasian_north:2
        UM=westeuro:50,micronesian:30,africanamerican:10,maritimesea:10
        US=westeuro:40,mestizo:15,africanamerican:13,celtic:10,easteuro:5,mediterranean:4,eastasian:4,caribbean_mixed:2,jewish:2,maritimesea:1.5,southasian_north:1.5,seasia_mainland:1,levantine:1,indigenous_americas:1
        UY=iberian:45,mediterranean:30,mestizo:12,westeuro:6,afrocaribbean:5,easteuro:2
        UZ=centralasian:80,persian:8,easteuro:5,turkish:5,eastasian:2
        VA=mediterranean:60,westeuro:25,mestizo:5,westafrican:5,maritimesea:5
        VC=afrocaribbean:72,caribbean_mixed:20,southasian_north:4,indigenous_americas:2,westeuro:2
        VE=mestizo:50,iberian:25,caribbean_mixed:12,afrocaribbean:4,mediterranean:4,indigenous_americas:3,levantine:2
        VG=afrocaribbean:76,caribbean_mixed:12,westeuro:7,mestizo:5
        VI=afrocaribbean:76,caribbean_mixed:10,westeuro:10,mestizo:4
        VN=seasia_mainland:90,eastasian:8,maritimesea:2
        VU=melanesian:98,westeuro:1,eastasian:1
        WF=polynesian:97,westeuro:3
        WS=polynesian:96,westeuro:4
        XK=balkan:100
        YE=gulfarab:80,horn:20
        YT=eastafrican:60,malagasy:25,westeuro:10,gulfarab:5
        ZA=southernafrican:80,creole:8,westeuro:8,southasian_south:2.5,southasian_north:0.5,eastasian:0.5,celtic:0.5,mediterranean:0.5
        ZM=southernafrican:60,eastafrican:38,westeuro:1,southasian_north:1
        ZW=southernafrican:98,westeuro:1,creole:1
    """

    /** Every name pool of NameBank (107): the people whose names come from it, by look profile. */
    private val POOL_TEXT = """
        af_za=westeuro:55,creole:45
        affr=westafrican:55,centralafrican:35,sahel:10
        afg=persian:40,southasian_north:35,centralasian:15,mongolian:10
        ar_eg=egyptian:100
        ar_gulf=gulfarab:90,horn:5,persian:5
        ar_lev=levantine:100
        asam=eastasian:65,seasia_mainland:15,maritimesea:15,westeuro:5
        az_az=caucasus:90,persian:10
        bd=bengali:100
        bg_bg=balkan:100
        bs=balkan:100
        bt=himalayan:100
        by=easteuro:100
        cs_cz=centraleuro:100
        cw=afrocaribbean:60,caribbean_mixed:30,westeuro:10
        da_dk=nordic:100
        de_at=westeuro:70,centraleuro:30
        de_ch=westeuro:100
        de_de=westeuro:95,centraleuro:5
        de_li=westeuro:100
        el_gr=mediterranean:100
        en_gb=westeuro:70,celtic:18,afrocaribbean:6,westafrican:3,caribbean_mixed:3
        en_ie=celtic:100
        en_nz=westeuro:65,polynesian:20,celtic:15
        en_us=westeuro:55,africanamerican:20,celtic:12,easteuro:4,mediterranean:4,jewish:2,caribbean_mixed:2,indigenous_americas:1
        es_ar=mediterranean:35,iberian:35,mestizo:25,indigenous_americas:5
        es_cl=mestizo:60,iberian:32,indigenous_americas:8
        es_co=mestizo:55,iberian:15,caribbean_mixed:15,afrocaribbean:10,indigenous_americas:5
        es_es=iberian:100
        es_mx=mestizo:70,indigenous_americas:15,iberian:15
        et=horn:100
        et_ee=baltic:100
        fa=persian:100
        fi_fi=nordic:100
        fr_be=westeuro:100
        fr_ca=westeuro:92,indigenous_americas:4,afrocaribbean:4
        fr_ch=westeuro:100
        fr_fr=westeuro:92,mediterranean:5,afrocaribbean:3
        fr_lu=westeuro:100
        gh=westafrican:100
        he=jewish:100
        hk=eastasian:100
        hr_hr=balkan:70,centraleuro:30
        ht=afrocaribbean:95,caribbean_mixed:5
        hu_hu=centraleuro:100
        hy_am=caucasus:100
        id=maritimesea:95,melanesian:5
        in=southasian_north:50,southasian_south:35,himalayan:8,bengali:7
        is_is=nordic:100
        it_it=mediterranean:88,westeuro:12
        ja=eastasian:100
        ka_ge=caucasus:100
        ke=eastafrican:85,nilotic:15
        kh=seasia_mainland:100
        km_com=eastafrican:65,malagasy:15,gulfarab:15,creole:5
        ko=eastasian:100
        kz=centralasian:100
        la=seasia_mainland:100
        lk=southasian_south:100
        lt_lt=baltic:100
        lv_lv=baltic:100
        maghreb=northafrican:100
        mg=malagasy:100
        mk_mk=balkan:100
        mm=seasia_mainland:95,himalayan:5
        mn=mongolian:100
        mt=mediterranean:100
        mv=southasian_south:100
        my=maritimesea:100
        namibia=southernafrican:100
        ng=westafrican:75,sahel:25
        nl_be=westeuro:100
        nl_nl=westeuro:100
        no_no=nordic:100
        np=himalayan:50,southasian_north:50
        pac_mel=melanesian:100
        pac_poly=polynesian:100
        ph=maritimesea:100
        pk=southasian_north:100
        pl_pl=centraleuro:50,easteuro:50
        pt_af=centralafrican:45,southernafrican:30,westafrican:15,creole:10
        pt_br=caribbean_mixed:37,iberian:25,mediterranean:15,afrocaribbean:13,westeuro:5,mestizo:4,indigenous_americas:1
        pt_pt=iberian:100
        ro_ro=balkan:85,centraleuro:10,romani:5
        ru=easteuro:100
        rw=eastafrican:100
        sg=eastasian:100
        shona=southernafrican:100
        sk_sk=centraleuro:100
        sl_si=centraleuro:70,balkan:30
        so=horn:100
        sotho=southernafrican:100
        sq=balkan:100
        sr=balkan:100
        ss=nilotic:100
        sv_se=nordic:100
        sw=eastafrican:100
        th=seasia_mainland:90,eastasian:10
        tr_tr=turkish:80,persian:15,caucasus:5
        tw=eastasian:100
        ug=eastafrican:80,nilotic:20
        uk=easteuro:100
        uz_uz=centralasian:85,persian:15
        vi=seasia_mainland:100
        za_zu=southernafrican:100
        zh=eastasian:100
        zm_mw=southernafrican:60,eastafrican:40
    """

    private fun table(text: String): Map<String, Map<String, Double>> = text.lines().map { it.trim() }.filter { '=' in it }
        .associate { line -> line.substringBefore('=') to weights(line.substringAfter('=')).let { w -> LinkedHashMap<String, Double>().also { m -> for ((k, v) in w) m[k] = (m[k] ?: 0.0) + v } } }

    val COUNTRY: Map<String, Map<String, Double>> by lazy { table(COUNTRY_TEXT) }
    val POOL: Map<String, Map<String, Double>> by lazy { table(POOL_TEXT) }

    /** The world's mix, for a country the table does not know. */
    private val WORLD = weights("eastasian:20,southasian_north:12,southasian_south:6,westeuro:10,easteuro:5,mestizo:8,westafrican:8,eastafrican:5,maritimesea:7,seasia_mainland:5,levantine:4,gulfarab:2,northafrican:3,mediterranean:3,africanamerican:2")

    /** The profiles of a person's background: their names' pool where it is known, else their country's mix. */
    fun mix(nat: String, pool: String?): Map<String, Double> = pool?.let { POOL[it] } ?: COUNTRY[nat] ?: WORLD

    /** One profile from a mix, the same for the same seed. */
    fun pick(seed: Long, mix: Map<String, Double>): Profile {
        val r = FaceGen.Rand(seed xor 0x10045L)
        var x = r.d() * mix.values.sum()
        for ((k, v) in mix) { x -= v; if (x < 0) return PROFILES[k] ?: PROFILES.getValue("westeuro") }
        return PROFILES[mix.keys.last()] ?: PROFILES.getValue("westeuro")
    }
}
