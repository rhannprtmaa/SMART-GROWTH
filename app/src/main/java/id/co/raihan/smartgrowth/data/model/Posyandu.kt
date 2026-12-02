package id.co.raihan.smartgrowth.data.model

import id.co.raihan.smartgrowth.data.dto.AttendanceChildDto
import id.co.raihan.smartgrowth.data.dto.AttendanceItemDto
import id.co.raihan.smartgrowth.data.dto.AttendanceItemWithChildDto
import id.co.raihan.smartgrowth.data.dto.ChildDetailDto
import id.co.raihan.smartgrowth.data.dto.MeasurementDto
import id.co.raihan.smartgrowth.data.dto.PosyanduDateDto
import id.co.raihan.smartgrowth.data.utils.WitaDate
import java.time.LocalDate

/**
 * Model domain Posyandu yang dipakai ViewModel dan UI.
 *
 * Nilai wire dari database dipetakan ke enum di sini agar aturan bisnis tidak
 * bergantung pada string mentah. Enum memiliki nilai UNKNOWN agar baris lama
 * atau data tak dikenal tidak membuat aplikasi crash.
 */

enum class PosyanduStatus(val wire: String, val label: String) {
    OPEN("open", "Pendaftaran dibuka"),
    CLOSED("closed", "Pendaftaran ditutup"),
    UNKNOWN("", "Status tidak diketahui");

    companion object {
        fun fromWire(value: String?): PosyanduStatus =
            entries.firstOrNull { it.wire == value } ?: UNKNOWN
    }
}

enum class AttendanceStatus(val wire: String, val label: String) {
    REGISTERED("registered", "Terdaftar"),
    MEASURED("measured", "Selesai"),
    CANCELED("canceled", "Dibatalkan"),
    UNKNOWN("", "Status tidak diketahui");

    companion object {
        fun fromWire(value: String?): AttendanceStatus =
            entries.firstOrNull { it.wire == value } ?: UNKNOWN
    }
}

enum class AttendanceSource(val wire: String, val label: String) {
    PARENT("parent", "Orang tua"),
    KADER("kader", "Kader"),
    UNKNOWN("", "Tidak diketahui");

    companion object {
        fun fromWire(value: String?): AttendanceSource =
            entries.firstOrNull { it.wire == value } ?: UNKNOWN
    }
}

enum class ValidationStatus(val wire: String, val label: String) {
    PENDING("pending", "Menunggu validasi"),
    VERIFIED("verified", "Terverifikasi"),
    REJECTED("rejected", "Ditolak"),
    UNKNOWN("", "Tidak diketahui");

    /** PRD: Parent hanya boleh mengubah anak yang belum diverifikasi. */
    val canParentEdit: Boolean
        get() = this == PENDING || this == REJECTED

    companion object {
        fun fromWire(value: String?): ValidationStatus =
            entries.firstOrNull { it.wire == value } ?: UNKNOWN
    }
}

/** Role database tetap `Admin`; label UI adalah Kader. */
fun isKaderRole(role: String?): Boolean = role.equals("Admin", ignoreCase = true)

fun isParentRole(role: String?): Boolean = role.equals("Parent", ignoreCase = true)

data class PosyanduDate(
    val id: Long,
    val date: LocalDate,
    val status: PosyanduStatus,
    val openedAt: String? = null,
    val closedAt: String? = null,
)

data class AttendanceChild(
    val id: Int,
    val usersId: String?,
    val name: String,
    val nik: String?,
    val gender: String?,
    val birth: LocalDate?,
    val childNo: Int?,
    val validationStatus: ValidationStatus,
    val parentName: String? = null,
)

data class AttendanceSummary(
    val total: Int = 0,
    val registered: Int = 0,
    val measured: Int = 0,
    val canceled: Int = 0,
    val needValidation: Int = 0,
) {
    val active: Int
        get() = registered + measured
}

data class AttendanceEntry(
    val id: Long,
    val date: LocalDate,
    val childId: Int,
    val status: AttendanceStatus,
    val source: AttendanceSource,
    val measurementId: Int?,
    val child: AttendanceChild? = null,
)

data class MeasurementRecord(
    val id: Int,
    val childId: Int,
    val measureDate: LocalDate,
    val weightKg: Double?,
    val heightCm: Double?,
    val headCm: Double?,
    val armCm: Double?,
    val source: String?,
    val updatedAt: String?,
)

data class ChildSummary(
    val id: Int,
    val usersId: String?,
    val name: String,
    val nik: String?,
    val gender: String?,
    val birth: LocalDate?,
    val childNo: Int?,
    val validationStatus: ValidationStatus,
    val verificationNote: String? = null,
    val verifiedAt: String? = null,
    val heightCm: Double? = null,
    val weightKg: Double? = null,
    val headCm: Double? = null,
    val armCm: Double? = null,
    val parentName: String? = null,
)

fun PosyanduDateDto.toDomain(): PosyanduDate? {
    val parsedDate = WitaDate.parse(posyanduDate) ?: return null
    return PosyanduDate(
        id = id,
        date = parsedDate,
        status = PosyanduStatus.fromWire(status),
        openedAt = openedAt,
        closedAt = closedAt,
    )
}

fun AttendanceChildDto.toDomain(): AttendanceChild? {
    val parsedBirth = birth?.let { WitaDate.parse(it) }
    return AttendanceChild(
        id = id,
        usersId = usersId,
        name = name?.trim().takeUnless { it.isNullOrEmpty() } ?: "Anak #$id",
        nik = nik,
        gender = gender,
        birth = parsedBirth,
        childNo = childNo,
        validationStatus = ValidationStatus.fromWire(validationStatus),
        parentName = parent?.name,
    )
}

fun summarizeAttendance(entries: List<AttendanceEntry>): AttendanceSummary {
    val active = entries.filter { it.status != AttendanceStatus.CANCELED }
    return AttendanceSummary(
        total = entries.size,
        registered = entries.count { it.status == AttendanceStatus.REGISTERED },
        measured = entries.count { it.status == AttendanceStatus.MEASURED },
        canceled = entries.count { it.status == AttendanceStatus.CANCELED },
        needValidation = active.count {
            it.child?.validationStatus != ValidationStatus.VERIFIED
        },
    )
}

fun AttendanceItemDto.toDomain(): AttendanceEntry? {
    val parsedDate = WitaDate.parse(attendanceDate) ?: return null
    return AttendanceEntry(
        id = id,
        date = parsedDate,
        childId = childId,
        status = AttendanceStatus.fromWire(status),
        source = AttendanceSource.fromWire(source),
        measurementId = measurementId,
    )
}

fun AttendanceItemWithChildDto.toDomain(): AttendanceEntry? {
    val parsedDate = WitaDate.parse(attendanceDate) ?: return null
    return AttendanceEntry(
        id = id,
        date = parsedDate,
        childId = childId,
        status = AttendanceStatus.fromWire(status),
        source = AttendanceSource.fromWire(source),
        measurementId = measurementId,
        child = child?.toDomain(),
    )
}

fun MeasurementDto.toDomain(): MeasurementRecord? {
    val parsedDate = measureDate?.let { WitaDate.parse(it) }
        ?: measuredAt?.let { WitaDate.parse(it) }
        ?: return null
    return MeasurementRecord(
        id = id,
        childId = childrenId ?: return null,
        measureDate = parsedDate,
        weightKg = weightKg,
        heightCm = heightCm,
        headCm = headCm,
        armCm = armCm,
        source = source,
        updatedAt = updatedAt,
    )
}

fun ChildDetailDto.toDomain(): ChildSummary {
    return ChildSummary(
        id = id,
        usersId = usersId,
        name = name?.trim().takeUnless { it.isNullOrEmpty() } ?: "Anak #$id",
        nik = nik,
        gender = gender,
        birth = birth?.let { WitaDate.parse(it) },
        childNo = childNo,
        validationStatus = ValidationStatus.fromWire(validationStatus),
        verificationNote = verificationNote,
        verifiedAt = verifiedAt,
        heightCm = heightCm,
        weightKg = weightKg,
        headCm = headCm,
        armCm = armCm,
        parentName = parent?.name,
    )
}
