package id.co.raihan.smartgrowth.data.model

import id.co.raihan.smartgrowth.data.dto.AttendanceChildDto
import id.co.raihan.smartgrowth.data.dto.AttendanceChildUserDto
import id.co.raihan.smartgrowth.data.dto.AttendanceItemWithChildDto
import id.co.raihan.smartgrowth.data.dto.ChildDetailDto
import id.co.raihan.smartgrowth.data.dto.MeasurementDto
import id.co.raihan.smartgrowth.data.dto.PosyanduDateDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * DATA-07: pemetaan status wire dan ringkasan daftar hadir.
 *
 * Test ini menjaga agar status baru/unknown tidak membuat aplikasi crash dan
 * agar ringkasan tidak menghitung entri batal sebagai peserta aktif.
 */
class PosyanduModelTest {

    @Test
    fun `status wire dipetakan ke enum dan nilai unknown aman`() {
        assertEquals(PosyanduStatus.OPEN, PosyanduStatus.fromWire("open"))
        assertEquals(PosyanduStatus.CLOSED, PosyanduStatus.fromWire("closed"))
        assertEquals(PosyanduStatus.UNKNOWN, PosyanduStatus.fromWire("draft"))
        assertEquals(PosyanduStatus.UNKNOWN, PosyanduStatus.fromWire(null))

        assertEquals(AttendanceStatus.REGISTERED, AttendanceStatus.fromWire("registered"))
        assertEquals(AttendanceStatus.MEASURED, AttendanceStatus.fromWire("measured"))
        assertEquals(AttendanceStatus.CANCELED, AttendanceStatus.fromWire("canceled"))
        assertEquals(AttendanceStatus.UNKNOWN, AttendanceStatus.fromWire("baru"))

        assertEquals(ValidationStatus.PENDING, ValidationStatus.fromWire("pending"))
        assertEquals(ValidationStatus.VERIFIED, ValidationStatus.fromWire("verified"))
        assertEquals(ValidationStatus.REJECTED, ValidationStatus.fromWire("rejected"))
        assertEquals(ValidationStatus.UNKNOWN, ValidationStatus.fromWire("lain"))
    }

    @Test
    fun `parent hanya boleh mengedit anak pending atau rejected`() {
        assertTrue(ValidationStatus.PENDING.canParentEdit)
        assertTrue(ValidationStatus.REJECTED.canParentEdit)
        assertFalse(ValidationStatus.VERIFIED.canParentEdit)
        assertFalse(ValidationStatus.UNKNOWN.canParentEdit)
    }

    @Test
    fun `tanggal posyandu valid dipetakan dan tanggal rusak ditolak`() {
        val valid = PosyanduDateDto(
            id = 7,
            posyanduDate = "2026-12-01",
            status = "open"
        ).toDomain()

        assertEquals(LocalDate.of(2026, 12, 1), valid?.date)
        assertEquals(PosyanduStatus.OPEN, valid?.status)

        assertNull(
            PosyanduDateDto(
                id = 8,
                posyanduDate = "01-12-2026",
                status = "open"
            ).toDomain()
        )
    }

    @Test
    fun `anak pada daftar hadir membawa nama orang tua dan status validasi`() {
        val entry = AttendanceItemWithChildDto(
            id = 100,
            attendanceDate = "2026-12-01",
            childId = 10,
            status = "registered",
            source = "parent",
            child = AttendanceChildDto(
                id = 10,
                name = "  Aisyah  ",
                birth = "2025-01-01",
                validationStatus = "pending",
                parent = AttendanceChildUserDto(name = "Siti")
            )
        ).toDomain()

        assertEquals(LocalDate.of(2026, 12, 1), entry?.date)
        assertEquals(AttendanceStatus.REGISTERED, entry?.status)
        assertEquals(AttendanceSource.PARENT, entry?.source)
        assertEquals("Aisyah", entry?.child?.name)
        assertEquals(ValidationStatus.PENDING, entry?.child?.validationStatus)
        assertEquals("Siti", entry?.child?.parentName)
    }

    @Test
    fun `anak tanpa nama memakai fallback id`() {
        val child = ChildDetailDto(
            id = 42,
            name = " ",
            validationStatus = "verified"
        ).toDomain()

        assertEquals("Anak #42", child.name)
        assertEquals(ValidationStatus.VERIFIED, child.validationStatus)
    }

    @Test
    fun `ringkasan tidak menghitung entri batal sebagai peserta aktif`() {
        val verified = AttendanceChild(
            id = 1,
            usersId = "parent-a",
            name = "Aisyah",
            nik = null,
            gender = "P",
            birth = LocalDate.of(2025, 1, 1),
            childNo = 1,
            validationStatus = ValidationStatus.VERIFIED
        )
        val pending = verified.copy(
            id = 2,
            name = "Bilal",
            validationStatus = ValidationStatus.PENDING
        )

        val entries = listOf(
            entry(1, AttendanceStatus.REGISTERED, verified),
            entry(2, AttendanceStatus.MEASURED, verified),
            entry(3, AttendanceStatus.CANCELED, pending)
        )

        val summary = summarizeAttendance(entries)

        assertEquals(3, summary.total)
        assertEquals(2, summary.active)
        assertEquals(1, summary.registered)
        assertEquals(1, summary.measured)
        assertEquals(1, summary.canceled)
        assertEquals(0, summary.needValidation)
    }

    @Test
    fun `entri aktif yang belum verified dihitung perlu validasi`() {
        val pending = AttendanceChild(
            id = 1,
            usersId = "parent-a",
            name = "Bilal",
            nik = null,
            gender = "L",
            birth = null,
            childNo = 2,
            validationStatus = ValidationStatus.PENDING
        )

        val summary = summarizeAttendance(
            listOf(entry(1, AttendanceStatus.REGISTERED, pending))
        )

        assertEquals(1, summary.needValidation)
    }

    @Test
    fun `measurement memakai measure date dan fallback measured at`() {
        val withMeasureDate = MeasurementDto(
            id = 1,
            childrenId = 10,
            measuredAt = "2026-12-01T08:00:00+08:00",
            measureDate = "2026-12-01",
            weightKg = 10.5,
            heightCm = 80.0
        ).toDomain()

        assertEquals(LocalDate.of(2026, 12, 1), withMeasureDate?.measureDate)
        assertEquals(10, withMeasureDate?.childId)
        assertEquals(10.5, withMeasureDate?.weightKg)

        val fallback = MeasurementDto(
            id = 2,
            childrenId = 10,
            measuredAt = "2026-12-01",
            measureDate = null
        ).toDomain()

        assertEquals(LocalDate.of(2026, 12, 1), fallback?.measureDate)

        assertNull(
            MeasurementDto(
                id = 3,
                childrenId = 10,
                measuredAt = null,
                measureDate = null
            ).toDomain()
        )
    }

    private fun entry(
        id: Long,
        status: AttendanceStatus,
        child: AttendanceChild,
    ) = AttendanceEntry(
        id = id,
        date = LocalDate.of(2026, 12, 1),
        childId = child.id,
        status = status,
        source = AttendanceSource.PARENT,
        measurementId = null,
        child = child
    )
}
