package com.simoesctt.cicero

import java.security.MessageDigest

/**
 * Cicero Pro gating.
 * Free: 20 minutes of narration per day, one chapter export per day is Pro-only.
 * Pro: US$9/month; buyer is emailed a monthly unlock code
 * (format CCyyyymm-XXXX-XXXX-XXXX). Only SHA-256 hashes of the codes are
 * shipped in the app - the code list itself is private and never in the repo.
 * A code unlocks Pro until the end of its month. Offline check, no account.
 */
object ProGate {
    const val FREE_MINUTES_PER_DAY = 20
    const val PRO_PRICE_USD_MONTH = 9
    // Stripe checkout link is wired in after creation; until then buyers email support.
    const val STRIPE_PRO_URL = "https://buy.stripe.com/14AdR21Ujf8t7ZL1rlbbG0z"
    const val PAYHIP_URL = "https://payhip.com/b/EV8B5"
    const val SUPPORT_EMAIL = "amexsimoes@gmail.com"

    private val codeHashes = mapOf(
        "202612" to "60074c714400510ef2aec44d374d43abca504df8957e4c6813c9e6328316ae1e",
        "202701" to "2b61d57cb8bad36f3b5df394fb67c6b644aa1759a00bc0259e4e3d88f940a49a",
        "202702" to "e930f2effc43fbdcd2ac687474dd23d752b9cbfd097e4382cf7510744bde6b76",
        "202703" to "85541a165868c00a5f92a36f7dc149d7351cb9b024e0db166fed4bf0fed02d96",
        "202704" to "6fc6a125bd00e1db0e7eb80686a10ae6000fc9e10d055263c06d31b18c09dca4",
        "202705" to "82afe7c4ad5a6294b08fff1e5faf64cff465af0a1d5fc07de3d629974a0564d8",
        "202706" to "a9ef1da7d9bbbbe14ae90fa8b89c31955d57fbe371e37967590d63421b578f43",
        "202707" to "3406559a3fe83bc4677e0585c8da89309e60bdb29fdeed48e2cad5b87e72b9ed",
        "202708" to "f7e285f8d56c5b2fcd5b7e79c0ecfef2987a2d7ee74c0811d99f64a7a7e51f61",
        "202709" to "54f2a28565431b40747736b8c9e1569071c545fc61d95ce76f63f546e5b96a2e",
        "202710" to "a7e47c5cf6161dc6f057fb9ce7200277386f2b53d33168de83e38293ac83b224",
        "202711" to "ef94226e74ab5043087ab32068105fe3a7cea5ac240f5da5b8d4e40cf174731a",
        "202712" to "f0bf05a061c1d6e66df3352875a8c977a58850de88d46cbb5f8be3a6553abac7",
        "202801" to "4d3f41515207acb20f54e8ce6219235ff6b4cd1032ef199f2de0f970277dfb69",
        "202802" to "f801e6676128158ef9a3ab229acaef076b8d6869ff52d16648b20ccffd040282",
        "202803" to "33866c44ef506c21a791ed91911ded989f0ae8af75a4ee48a103cb42a9b1eab1",
        "202804" to "fd1a7c4ab241a1f4ebd4fb279e20c1967a1f77cca028fe4d71c3c5e83636aaf5",
        "202805" to "706c98c125d0891a07c882347b18d4c5277a3c42779b5a3061c361bdd57671c2",
        "202806" to "2579bb36f394ef193b55410c6d00bbe880a6498961a9eaca64f9cbb1f7601fc1",
        "202807" to "3027dfc0e022255eea199a59be0913932ad7fe89b0ca9d985e10e37ff4814287",
        "202808" to "9e87f434d24f7030d2937bc72582bee760111c26f0f70d688de3042a482863c2",
        "202809" to "41de065ace49a8fb8a26d62f15aa36abc71b9ed5bbd596b123e5d1a2a5a6a187",
        "202810" to "459d41f38b8a79a0e97b3b8e113875eea4899e3c1f35f96aadac3472eafbb97e",
        "202811" to "ea57a9af58b97948fa12ad8aacb9eb8b5151ffcb90aa9a7d177f4c3d2de1b2d9",
        "202812" to "765291e5af4ecad16eef2cd7220955a31d6559ad3706b0bd67bdd8caa4dcfd1a"
    )

    fun blockReason(minutesUsedToday: Int, pro: Boolean): String? = when {
        pro -> null
        minutesUsedToday >= FREE_MINUTES_PER_DAY ->
            "Free limit reached: $FREE_MINUTES_PER_DAY minutes of narration today. " +
            "Cicero Pro is US$9/month for unlimited narration, chapter batch and audio export. Subscribe: $STRIPE_PRO_URL or $PAYHIP_URL. " +
            "Email $SUPPORT_EMAIL to subscribe; your unlock code arrives by email."
        else -> null
    }

    fun unlockUntil(code: String, todayYyyymm: String): String? {
        // Rust core verifies first; Kotlin hash check is the fallback.
        RustCore.verifyOrNull(code, todayYyyymm)?.let { return it }
        val norm = code.uppercase().filter { it.isLetterOrDigit() }
        if (!norm.startsWith("CC") || norm.length != 20) return null
        val ym = norm.substring(2, 8)
        if (ym < todayYyyymm) return null
        val expected = codeHashes[ym] ?: return null
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(norm.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return if (digest == expected) ym else null
    }

    fun isPro(unlockedUntilYyyymm: String?, todayYyyymm: String): Boolean =
        unlockedUntilYyyymm != null && unlockedUntilYyyymm >= todayYyyymm
}
