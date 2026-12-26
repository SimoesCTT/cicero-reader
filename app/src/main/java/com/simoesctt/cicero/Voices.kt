package com.simoesctt.cicero

/**
 * Cicero voice catalogue: 54 voices across 9 languages.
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
        Voice("em_santa", "Santa (ES)", "Spanish", "Male", ""),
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

    /** Picker labels: The Orator first (default), then all 54 voices. */
    val pickerLabels: List<String> =
        listOf(DEFAULT_LABEL) + all.map { it.label }

    fun idAt(pickerIndex: Int): String =
        if (pickerIndex <= 0) DEFAULT_ID else all[pickerIndex - 1].id
}
