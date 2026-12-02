package id.co.raihan.smartgrowth.data.utils

import java.io.IOException

/**
 * Pemetaan error Supabase/PostgREST menjadi pesan yang aman ditampilkan.
 *
 * RPC kita sudah melempar pesan berbahasa Indonesia. PostgREST membungkusnya
 * dalam JSON, sehingga pesan perlu diekstrak dahulu. Error jaringan, sesi,
 * dan unique constraint diberi pesan khusus. Detail mentah tidak pernah
 * ditampilkan ke pengguna dan tidak boleh masuk log (bisa memuat NIK).
 */
object PosyanduErrors {

    const val GENERIC = "Terjadi kesalahan. Silakan coba lagi."
    const val NETWORK = "Tidak dapat terhubung ke server. Periksa koneksi Anda."
    const val SESSION = "Sesi login berakhir. Silakan masuk kembali."
    const val FORBIDDEN = "Anda tidak memiliki akses untuk tindakan ini."

    private val jsonMessageRegex =
        Regex("\"message\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")

    private val constraintMessages = mapOf(
        "attendance_items_date_child_unique" to
            "Anak sudah terdaftar pada tanggal ini.",
        "measurements_children_measure_date_unique" to
            "Pengukuran anak pada tanggal ini sudah ada. Gunakan koreksi.",
        "posyandu_dates_single_open" to
            "Masih ada tanggal posyandu yang terbuka. Tutup terlebih dahulu.",
        "posyandu_dates_date_unique" to
            "Tanggal posyandu tersebut sudah ada.",
    )

    private val userFacingPrefixes = listOf(
        "Pendaftaran",
        "Anak",
        "Tanggal",
        "Data",
        "Validasi",
        "Berat",
        "Tinggi",
        "Lingkar",
        "Anda",
        "Pilih",
        "Maksimal",
        "Masih",
        "Pengukuran",
        "Sumber",
        "Device",
    )

    fun message(error: Throwable?): String {
        if (error == null) return GENERIC

        if (isNetworkError(error)) return NETWORK

        val raw = allMessages(error)
        if (raw.isBlank()) return GENERIC

        if (isSessionError(raw)) return SESSION

        constraintMessages.entries.firstOrNull { raw.contains(it.key) }?.let {
            return it.value
        }

        if (raw.contains("permission denied", ignoreCase = true) ||
            raw.contains("Hanya kader", ignoreCase = true) ||
            raw.contains("Hanya orang tua", ignoreCase = true)
        ) {
            return FORBIDDEN
        }

        val extracted = extractJsonMessage(raw)?.let(::unescape)
        if (!extracted.isNullOrBlank()) {
            if (extracted.contains("Sesi login tidak valid", ignoreCase = true)) {
                return SESSION
            }
            if (userFacingPrefixes.any { extracted.startsWith(it) }) {
                return extracted.toSentence()
            }
        }

        return GENERIC
    }

    private fun allMessages(error: Throwable): String {
        val messages = mutableListOf<String>()
        var current: Throwable? = error
        val visited = mutableSetOf<Throwable>()

        while (current != null && visited.add(current)) {
            current.message?.takeIf { it.isNotBlank() }?.let(messages::add)
            current = current.cause
        }
        return messages.joinToString(" | ")
    }

    private fun isSessionError(raw: String): Boolean {
        val lower = raw.lowercase()
        return lower.contains("jwt") ||
            lower.contains("sesi login tidak valid") ||
            lower.contains("invalid claim") ||
            lower.contains("token is expired")
    }

    private fun isNetworkError(error: Throwable): Boolean {
        var current: Throwable? = error
        val visited = mutableSetOf<Throwable>()

        while (current != null && visited.add(current)) {
            if (current is IOException) return true
            current = current.cause
        }
        return false
    }

    private fun extractJsonMessage(raw: String): String? =
        jsonMessageRegex.find(raw)?.groupValues?.getOrNull(1)

    private fun unescape(value: String): String =
        value
            .replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\t", "\t")
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")

    private fun String.toSentence(): String =
        if (trimEnd().endsWith(".")) trim() else "${trim()}."
}
