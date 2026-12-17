package id.co.raihan.smartgrowth.data.model

/** Satu kelompok anak berdasarkan orang tua pada pemilih profil. */
data class ParentChildGroup(
    val parentName: String,
    val children: List<AllChild>
)

/**
 * Menyaring dan mengelompokkan anak untuk pemilih profil di layar Statistik
 * dan Riwayat Pertumbuhan.
 *
 * Pencarian mencocokkan nama anak atau nama orang tua. Anak tanpa nama orang
 * tua tetap tampil pada kelompok "Orang tua tidak diketahui" agar tidak
 * hilang dari daftar.
 */
fun groupChildrenForPicker(
    children: List<AllChild>,
    query: String
): List<ParentChildGroup> {
    val keyword = query.trim()
    return children
        .asSequence()
        .filter { child ->
            keyword.isEmpty() ||
                child.name.contains(keyword, ignoreCase = true) ||
                child.parentName?.contains(keyword, ignoreCase = true) == true
        }
        .groupBy { child ->
            child.parentName?.trim()?.takeIf { it.isNotBlank() }
                ?: "Orang tua tidak diketahui"
        }
        .map { (parentName, groupChildren) ->
            ParentChildGroup(
                parentName = parentName,
                children = groupChildren.sortedBy { it.name.lowercase() }
            )
        }
        .sortedBy { it.parentName.lowercase() }
}

/**
 * Menyaring daftar anak untuk pemilih profil milik Parent.
 *
 * Data Parent sudah dibatasi ke anak sendiri, sehingga daftar ditampilkan
 * datar tanpa kelompok orang tua dan pencarian hanya mencocokkan nama anak.
 */
fun filterChildrenForPicker(
    children: List<AllChild>,
    query: String
): List<AllChild> {
    val keyword = query.trim()
    return children
        .asSequence()
        .filter { child ->
            keyword.isEmpty() || child.name.contains(keyword, ignoreCase = true)
        }
        .sortedBy { it.name.lowercase() }
        .toList()
}
