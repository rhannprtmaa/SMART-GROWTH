package id.co.raihan.smartgrowth.data.utils

import android.util.Log
import id.co.raihan.smartgrowth.data.model.AgeResult
import java.time.LocalDate
import java.time.Period
import java.time.temporal.ChronoUnit

/**
 * Usia dalam bulan pecahan untuk memposisikan titik grafik pertumbuhan.
 * Memakai jumlah hari / 30,4375 agar dua kunjungan di bulan yang sama
 * tidak bertumpuk pada koordinat x yang identik.
 */
fun calculateAgeInMonths(
    birth: String,
    measuredAt: String
): Double {
    if (birth.isBlank() || measuredAt.isBlank()) return 0.0
    if (birth == "-" || measuredAt == "-") return 0.0

    return try {
        val birthDate = LocalDate.parse(birth.take(10))
        val measureDate = LocalDate.parse(measuredAt.take(10))
        val days = ChronoUnit.DAYS.between(birthDate, measureDate)
        if (days < 0) 0.0 else days / 30.4375
    } catch (_: Exception) {
        0.0
    }
}

fun calculateAgeFromBirthToMeasure(
    birth: String,
    measuredAt: String
): AgeResult {
    Log.d("calculateAge", "birth: $birth, measuredAt: $measuredAt")

    // 1️⃣ Cegah crash (WAJIB)
    if (birth.isBlank() || measuredAt.isBlank()) return AgeResult(0, 0, 0, 0, "0 bulan 0 hari")
    if (birth == "-" || measuredAt == "-") return AgeResult(0, 0, 0, 0, "0 bulan 0 hari")


    // 2️⃣ Ambil tanggal saja (aman untuk timestamp)
    val birthDate = LocalDate.parse(birth)
    val measureDate = LocalDate.parse(measuredAt)

    // 3️⃣ Hitung usia
    val period = Period.between(birthDate, measureDate)

    val years = period.years
    val months = period.months
    val days = period.days

    val totalMonths = (years * 12) + months

    val monthAndDays = "$totalMonths bulan $days hari"

    return AgeResult(
        years = period.years,
        months = period.months,
        days = period.days,
        totalMonths = totalMonths,
        monthAndDays = monthAndDays
    )
}