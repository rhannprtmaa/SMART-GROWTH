package id.co.raihan.smartgrowth.data.supabase

import android.util.Log
import id.co.raihan.smartgrowth.data.dto.AttendanceItemDto
import id.co.raihan.smartgrowth.data.dto.AttendanceItemWithChildDto
import id.co.raihan.smartgrowth.data.dto.ChildDetailDto
import id.co.raihan.smartgrowth.data.dto.MeasurementDto
import id.co.raihan.smartgrowth.data.dto.PosyanduDateDto
import id.co.raihan.smartgrowth.data.model.AttendanceEntry
import id.co.raihan.smartgrowth.data.model.ChildSummary
import id.co.raihan.smartgrowth.data.model.MeasurementRecord
import id.co.raihan.smartgrowth.data.model.PosyanduDate
import id.co.raihan.smartgrowth.data.model.toDomain
import id.co.raihan.smartgrowth.data.utils.WitaDate
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate

/**
 * Satu-satunya jalur Android ke tabel Posyandu.
 *
 * Semua penulisan memakai RPC database (DB-07/DB-08); aplikasi tidak menulis
 * langsung ke `posyandu_dates`, `attendance_items`, atau `measurements`.
 * Pembacaan memakai PostgREST dan tetap dibatasi RLS per role.
 *
 * Fungsi mengembalikan [Result] seperti service lama. Pesan error untuk UI
 * dipetakan oleh `PosyanduErrors`, bukan dari service ini, dan log hanya
 * mencatat jenis error tanpa data pribadi.
 */
class PosyanduService {

    private val supabase = SupabaseConfig.client

    // ---------------------------------------------------------------
    // Baca
    // ---------------------------------------------------------------

    suspend fun getActiveDate(): Result<PosyanduDate?> = safeCall("memuat tanggal aktif") {
        supabase
            .from("posyandu_dates")
            .select(dateColumns) {
                filter { eq("status", "open") }
                limit(1)
            }
            .decodeList<PosyanduDateDto>()
            .firstOrNull()
            ?.toDomain()
    }

    suspend fun getDates(limit: Int = 30): Result<List<PosyanduDate>> = safeCall("memuat riwayat tanggal") {
        supabase
            .from("posyandu_dates")
            .select(dateColumns) {
                order("posyandu_date", Order.DESCENDING)
                limit(limit.toLong())
            }
            .decodeList<PosyanduDateDto>()
            .mapNotNull { it.toDomain() }
    }

    /**
     * Tanggal terakhir yang relevan untuk pengguna. Untuk Parent, RLS hanya
     * mengembalikan tanggal `open` atau tanggal yang pernah diikuti, sehingga
     * baris pertama adalah tanggal terakhir miliknya.
     */
    suspend fun getLatestDate(): Result<PosyanduDate?> = safeCall("memuat tanggal terakhir") {
        supabase
            .from("posyandu_dates")
            .select(dateColumns) {
                order("posyandu_date", Order.DESCENDING)
                limit(1)
            }
            .decodeList<PosyanduDateDto>()
            .firstOrNull()
            ?.toDomain()
    }

    suspend fun getDate(date: LocalDate): Result<PosyanduDate?> = safeCall("memuat tanggal posyandu") {
        supabase
            .from("posyandu_dates")
            .select(dateColumns) {
                filter { eq("posyandu_date", WitaDate.toIso(date)) }
                limit(1)
            }
            .decodeList<PosyanduDateDto>()
            .firstOrNull()
            ?.toDomain()
    }

    suspend fun getAttendance(date: LocalDate): Result<List<AttendanceEntry>> =
        safeCall("memuat daftar hadir") {
            supabase
                .from("attendance_items")
                .select(attendanceColumns) {
                    filter { eq("attendance_date", WitaDate.toIso(date)) }
                    order("child_id", Order.ASCENDING)
                }
                .decodeList<AttendanceItemWithChildDto>()
                .mapNotNull { it.toDomain() }
        }

    /**
     * Parent hanya menerima anak miliknya, Kader menerima semua anak; batas
     * ini ditegakkan RLS, bukan filter di aplikasi.
     */
    suspend fun getChildren(): Result<List<ChildSummary>> = safeCall("memuat data anak") {
        supabase
            .from("children")
            .select(childColumns) {
                order("name", Order.ASCENDING)
            }
            .decodeList<ChildDetailDto>()
            .map { it.toDomain() }
    }

    suspend fun getChild(childId: Int): Result<ChildSummary> = safeCall("memuat data anak") {
        val child = supabase
            .from("children")
            .select(childColumns) {
                filter { eq("id", childId) }
                limit(1)
            }
            .decodeList<ChildDetailDto>()
            .firstOrNull()
            ?: error("Data anak tidak ditemukan")
        child.toDomain()
    }

    // ---------------------------------------------------------------
    // Tanggal posyandu (Kader)
    // ---------------------------------------------------------------

    suspend fun openDate(date: LocalDate): Result<PosyanduDate> = safeCall("membuka tanggal posyandu") {
        supabase.postgrest
            .rpc("open_posyandu_date", dateParams(date))
            .decodeAs<PosyanduDateDto>()
            .toDomain()
            ?: error("Tanggal posyandu tidak valid")
    }

    suspend fun updateDate(id: Long, newDate: LocalDate): Result<PosyanduDate> =
        safeCall("mengubah tanggal posyandu") {
            val params = buildJsonObject {
                put("p_id", id)
                put("p_new_date", WitaDate.toIso(newDate))
            }
            supabase.postgrest
                .rpc("update_posyandu_date", params)
                .decodeAs<PosyanduDateDto>()
                .toDomain()
                ?: error("Tanggal posyandu tidak valid")
        }

    suspend fun closeDate(id: Long): Result<PosyanduDate> = safeCall("menutup tanggal posyandu") {
        supabase.postgrest
            .rpc("close_posyandu_date", idParams(id))
            .decodeAs<PosyanduDateDto>()
            .toDomain()
            ?: error("Tanggal posyandu tidak valid")
    }

    suspend fun reopenDate(id: Long): Result<PosyanduDate> = safeCall("membuka kembali tanggal posyandu") {
        supabase.postgrest
            .rpc("reopen_posyandu_date", idParams(id))
            .decodeAs<PosyanduDateDto>()
            .toDomain()
            ?: error("Tanggal posyandu tidak valid")
    }

    // ---------------------------------------------------------------
    // Daftar hadir
    // ---------------------------------------------------------------

    suspend fun registerAttendance(
        date: LocalDate,
        childIds: List<Int>,
    ): Result<List<AttendanceEntry>> = safeCall("mendaftarkan anak") {
        val params = buildJsonObject {
            put("p_date", WitaDate.toIso(date))
            put(
                "p_child_ids",
                buildJsonArray {
                    childIds.distinct().forEach { add(it) }
                }
            )
        }
        supabase.postgrest
            .rpc("register_attendance", params)
            .decodeList<AttendanceItemDto>()
            .mapNotNull { it.toDomain() }
    }

    suspend fun cancelAttendance(
        date: LocalDate,
        childId: Int,
    ): Result<AttendanceEntry> = safeCall("membatalkan pendaftaran") {
        val params = buildJsonObject {
            put("p_date", WitaDate.toIso(date))
            put("p_child_id", childId)
        }
        supabase.postgrest
            .rpc("cancel_attendance", params)
            .decodeAs<AttendanceItemDto>()
            .toDomain()
            ?: error("Entri daftar hadir tidak valid")
    }

    suspend fun addWalkIn(
        date: LocalDate,
        childId: Int,
    ): Result<AttendanceEntry> = safeCall("menambah walk-in") {
        val params = buildJsonObject {
            put("p_date", WitaDate.toIso(date))
            put("p_child_id", childId)
        }
        supabase.postgrest
            .rpc("add_walk_in", params)
            .decodeAs<AttendanceItemDto>()
            .toDomain()
            ?: error("Entri daftar hadir tidak valid")
    }

    // ---------------------------------------------------------------
    // Validasi anak (Kader)
    // ---------------------------------------------------------------

    suspend fun verifyChild(
        childId: Int,
        name: String? = null,
        nik: String? = null,
        gender: String? = null,
        birth: LocalDate? = null,
        note: String? = null,
    ): Result<ChildSummary> = safeCall("memvalidasi anak") {
        val params = buildJsonObject {
            put("p_child_id", childId)
            put("p_name", name)
            put("p_nik", nik)
            put("p_gender", gender)
            put("p_birth", birth?.let(WitaDate::toIso))
            put("p_note", note)
        }
        supabase.postgrest
            .rpc("verify_child", params)
            .decodeAs<ChildDetailDto>()
            .toDomain()
    }

    suspend fun rejectChild(
        childId: Int,
        note: String,
    ): Result<ChildSummary> = safeCall("menolak data anak") {
        val params = buildJsonObject {
            put("p_child_id", childId)
            put("p_note", note)
        }
        supabase.postgrest
            .rpc("reject_child", params)
            .decodeAs<ChildDetailDto>()
            .toDomain()
    }

    // ---------------------------------------------------------------
    // Pengukuran (Kader)
    // ---------------------------------------------------------------

    /**
     * Pengukuran yang sudah ada pada tanggal tersebut, dipakai untuk mode
     * koreksi. Mengembalikan null bila anak belum diukur.
     */
    suspend fun getMeasurement(
        date: LocalDate,
        childId: Int,
    ): Result<MeasurementRecord?> = safeCall("memuat pengukuran") {
        supabase
            .from("measurements")
            .select(measurementColumns) {
                filter {
                    eq("children_id", childId)
                    eq("measure_date", WitaDate.toIso(date))
                }
                limit(1)
            }
            .decodeList<MeasurementDto>()
            .firstOrNull()
            ?.toDomain()
    }

    /**
     * Simpan atau koreksi pengukuran. `headCm`/`armCm` opsional.
     * Sumber `device` disiapkan untuk fase 2 dan wajib menyertakan deviceId.
     */
    suspend fun saveMeasurement(
        date: LocalDate,
        childId: Int,
        weightKg: Double,
        heightCm: Double,
        headCm: Double? = null,
        armCm: Double? = null,
        source: String = "manual",
        deviceId: String? = null,
    ): Result<MeasurementRecord> = safeCall("menyimpan pengukuran") {
        val params = buildJsonObject {
            put("p_date", WitaDate.toIso(date))
            put("p_child_id", childId)
            put("p_weight", weightKg)
            put("p_height", heightCm)
            put("p_head", headCm)
            put("p_arm", armCm)
            put("p_source", source)
            put("p_device_id", deviceId)
        }
        supabase.postgrest
            .rpc("save_measurement", params)
            .decodeAs<MeasurementDto>()
            .toDomain()
            ?: error("Pengukuran tidak valid")
    }

    // ---------------------------------------------------------------
    // Internal
    // ---------------------------------------------------------------

    private suspend fun <T> safeCall(action: String, block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: Exception) {
            // Jangan log pesan mentah: error database dapat memuat NIK.
            Log.e("PosyanduService", "Gagal $action (${e.javaClass.simpleName})")
            Result.failure(e)
        }
    }

    private fun dateParams(date: LocalDate): JsonObject = buildJsonObject {
        put("p_date", WitaDate.toIso(date))
    }

    private fun idParams(id: Long): JsonObject = buildJsonObject {
        put("p_id", id)
    }

    private companion object {
        val dateColumns = Columns.raw(
            """
            id,
            posyandu_date,
            status,
            opened_by,
            opened_at,
            closed_by,
            closed_at,
            created_at,
            updated_at
            """.trimIndent()
        )

        // children punya dua FK ke users (users_id dan verified_by). Hint FK
        // wajib agar PostgREST tidak menolak dengan PGRST201.
        val attendanceColumns = Columns.raw(
            """
            id,
            attendance_date,
            child_id,
            status,
            source,
            measurement_id,
            created_at,
            updated_at,
            children(
                id,
                users_id,
                name,
                nik,
                gender,
                birth,
                child_no,
                validation_status,
                users!children_users_id_fkey(name)
            )
            """.trimIndent()
        )

        val childColumns = Columns.raw(
            """
            id,
            users_id,
            name,
            nik,
            gender,
            birth,
            child_no,
            status,
            validation_status,
            verified_by,
            verified_at,
            verification_note,
            "heightCm",
            "weightKg",
            "headCm",
            "armCm",
            users!children_users_id_fkey(name),
            created_at
            """.trimIndent()
        )

        val measurementColumns = Columns.raw(
            """
            id,
            children_id,
            measured_at,
            measure_date,
            "heightCm",
            "weightKg",
            "headCm",
            "armCm",
            source,
            device_id,
            measured_by,
            updated_by,
            updated_at,
            created_at
            """.trimIndent()
        )
    }
}
