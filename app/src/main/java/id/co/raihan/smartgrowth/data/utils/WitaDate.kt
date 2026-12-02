package id.co.raihan.smartgrowth.data.utils

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/**
 * Sumber tunggal tanggal untuk keputusan bisnis Posyandu.
 *
 * Jangan memakai LocalDate.now() tanpa zone di layar atau ViewModel. Semua
 * keputusan "hari ini", "lampau", dan "mendatang" harus lewat objek ini agar
 * konsisten dengan WITA dan dapat diuji dengan Clock tetap.
 */
object WitaDate {
    val zone: ZoneId = ZoneId.of("Asia/Makassar")

    private val isoFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val displayFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("id-ID"))
    private val shortFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("id-ID"))
    private val dayFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.forLanguageTag("id-ID"))

    fun todayWita(): LocalDate = LocalDate.now(zone)

    fun todayWita(clock: Clock): LocalDate = LocalDate.now(clock.withZone(zone))

    fun nowWita(): ZonedDateTime = ZonedDateTime.now(zone)

    fun parse(value: String?): LocalDate? {
        if (value.isNullOrBlank()) return null
        return try {
            LocalDate.parse(value, isoFormatter)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    fun toIso(date: LocalDate): String = date.format(isoFormatter)

    /**
     * DatePicker Material3 mengembalikan tengah malam UTC, bukan tengah malam
     * WITA. Konversi memakai UTC agar tanggal yang dipilih tidak bergeser.
     */
    fun fromPickerMillis(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

    fun format(date: LocalDate): String = date.format(displayFormatter)

    fun formatShort(date: LocalDate): String = date.format(shortFormatter)

    /** Contoh: "Selasa, 1 Desember 2026" untuk header Posyandu. */
    fun formatWithDay(date: LocalDate): String = date.format(dayFormatter)

    /** Usia ringkas memakai hari ini WITA, mis. "1 th 2 bl" atau "8 bl 3 hr". */
    fun formatAge(
        birth: LocalDate?,
        today: LocalDate = todayWita(),
    ): String {
        if (birth == null || birth.isAfter(today)) return "-"
        val period = Period.between(birth, today)
        return when {
            period.years > 0 -> "${period.years} th ${period.months} bl"
            period.months > 0 -> "${period.months} bl ${period.days} hr"
            else -> "${period.days} hr"
        }
    }

    fun isToday(date: LocalDate, today: LocalDate = todayWita()): Boolean = date == today

    fun isPast(date: LocalDate, today: LocalDate = todayWita()): Boolean =
        date.isBefore(today)

    fun isTodayOrPast(date: LocalDate, today: LocalDate = todayWita()): Boolean =
        !date.isAfter(today)

    fun isTodayOrFuture(date: LocalDate, today: LocalDate = todayWita()): Boolean =
        !date.isBefore(today)
}
