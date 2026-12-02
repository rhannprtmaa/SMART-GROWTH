package id.co.raihan.smartgrowth.data.utils

import id.co.raihan.smartgrowth.data.model.AttendanceChild
import id.co.raihan.smartgrowth.data.model.AttendanceEntry
import id.co.raihan.smartgrowth.data.model.AttendanceSource
import id.co.raihan.smartgrowth.data.model.AttendanceStatus
import id.co.raihan.smartgrowth.data.model.PosyanduDate
import id.co.raihan.smartgrowth.data.model.PosyanduStatus
import id.co.raihan.smartgrowth.data.model.ValidationStatus
import id.co.raihan.smartgrowth.data.model.isKaderRole
import id.co.raihan.smartgrowth.data.model.isParentRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PosyanduRulesTest {

    private val today = LocalDate.of(2026, 12, 1)

    private fun date(
        date: LocalDate = today,
        status: PosyanduStatus = PosyanduStatus.OPEN,
    ) = PosyanduDate(id = 1, date = date, status = status)

    private fun child(
        validation: ValidationStatus = ValidationStatus.VERIFIED,
    ) = AttendanceChild(
        id = 10,
        usersId = "user",
        name = "Aisyah",
        nik = null,
        gender = "P",
        birth = LocalDate.of(2025, 1, 1),
        childNo = 1,
        validationStatus = validation,
    )

    private fun entry(
        status: AttendanceStatus = AttendanceStatus.REGISTERED,
        date: LocalDate = today,
    ) = AttendanceEntry(
        id = 100,
        date = date,
        childId = 10,
        status = status,
        source = AttendanceSource.PARENT,
        measurementId = null,
        child = child(),
    )

    private fun assertAllowed(result: RuleResult) {
        assertTrue("Harus diizinkan, hasil: $result", result.isAllowed)
    }

    private fun assertBlocked(result: RuleResult, reasonPart: String) {
        assertTrue("Harus ditolak, hasil: $result", result is RuleResult.Blocked)
        assertTrue(
            "Alasan harus memuat '$reasonPart', hasil: ${(result as RuleResult.Blocked).reason}",
            result.reason.contains(reasonPart)
        )
    }

    // BR-12 / BR-16: hanya tanggal open dan >= hari ini untuk pendaftaran.
    @Test
    fun `pendaftaran hanya untuk tanggal open hari ini atau mendatang`() {
        assertAllowed(
            PosyanduRules.checkRegistrationDate(date(today), today)
        )
        assertAllowed(
            PosyanduRules.checkRegistrationDate(date(today.plusDays(1)), today)
        )
        assertBlocked(
            PosyanduRules.checkRegistrationDate(date(today.minusDays(1)), today),
            "sudah lewat"
        )
        assertBlocked(
            PosyanduRules.checkRegistrationDate(
                date(today, PosyanduStatus.CLOSED),
                today
            ),
            "sudah ditutup"
        )
        assertBlocked(
            PosyanduRules.checkRegistrationDate(null, today),
            "Belum ada tanggal"
        )
    }

    @Test
    fun `pilihan anak minimal satu maksimal tiga`() {
        assertBlocked(
            PosyanduRules.checkRegistrationSelection(date(), 0, today = today),
            "minimal satu"
        )
        assertAllowed(
            PosyanduRules.checkRegistrationSelection(date(), 3, today = today)
        )
        assertBlocked(
            PosyanduRules.checkRegistrationSelection(date(), 4, today = today),
            "Maksimal 3"
        )
    }

    @Test
    fun `pilihan yang semuanya sudah diukur ditolak`() {
        assertBlocked(
            PosyanduRules.checkRegistrationSelection(
                date = date(),
                selectedCount = 2,
                alreadyMeasuredCount = 2,
                today = today
            ),
            "sudah diukur"
        )
    }

    @Test
    fun `pilihan yang sebagian sudah diukur tetap boleh`() {
        assertAllowed(
            PosyanduRules.checkRegistrationSelection(
                date = date(),
                selectedCount = 2,
                alreadyMeasuredCount = 1,
                today = today
            )
        )
    }

    // BR-10 / BR-16: Parent tidak bisa batal setelah diukur atau saat closed.
    @Test
    fun `pembatalan mengikuti status entri dan role`() {
        assertBlocked(
            PosyanduRules.canCancel(null, isKader = false, date = date()),
            "tidak ditemukan"
        )
        assertBlocked(
            PosyanduRules.canCancel(
                entry(AttendanceStatus.MEASURED),
                isKader = false,
                date = date()
            ),
            "sudah diukur"
        )
        assertBlocked(
            PosyanduRules.canCancel(
                entry(),
                isKader = false,
                date = date(status = PosyanduStatus.CLOSED)
            ),
            "sudah ditutup"
        )
        assertAllowed(
            PosyanduRules.canCancel(
                entry(),
                isKader = false,
                date = date()
            )
        )
        assertAllowed(
            PosyanduRules.canCancel(
                entry(),
                isKader = true,
                date = date(status = PosyanduStatus.CLOSED)
            )
        )
        assertBlocked(
            PosyanduRules.canCancel(
                entry(AttendanceStatus.CANCELED),
                isKader = false,
                date = date()
            ),
            "sudah dibatalkan"
        )
    }

    // BR-05 / BR-13 / BR-20 / BR-21: ukur hanya anak verified dari daftar hadir.
    @Test
    fun `pengukuran menolak anak belum verified`() {
        assertBlocked(
            PosyanduRules.canMeasure(
                child(ValidationStatus.PENDING),
                entry(),
                date(),
                today
            ),
            "Validasi identitas"
        )
        assertBlocked(
            PosyanduRules.canMeasure(
                child(ValidationStatus.REJECTED),
                entry(),
                date(),
                today
            ),
            "Validasi identitas"
        )
    }

    @Test
    fun `pengukuran wajib punya entri daftar hadir`() {
        assertBlocked(
            PosyanduRules.canMeasure(child(), null, date(), today),
            "belum terdaftar"
        )
        assertBlocked(
            PosyanduRules.canMeasure(
                child(),
                entry(AttendanceStatus.CANCELED),
                date(),
                today
            ),
            "dibatalkan"
        )
    }

    @Test
    fun `pengukuran mengikuti status tanggal`() {
        assertBlocked(
            PosyanduRules.canMeasure(
                child(),
                entry(),
                date(today, PosyanduStatus.CLOSED),
                today
            ),
            "sudah ditutup"
        )
        assertBlocked(
            PosyanduRules.canMeasure(
                child(),
                entry(date = today.plusDays(1)),
                date(today.plusDays(1)),
                today
            ),
            "belum dapat dilakukan"
        )
        assertBlocked(
            PosyanduRules.canMeasure(child(), entry(), null, today),
            "tidak ditemukan"
        )
    }

    @Test
    fun `pengukuran diizinkan dan koreksi entri measured tetap boleh`() {
        assertAllowed(
            PosyanduRules.canMeasure(child(), entry(), date(), today)
        )
        assertAllowed(
            PosyanduRules.canMeasure(
                child(),
                entry(AttendanceStatus.MEASURED),
                date(),
                today
            )
        )
    }

    // BR-03: koreksi memakai baris yang sama; rentang sama dengan RPC.
    @Test
    fun `validasi pengukuran memakai rentang database`() {
        assertAllowed(
            PosyanduRules.validateMeasurement(
                weightKg = 10.5,
                heightCm = 80.0
            )
        )
        assertAllowed(
            PosyanduRules.validateMeasurement(
                weightKg = 0.5,
                heightCm = 20.0
            )
        )
        assertAllowed(
            PosyanduRules.validateMeasurement(
                weightKg = 50.0,
                heightCm = 150.0,
                headCm = 60.0,
                armCm = 30.0
            )
        )
        assertBlocked(
            PosyanduRules.validateMeasurement(null, 80.0),
            "wajib diisi"
        )
        assertBlocked(
            PosyanduRules.validateMeasurement(10.0, null),
            "wajib diisi"
        )
        assertBlocked(
            PosyanduRules.validateMeasurement(0.4, 80.0),
            "Berat badan"
        )
        assertBlocked(
            PosyanduRules.validateMeasurement(10.0, 19.9),
            "Tinggi badan"
        )
        assertBlocked(
            PosyanduRules.validateMeasurement(10.0, 80.0, headCm = 60.1),
            "Lingkar kepala"
        )
        assertBlocked(
            PosyanduRules.validateMeasurement(10.0, 80.0, headCm = Double.NaN),
            "Lingkar kepala"
        )
        assertBlocked(
            PosyanduRules.validateMeasurement(10.0, 80.0, armCm = 4.9),
            "Lingkar lengan"
        )
        assertBlocked(
            PosyanduRules.validateMeasurement(10.0, 80.0, armCm = Double.NaN),
            "Lingkar lengan"
        )
        assertBlocked(
            PosyanduRules.validateMeasurement(Double.NaN, 80.0),
            "wajib diisi"
        )
    }

    @Test
    fun `validasi pengukuran mengizinkan lk dan lila kosong`() {
        assertAllowed(
            PosyanduRules.validateMeasurement(
                weightKg = 9.2,
                heightCm = 75.5,
                headCm = null,
                armCm = null
            )
        )
    }

    @Test
    fun `role database Admin dipetakan ke Kader`() {
        assertTrue(isKaderRole("Admin"))
        assertFalse(isKaderRole("Parent"))
        assertTrue(isParentRole("Parent"))
        assertFalse(isParentRole("Admin"))
        assertFalse(isKaderRole(null))
    }
}
