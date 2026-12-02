package id.co.raihan.smartgrowth.data.utils

import id.co.raihan.smartgrowth.data.model.AttendanceEntry
import id.co.raihan.smartgrowth.data.model.AttendanceStatus
import id.co.raihan.smartgrowth.data.model.AttendanceChild
import id.co.raihan.smartgrowth.data.model.PosyanduDate
import id.co.raihan.smartgrowth.data.model.PosyanduStatus
import id.co.raihan.smartgrowth.data.model.ValidationStatus
import java.time.LocalDate

/**
 * Aturan bisnis Posyandu yang dipakai UI sebelum memanggil RPC.
 *
 * Ini bukan pengganti validasi server: RPC tetap memeriksa ulang semuanya.
 * Tujuannya agar tombol yang pasti gagal tidak ditampilkan dan pesan ke
 * pengguna konsisten. Semua fungsi murni dan dapat diuji tanpa Android.
 */
sealed interface RuleResult {
    data object Allowed : RuleResult

    data class Blocked(val reason: String) : RuleResult

    val isAllowed: Boolean
        get() = this is Allowed
}

object PosyanduRules {

    const val MAX_CHILDREN_PER_REGISTRATION = 3

    fun isRegistrationOpen(
        date: PosyanduDate?,
        today: LocalDate = WitaDate.todayWita(),
    ): Boolean = checkRegistrationDate(date, today).isAllowed

    fun checkRegistrationDate(
        date: PosyanduDate?,
        today: LocalDate = WitaDate.todayWita(),
    ): RuleResult {
        if (date == null) {
            return RuleResult.Blocked("Belum ada tanggal posyandu yang dibuka.")
        }
        if (date.status != PosyanduStatus.OPEN) {
            return RuleResult.Blocked("Pendaftaran posyandu sudah ditutup.")
        }
        if (date.date.isBefore(today)) {
            return RuleResult.Blocked(
                "Pendaftaran untuk tanggal yang sudah lewat tidak dapat dilakukan."
            )
        }
        return RuleResult.Allowed
    }

    fun checkRegistrationSelection(
        date: PosyanduDate?,
        selectedCount: Int,
        alreadyMeasuredCount: Int = 0,
        today: LocalDate = WitaDate.todayWita(),
    ): RuleResult {
        checkRegistrationDate(date, today).let { result ->
            if (result is RuleResult.Blocked) return result
        }

        if (selectedCount <= 0) {
            return RuleResult.Blocked("Pilih minimal satu anak.")
        }
        if (selectedCount > MAX_CHILDREN_PER_REGISTRATION) {
            return RuleResult.Blocked(
                "Maksimal $MAX_CHILDREN_PER_REGISTRATION anak dalam satu pendaftaran."
            )
        }
        if (alreadyMeasuredCount >= selectedCount) {
            return RuleResult.Blocked("Semua anak yang dipilih sudah diukur.")
        }
        return RuleResult.Allowed
    }

    /**
     * Kader boleh merapikan entri pada tanggal yang sudah ditutup; Parent tidak.
     * Entri yang sudah diukur tidak dapat dibatalkan siapa pun.
     */
    fun canCancel(
        entry: AttendanceEntry?,
        isKader: Boolean,
        date: PosyanduDate?,
    ): RuleResult {
        if (entry == null) {
            return RuleResult.Blocked("Entri daftar hadir tidak ditemukan.")
        }
        if (entry.status == AttendanceStatus.MEASURED) {
            return RuleResult.Blocked(
                "Anak sudah diukur pada tanggal ini dan tidak dapat dibatalkan."
            )
        }
        if (entry.status == AttendanceStatus.CANCELED) {
            return RuleResult.Blocked("Pendaftaran anak sudah dibatalkan.")
        }
        if (!isKader) {
            if (date == null) {
                return RuleResult.Blocked("Tanggal posyandu tidak ditemukan.")
            }
            if (date.status != PosyanduStatus.OPEN) {
                return RuleResult.Blocked(
                    "Pendaftaran sudah ditutup; pembatalan tidak dapat dilakukan."
                )
            }
        }
        return RuleResult.Allowed
    }

    /**
     * Pengukuran hanya untuk anak `verified` yang punya entri daftar hadir
     * tidak `canceled` pada tanggal `open` dan tidak di masa depan.
     * Entri `measured` tetap boleh karena RPC memakai jalur koreksi.
     */
    fun canMeasure(
        child: AttendanceChild?,
        entry: AttendanceEntry?,
        date: PosyanduDate?,
        today: LocalDate = WitaDate.todayWita(),
    ): RuleResult {
        if (child == null) {
            return RuleResult.Blocked("Data anak tidak ditemukan.")
        }
        if (child.validationStatus != ValidationStatus.VERIFIED) {
            return RuleResult.Blocked(
                "Validasi identitas anak terlebih dahulu sebelum mengukur."
            )
        }
        if (date == null) {
            return RuleResult.Blocked("Tanggal posyandu tidak ditemukan.")
        }
        if (date.status != PosyanduStatus.OPEN) {
            return RuleResult.Blocked("Pendaftaran posyandu sudah ditutup.")
        }
        if (date.date.isAfter(today)) {
            return RuleResult.Blocked(
                "Pengukuran belum dapat dilakukan sebelum tanggal posyandu."
            )
        }
        if (entry == null) {
            return RuleResult.Blocked(
                "Anak belum terdaftar pada tanggal ini; tambahkan walk-in terlebih dahulu."
            )
        }
        if (entry.status == AttendanceStatus.CANCELED) {
            return RuleResult.Blocked(
                "Pendaftaran anak dibatalkan; daftarkan ulang sebelum mengukur."
            )
        }
        return RuleResult.Allowed
    }

    /**
     * Rentang sama dengan validasi `save_measurement` di database agar pesan
     * yang tampil di aplikasi identik dengan pesan server.
     */
    fun validateMeasurement(
        weightKg: Double?,
        heightCm: Double?,
        headCm: Double? = null,
        armCm: Double? = null,
    ): RuleResult {
        if (weightKg == null || heightCm == null ||
            !weightKg.isFinite() || !heightCm.isFinite()
        ) {
            return RuleResult.Blocked("Berat badan dan tinggi badan wajib diisi.")
        }
        if (weightKg < 0.5 || weightKg > 50) {
            return RuleResult.Blocked(
                "Berat badan harus berada di antara 0,5 dan 50 kg."
            )
        }
        if (heightCm < 20 || heightCm > 150) {
            return RuleResult.Blocked(
                "Tinggi badan harus berada di antara 20 dan 150 cm."
            )
        }
        if (headCm != null && (!headCm.isFinite() || headCm < 20 || headCm > 60)) {
            return RuleResult.Blocked(
                "Lingkar kepala harus berada di antara 20 dan 60 cm."
            )
        }
        if (armCm != null && (!armCm.isFinite() || armCm < 5 || armCm > 30)) {
            return RuleResult.Blocked(
                "Lingkar lengan harus berada di antara 5 dan 30 cm."
            )
        }
        return RuleResult.Allowed
    }
}
