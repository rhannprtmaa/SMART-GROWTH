package id.co.raihan.smartgrowth.data.model

/**
 * Filter daftar profil anak untuk layar Kader.
 *
 * "Perlu validasi" mencakup seluruh anak yang belum `verified`, termasuk
 * `rejected`, karena keduanya masih membutuhkan tindakan kader.
 */
enum class ChildValidationFilter(val label: String) {
    ALL("Semua"),
    NEED_VALIDATION("Perlu validasi"),
    VERIFIED("Terverifikasi"),
    REJECTED("Ditolak"),
}

/**
 * Menyaring dan mengurutkan anak untuk layar Daftar Profil Anak.
 *
 * Anak yang masih perlu validasi ditampilkan lebih dulu agar pekerjaan kader
 * langsung terlihat. Pencarian mencocokkan nama anak atau nama orang tua.
 */
fun filterChildren(
    children: List<ChildSummary>,
    query: String,
    filter: ChildValidationFilter,
): List<ChildSummary> {
    val keyword = query.trim()
    return children
        .asSequence()
        .filter { child ->
            when (filter) {
                ChildValidationFilter.ALL -> true
                ChildValidationFilter.NEED_VALIDATION ->
                    child.validationStatus != ValidationStatus.VERIFIED
                ChildValidationFilter.VERIFIED ->
                    child.validationStatus == ValidationStatus.VERIFIED
                ChildValidationFilter.REJECTED ->
                    child.validationStatus == ValidationStatus.REJECTED
            }
        }
        .filter { child ->
            keyword.isEmpty() ||
                child.name.contains(keyword, ignoreCase = true) ||
                child.parentName?.contains(keyword, ignoreCase = true) == true
        }
        .sortedWith(
            compareBy<ChildSummary> {
                when (it.validationStatus) {
                    ValidationStatus.PENDING -> 0
                    ValidationStatus.REJECTED -> 1
                    ValidationStatus.VERIFIED -> 2
                    ValidationStatus.UNKNOWN -> 3
                }
            }.thenBy { it.name.lowercase() }
        )
        .toList()
}
