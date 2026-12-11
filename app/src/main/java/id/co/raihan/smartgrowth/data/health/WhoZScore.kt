package id.co.raihan.smartgrowth.data.health

import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

/**
 * Kategori TB/U (height-for-age) yang dipakai untuk skrining stunting.
 *
 * Ambang mengikuti Permenkes No. 2 Tahun 2020, sedangkan nilai Z dihitung
 * memakai referensi WHO Child Growth Standards 2006.
 */
enum class HazCategory(
    val label: String,
    val explanation: String
) {
    SEVERELY_STUNTED(
        label = "Sangat Pendek",
        explanation = "Nilai HAZ < -3 SD dari median tinggi badan anak seusianya."
    ),
    STUNTED(
        label = "Pendek",
        explanation = "Nilai HAZ antara -3 SD dan kurang dari -2 SD dari median tinggi badan anak seusianya."
    ),
    NORMAL(
        label = "Normal",
        explanation = "Nilai HAZ antara -2 SD dan +3 SD dari median tinggi badan anak seusianya."
    ),
    TALL(
        label = "Tinggi",
        explanation = "Nilai HAZ > +3 SD dari median tinggi badan anak seusianya."
    )
}

data class HazClassification(
    val zScore: Double,
    val category: HazCategory
)

/**
 * Hasil penilaian HAZ. Dipisahkan antara yang bisa dihitung dan yang tidak,
 * supaya UI tidak pernah menampilkan kategori palsu saat data kosong.
 */
sealed interface HazAssessment {
    data class Available(val classification: HazClassification) : HazAssessment

    data class Unavailable(
        val title: String,
        val description: String
    ) : HazAssessment
}

/**
 * Menghitung HAZ (Height-for-Age Z-Score) untuk satu pengukuran.
 *
 * @param gender "L" untuk laki-laki, "P" untuk perempuan.
 * @param ageMonths usia saat pengukuran dalam bulan penuh (0-60).
 * @param heightCm tinggi/panjang badan dalam cm.
 */
fun assessHaz(
    gender: String?,
    ageMonths: Int,
    heightCm: Double?
): HazAssessment {
    val normalizedGender = gender?.trim()?.uppercase(Locale.ROOT)
    if (normalizedGender != "L" && normalizedGender != "P") {
        return HazAssessment.Unavailable(
            title = "Data jenis kelamin tidak valid",
            description = "Jenis kelamin harus L (laki-laki) atau P (perempuan) agar HAZ dapat dihitung."
        )
    }

    if (ageMonths !in 0..60) {
        return HazAssessment.Unavailable(
            title = "Di luar cakupan WHO",
            description = "WHO Z-Score TB/U hanya tersedia untuk usia 0-60 bulan."
        )
    }

    if (heightCm == null || !heightCm.isFinite() || heightCm <= 0.0) {
        return HazAssessment.Unavailable(
            title = "Data tinggi belum tersedia",
            description = "Tinggi badan belum diisi atau tidak valid, sehingga HAZ belum bisa dihitung."
        )
    }

    val lms = WhoHazLms.forAge(normalizedGender, ageMonths)
        ?: return HazAssessment.Unavailable(
            title = "Data referensi tidak tersedia",
            description = "Tabel LMS WHO untuk usia dan jenis kelamin ini tidak ditemukan."
        )

    val zScore = calculateZScore(heightCm, lms)
    return HazAssessment.Available(
        HazClassification(
            zScore = zScore,
            category = classifyHaz(zScore)
        )
    )
}

/**
 * Rumus LMS WHO:
 *   L != 0 : Z = ((X / M)^L - 1) / (L * S)
 *   L == 0 : Z = ln(X / M) / S
 */
fun calculateZScore(heightCm: Double, lms: Lms): Double {
    val l = lms.l

    return if (abs(l) < 0.000001) {
        ln(heightCm / lms.m) / lms.s
    } else {
        ((heightCm / lms.m).pow(l) - 1.0) / (l * lms.s)
    }
}

/**
 * Klasifikasi HAZ memakai ambang Permenkes No. 2 Tahun 2020:
 *   < -3 SD          : Sangat Pendek
 *   -3 SD s/d < -2 SD: Pendek
 *   -2 SD s/d +3 SD  : Normal
 *   > +3 SD          : Tinggi
 */
fun classifyHaz(zScore: Double): HazCategory = when {
    zScore < -3.0 -> HazCategory.SEVERELY_STUNTED
    zScore < -2.0 -> HazCategory.STUNTED
    zScore <= 3.0 -> HazCategory.NORMAL
    else -> HazCategory.TALL
}
