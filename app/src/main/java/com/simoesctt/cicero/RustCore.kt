package com.simoesctt.cicero

/**
 * Cicero's Rust core, loaded through JNI/NDK.
 * Chapter splitting, narration chunking, minutes estimate and Pro unlock
 * verification run in Rust on the phone. Kotlin is only the shell.
 */
object RustCore {
    val available: Boolean = try {
        System.loadLibrary("cicero_core")
        true
    } catch (_: Throwable) {
        false
    }

    @JvmStatic external fun approxMinutes(text: String): Int
    @JvmStatic external fun chapterCount(text: String): Int
    @JvmStatic external fun chunkCount(text: String): Int
    @JvmStatic external fun verifyCode(code: String, todayYyyymm: String): String

    fun minutesOr(text: String, fallback: Int): Int =
        if (available) try { approxMinutes(text) } catch (_: Throwable) { fallback } else fallback

    fun verifyOrNull(code: String, todayYyyymm: String): String? {
        if (!available) return null
        return try {
            verifyCode(code, todayYyyymm).ifEmpty { null }
        } catch (_: Throwable) {
            null
        }
    }
}
