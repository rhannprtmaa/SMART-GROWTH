package id.co.raihan.smartgrowth.ui.screen.attendance

import id.co.raihan.smartgrowth.data.model.AttendanceChild
import id.co.raihan.smartgrowth.data.model.AttendanceEntry
import id.co.raihan.smartgrowth.data.model.AttendanceSource
import id.co.raihan.smartgrowth.data.model.AttendanceStatus
import id.co.raihan.smartgrowth.data.model.ChildSummary
import id.co.raihan.smartgrowth.data.model.PosyanduDate
import id.co.raihan.smartgrowth.data.model.PosyanduStatus
import id.co.raihan.smartgrowth.data.model.ValidationStatus
import id.co.raihan.smartgrowth.data.utils.WitaDate
import java.time.LocalDate

/**
 * Data uji bersama untuk test Compose layar Posyandu.
 *
 * Semua tanggal memakai WITA agar hasilnya sama dengan aturan produksi.
 */
internal fun testToday(): LocalDate = WitaDate.todayWita()

internal fun openDate(
    id: Long = 1L,
    date: LocalDate = testToday(),
): PosyanduDate = PosyanduDate(
    id = id,
    date = date,
    status = PosyanduStatus.OPEN,
)

internal fun closedDate(
    id: Long = 1L,
    date: LocalDate = testToday(),
): PosyanduDate = PosyanduDate(
    id = id,
    date = date,
    status = PosyanduStatus.CLOSED,
)

internal fun testChild(
    id: Int,
    name: String,
    validationStatus: ValidationStatus = ValidationStatus.VERIFIED,
    parentName: String? = "Ibu Sari",
    birth: LocalDate? = testToday().minusYears(2),
): ChildSummary = ChildSummary(
    id = id,
    usersId = "user-$id",
    name = name,
    nik = null,
    gender = "L",
    birth = birth,
    childNo = id,
    validationStatus = validationStatus,
    parentName = parentName,
)

internal fun testAttendanceChild(
    id: Int,
    name: String,
    validationStatus: ValidationStatus = ValidationStatus.VERIFIED,
    parentName: String? = "Ibu Sari",
    birth: LocalDate? = testToday().minusYears(2),
): AttendanceChild = AttendanceChild(
    id = id,
    usersId = "user-$id",
    name = name,
    nik = null,
    gender = "L",
    birth = birth,
    childNo = id,
    validationStatus = validationStatus,
    parentName = parentName,
)

internal fun testEntry(
    id: Long,
    childId: Int,
    status: AttendanceStatus,
    date: LocalDate = testToday(),
    child: AttendanceChild? = null,
    measurementId: Int? = if (status == AttendanceStatus.MEASURED) id.toInt() else null,
): AttendanceEntry = AttendanceEntry(
    id = id,
    date = date,
    childId = childId,
    status = status,
    source = AttendanceSource.PARENT,
    measurementId = measurementId,
    child = child,
)
