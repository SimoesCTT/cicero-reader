package com.simoesctt.cicero

/**
 * Cicero voice catalogue: 53 voices across 9 languages.
 * Default narrator: The Orator - a deep, epic male preset in the spirit of
 * the great screen orators of the classical epic era. It is an original
 * preset (deep British male voice, slowed and lowered), not a clone of any
 * actor or celebrity.
 */
object Voices {
    data class Voice(
        val id: String, val display: String, val language: String,
        val gender: String, val grade: String
    ) {
        val label: String get() =
            "$display - $language $gender" + if (grade.isNotEmpty()) " (grade $grade)" else ""
    }

    const val DEFAULT_ID = "the_orator"
    const val DEFAULT_LABEL = "The Orator - deep epic narrator (default)"
    // The Orator preset: deep male base voice, epic pacing.
    const val ORATOR_BASE_VOICE = "bm_george"
    const val ORATOR_SPEED = 0.92f
    const val ORATOR_PITCH = 0.80f
    const val SAMPLE_LINE =
        "Friends, Romans, countrymen, lend me your ears. " +
        "Cicero will read your books aloud, chapter by chapter."

    val all: List<Voice> = listOf(
        Voice("af_heart", "Heart", "American English", "Female", "A"),
        Voice("af_bella", "Bella", "American English", "Female", "A-"),
        Voice("af_nicole", "Nicole", "American English", "Female", "B-"),
        Voice("af_aoede", "Aoede", "American English", "Female", "C+"),
        Voice("af_kore", "Kore", "American English", "Female", "C+"),
        Voice("af_sarah", "Sarah", "American English", "Female", "C+"),
        Voice("af_alloy", "Alloy", "American English", "Female", "C"),
        Voice("af_nova", "Nova", "American English", "Female", "C"),
        Voice("af_sky", "Sky", "American English", "Female", "C-"),
        Voice("af_jessica", "Jessica", "American English", "Female", "D"),
        Voice("af_river", "River", "American English", "Female", "D"),
        Voice("am_fenrir", "Fenrir", "American English", "Male", "C+"),
        Voice("am_michael", "Michael", "American English", "Male", "C+"),
        Voice("am_puck", "Puck", "American English", "Male", "C+"),
        Voice("am_echo", "Echo", "American English", "Male", "D"),
        Voice("am_eric", "Eric", "American English", "Male", "D"),
        Voice("am_liam", "Liam", "American English", "Male", "D"),
        Voice("am_onyx", "Onyx", "American English", "Male", "D"),
        Voice("am_adam", "Adam", "American English", "Male", "F+"),
        Voice("am_santa", "Santa", "American English", "Male", "D-"),
        Voice("bf_emma", "Emma", "British English", "Female", "B-"),
        Voice("bf_isabella", "Isabella", "British English", "Female", "C"),
        Voice("bf_alice", "Alice", "British English", "Female", "D"),
        Voice("bf_lily", "Lily", "British English", "Female", "D"),
        Voice("bm_fable", "Fable", "British English", "Male", "C"),
        Voice("bm_george", "George", "British English", "Male", "C"),
        Voice("bm_lewis", "Lewis", "British English", "Male", "D+"),
        Voice("bm_daniel", "Daniel", "British English", "Male", "D"),
        Voice("ef_dora", "Dora", "Spanish", "Female", ""),
        Voice("em_alex", "Alex", "Spanish", "Male", ""),
        Voice("ff_siwis", "Siwis", "French", "Female", ""),
        Voice("hf_alpha", "Alpha (HI)", "Hindi", "Female", ""),
        Voice("hf_beta", "Beta (HI)", "Hindi", "Female", ""),
        Voice("hm_omega", "Omega", "Hindi", "Male", ""),
        Voice("hm_psi", "Psi", "Hindi", "Male", ""),
        Voice("if_sara", "Sara", "Italian", "Female", ""),
        Voice("im_nicola", "Nicola", "Italian", "Male", ""),
        Voice("jf_alpha", "Alpha (JA)", "Japanese", "Female", "C+"),
        Voice("jf_gongitsune", "Gongitsune", "Japanese", "Female", "C"),
        Voice("jf_tebukuro", "Tebukuro", "Japanese", "Female", "C"),
        Voice("jf_nezumi", "Nezumi", "Japanese", "Female", "C-"),
        Voice("jm_kumo", "Kumo", "Japanese", "Male", "C-"),
        Voice("pf_dora", "Dora (PT)", "Brazilian Portuguese", "Female", ""),
        Voice("pm_alex", "Alex (PT)", "Brazilian Portuguese", "Male", ""),
        Voice("pm_santa", "Santa (PT)", "Brazilian Portuguese", "Male", ""),
        Voice("zf_xiaobei", "Xiaobei", "Mandarin Chinese", "Female", "D"),
        Voice("zf_xiaoni", "Xiaoni", "Mandarin Chinese", "Female", "D"),
        Voice("zf_xiaoxiao", "Xiaoxiao", "Mandarin Chinese", "Female", "D"),
        Voice("zf_xiaoyi", "Xiaoyi", "Mandarin Chinese", "Female", "D"),
        Voice("zm_yunjian", "Yunjian", "Mandarin Chinese", "Male", "D"),
        Voice("zm_yunxi", "Yunxi", "Mandarin Chinese", "Male", "D"),
        Voice("zm_yunxia", "Yunxia", "Mandarin Chinese", "Male", "D"),
        Voice("zm_yunyang", "Yunyang", "Mandarin Chinese", "Male", "D")
    )

    /** Picker labels: The Orator first (default), then all 53 voices. */
    val pickerLabels: List<String> =
        listOf(DEFAULT_LABEL) + all.map { it.label }

    fun idAt(pickerIndex: Int): String =
        if (pickerIndex <= 0) DEFAULT_ID else all[pickerIndex - 1].id

    /**
     * Speaker id inside the Cicero voice model for each voice. Every entry
     * is a distinct speaker, so every picker choice sounds different.
     * The Orator speaks with the deep British male base voice (bm_george),
     * slowed and pitch-lowered by the engine.
     */
    val speakerIds: Map<String, Int> = mapOf(
        "af_alloy" to 0, "af_aoede" to 1, "af_bella" to 2, "af_heart" to 3,
        "af_jessica" to 4, "af_kore" to 5, "af_nicole" to 6, "af_nova" to 7,
        "af_river" to 8, "af_sarah" to 9, "af_sky" to 10,
        "am_adam" to 11, "am_echo" to 12, "am_eric" to 13, "am_fenrir" to 14,
        "am_liam" to 15, "am_michael" to 16, "am_onyx" to 17, "am_puck" to 18,
        "am_santa" to 19,
        "bf_alice" to 20, "bf_emma" to 21, "bf_isabella" to 22, "bf_lily" to 23,
        "bm_daniel" to 24, "bm_fable" to 25, "bm_george" to 26, "bm_lewis" to 27,
        "ef_dora" to 28, "em_alex" to 29, "ff_siwis" to 30,
        "hf_alpha" to 31, "hf_beta" to 32, "hm_omega" to 33, "hm_psi" to 34,
        "if_sara" to 35, "im_nicola" to 36,
        "jf_alpha" to 37, "jf_gongitsune" to 38, "jf_nezumi" to 39,
        "jf_tebukuro" to 40, "jm_kumo" to 41,
        "pf_dora" to 42, "pm_alex" to 43, "pm_santa" to 44,
        "zf_xiaobei" to 45, "zf_xiaoni" to 46, "zf_xiaoxiao" to 47,
        "zf_xiaoyi" to 48, "zm_yunjian" to 49, "zm_yunxi" to 50,
        "zm_yunxia" to 51, "zm_yunyang" to 52
    )

    fun sidAt(pickerIndex: Int): Int =
        if (pickerIndex <= 0) speakerIds.getValue(ORATOR_BASE_VOICE)
        else speakerIds.getValue(all[pickerIndex - 1].id)
}
