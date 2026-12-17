package id.co.raihan.smartgrowth.data.supabase

import android.util.Log
import id.co.raihan.smartgrowth.data.dto.AllChildDto
import id.co.raihan.smartgrowth.data.dto.ChildDto
import id.co.raihan.smartgrowth.data.dto.ChildWithMeasureDto
import id.co.raihan.smartgrowth.data.dto.CountChildWithMeasureDto
import id.co.raihan.smartgrowth.data.dto.InsertMeasureAiDto
import id.co.raihan.smartgrowth.data.dto.InsertNewChildDto
import id.co.raihan.smartgrowth.data.dto.UpdateChildDto
import id.co.raihan.smartgrowth.data.model.NewMeasure
import id.co.raihan.smartgrowth.data.model.UpdateProfileChild
import id.co.raihan.smartgrowth.data.retrofit.ApiConfig
import id.co.raihan.smartgrowth.data.retrofit.response.RecomendasiAiResponse
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns

class ChildService {

    private val supabase = SupabaseConfig.client
    private val AiApiService = ApiConfig.getAiApiService()

    /**
     * @param parentId diisi untuk Parent agar query dibatasi ke anak sendiri.
     * Kader mengirim null dan tetap melihat semua anak.
     */
    suspend fun getAllChild(parentId: String? = null): Result<List<AllChildDto>> {
        return try {
            val selector = Columns.raw(
                """
                id,
                name,
                nik,
                users!children_users_id_fkey(name)
            """.trimIndent()
            )
            val result = supabase
                .from("children")
                .select(selector) {
                    if (parentId != null) {
                        filter { eq("users_id", parentId) }
                    }
                }
                .decodeList<AllChildDto>()
            Log.d("ChildService", "Get all child success: ${result.size} data")
            Result.success(result)
        } catch (e: Exception) {
            Log.d("ChildService", "Get all child failed: $e")
            Result.failure(e)
        }
    }

    suspend fun getChildWithMeasureById(id: Int): Result<ChildWithMeasureDto> {
        return try {
            val select = Columns.raw(
                """
                id,
                name,
                gender,
                birth,
                measurements(
                    id,
                    measured_at,
                    heightCm,
                    weightKg,
                    armCm,
                    headCm
                )
                """.trimIndent()
            )
            val child = supabase
                .from("children")
                .select(select) {
                    filter {
                        eq("id", id)
                    }
                }
                .decodeSingle<ChildWithMeasureDto>()
            Log.d("ChildService", "Get Child with measured By id sukses: $id")
            Result.success(child)
        } catch (e: Exception) {
            Log.e("ChildService", "Get Child with measured  By id GAGAL", e)
            Result.failure(e)
        }

    }

    suspend fun getCountChildWithMeasure(
        parentId: String? = null
    ): Result<List<CountChildWithMeasureDto>> {
        return try {
            val select = Columns.raw(
                """
                id,
                name,
                measurements(
                    id,
                    measured_at
                )
                """.trimIndent()
            )
            val child = supabase
                .from("children")
                .select(select) {
                    if (parentId != null) {
                        filter { eq("users_id", parentId) }
                    }
                }
                .decodeList<CountChildWithMeasureDto>()
            Result.success(child)
        }catch (e: Exception){
            Log.e("UserService", "Get count child & measure GAGAL", e)
            Result.failure(e)
        }
    }

    suspend fun getChildById(id: Int): Result<ChildDto> {
        return try {
            val select = Columns.raw(
                """
                id,
                users_id,
                name,
                nik,
                gender,
                birth,
                heightCm,
                weightKg,
                headCm,
                validation_status,
                created_at
                """.trimIndent()
            )
            val child = supabase
                .from("children")
                .select(select) {
                    filter {
                        eq("id", id)
                    }
                }
                .decodeSingle<ChildDto>()
            Log.d("UserService", "Get Child By Id sukses: $id")
            Result.success(child)
        } catch (e: Exception) {
            Log.e("UserService", "Get Child  By Id GAGAL", e)
            Result.failure(e)
        }

    }

    /**
     * @param parentId diisi untuk Parent agar riwayat hanya berisi anak sendiri.
     * RLS tetap menjadi pengaman terakhir bila parameter ini terlewat.
     */
    suspend fun getListMeasure(parentId: String? = null): Result<List<ChildWithMeasureDto>> {
        return try {
            val select = Columns.raw(
                """
                id,
                name,
                gender,
                birth,
                measurements(
                    id,
                    measured_at,
                    heightCm,
                    weightKg,
                    armCm,
                    headCm
                )
                """.trimIndent()
            )
            val child = supabase
                .from("children")
                .select(select) {
                    if (parentId != null) {
                        filter { eq("users_id", parentId) }
                    }
                }
                .decodeList<ChildWithMeasureDto>()
            Log.d("UserService", "Get all children & Measure sukses: ${child.size} data")
            Result.success(child)
        } catch (e: Exception) {
            Log.e("UserService", "Get all children & Measure GAGAL", e)
            Result.failure(e)
        }
    }

    suspend fun insertNewMeasureChild(measure: NewMeasure): Result<Unit> {
        return try {
            val result = supabase
                .from("measurements")
                .insert(measure)
            Log.d("UserService", "Insert new Measure sukses: $result")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("UserService", "Insert new Measure GAGAL", e)
            Result.failure(e)
        }
    }

    suspend fun insertNewChildUser(child: InsertNewChildDto): Result<Unit> {
        return try {
            val result = supabase
                .from("children")
                .insert(child)
            Log.d("UserService", "Insert new child sukses: $result")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("UserService", "Insert new child GAGAL", e)
            Result.failure(e)
        }
    }

    suspend fun updateChild(child: UpdateProfileChild): Result<UpdateChildDto> {

        return try {
            val setChild = supabase
                .from("children")
                .update(
                    {
                        set("name", child.name)
                        child.nik?.let { set("nik", it) }
                        set("gender", child.gender)
                        set("birth", child.birth)
                        child.heightCm?.let { set("heightCm", it) }
                        child.weightKg?.let { set("weightKg", it) }
                        child.headCm?.let { set("headCm", it) }
                        child.validationStatus?.let { set("validation_status", it) }
                    }
                ) {
                    select(Columns.raw("id, name"))
                    filter {
                        eq("id", child.id)
                    }
                }
                .decodeSingle<UpdateChildDto>()
            Log.d("UserService", "Update child sukses: ${child.id}")
            Result.success(setChild)
        } catch (e: Exception) {
            Log.e("UserService", "Update child GAGAL", e)
            Result.failure(e)
        }
    }


    suspend fun recommendationAi(insert: InsertMeasureAiDto): Result<RecomendasiAiResponse>{
        return try {
            val response = AiApiService.RekomendasiAi(insert)

            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) {
                    Log.d("ChildService", "Rekomendasi AI sukses: $body")
                    Result.success(body)
                } else {
                    Result.failure(Exception("Response body is null"))
                }
            } else {
                Result.failure(Exception("Error: ${response.code()} ${response.message()}"))
            }

        } catch (e: Exception) {
            Log.e("ChildService", "Rekomendasi AI GAGAL", e)
            Result.failure(e)
        }
    }
}