package id.co.raihan.smartgrowth.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Bentuk data mentah (wire) tabel posyandu.
 *
 * Nama properti memakai camelCase agar konsisten dengan kode Kotlin, sedangkan
 * [SerialName] mengikuti nama kolom Postgres. Jangan menambahkan logika bisnis
 * di sini; konversi ke model domain dilakukan di `data/model/Posyandu.kt`.
 */

@Serializable
data class PosyanduDateDto(
    @SerialName("id")
    val id: Long,
    @SerialName("posyandu_date")
    val posyanduDate: String,
    @SerialName("status")
    val status: String,
    @SerialName("opened_by")
    val openedBy: String? = null,
    @SerialName("opened_at")
    val openedAt: String? = null,
    @SerialName("closed_by")
    val closedBy: String? = null,
    @SerialName("closed_at")
    val closedAt: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null,
)

@Serializable
data class AttendanceItemDto(
    @SerialName("id")
    val id: Long,
    @SerialName("attendance_date")
    val attendanceDate: String,
    @SerialName("child_id")
    val childId: Int,
    @SerialName("status")
    val status: String,
    @SerialName("source")
    val source: String,
    @SerialName("measurement_id")
    val measurementId: Int? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null,
)

@Serializable
data class AttendanceChildUserDto(
    @SerialName("name")
    val name: String? = null,
)

@Serializable
data class AttendanceChildDto(
    @SerialName("id")
    val id: Int,
    @SerialName("users_id")
    val usersId: String? = null,
    @SerialName("name")
    val name: String? = null,
    @SerialName("nik")
    val nik: String? = null,
    @SerialName("gender")
    val gender: String? = null,
    @SerialName("birth")
    val birth: String? = null,
    @SerialName("child_no")
    val childNo: Int? = null,
    @SerialName("validation_status")
    val validationStatus: String? = null,
    @SerialName("users")
    val parent: AttendanceChildUserDto? = null,
)

@Serializable
data class AttendanceItemWithChildDto(
    @SerialName("id")
    val id: Long,
    @SerialName("attendance_date")
    val attendanceDate: String,
    @SerialName("child_id")
    val childId: Int,
    @SerialName("status")
    val status: String,
    @SerialName("source")
    val source: String,
    @SerialName("measurement_id")
    val measurementId: Int? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null,
    @SerialName("children")
    val child: AttendanceChildDto? = null,
)

@Serializable
data class ChildDetailDto(
    @SerialName("id")
    val id: Int,
    @SerialName("users_id")
    val usersId: String? = null,
    @SerialName("name")
    val name: String? = null,
    @SerialName("nik")
    val nik: String? = null,
    @SerialName("gender")
    val gender: String? = null,
    @SerialName("birth")
    val birth: String? = null,
    @SerialName("child_no")
    val childNo: Int? = null,
    @SerialName("status")
    val status: String? = null,
    @SerialName("validation_status")
    val validationStatus: String? = null,
    @SerialName("verified_by")
    val verifiedBy: String? = null,
    @SerialName("verified_at")
    val verifiedAt: String? = null,
    @SerialName("verification_note")
    val verificationNote: String? = null,
    @SerialName("heightCm")
    val heightCm: Double? = null,
    @SerialName("weightKg")
    val weightKg: Double? = null,
    @SerialName("headCm")
    val headCm: Double? = null,
    @SerialName("armCm")
    val armCm: Double? = null,
    @SerialName("users")
    val parent: AttendanceChildUserDto? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
)

@Serializable
data class MeasurementDto(
    @SerialName("id")
    val id: Int,
    @SerialName("children_id")
    val childrenId: Int? = null,
    @SerialName("measured_at")
    val measuredAt: String? = null,
    @SerialName("measure_date")
    val measureDate: String? = null,
    @SerialName("heightCm")
    val heightCm: Double? = null,
    @SerialName("weightKg")
    val weightKg: Double? = null,
    @SerialName("headCm")
    val headCm: Double? = null,
    @SerialName("armCm")
    val armCm: Double? = null,
    @SerialName("source")
    val source: String? = null,
    @SerialName("device_id")
    val deviceId: String? = null,
    @SerialName("measured_by")
    val measuredBy: String? = null,
    @SerialName("updated_by")
    val updatedBy: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
)
