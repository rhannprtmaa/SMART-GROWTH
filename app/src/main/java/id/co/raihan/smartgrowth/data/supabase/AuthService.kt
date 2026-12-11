package id.co.raihan.smartgrowth.data.supabase

import android.util.Log
import id.co.raihan.smartgrowth.data.dto.AccountDto
import id.co.raihan.smartgrowth.data.utils.AuthMetadata
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.IOException

class AuthService {

    private val supabase = SupabaseConfig.client

    suspend fun login(email: String, password: String): Result<Unit> {
        return try {
            supabase.auth.signInWith(Email) {
                this.email = email
                this.password = password
            }
            Log.d("AuthService", "Login berhasil")
            Result.success(Unit)
        } catch (e: Exception) {
            val message = when {
                e is AuthRestException && e.errorCode == AuthErrorCode.InvalidCredentials ->
                    "Email/username atau kata sandi salah"
                e is AuthRestException && e.errorCode == AuthErrorCode.EmailNotConfirmed ->
                    "Email belum dikonfirmasi. Hubungi Kader."
                e is IOException || e.cause is IOException ->
                    "Tidak dapat terhubung ke server. Periksa koneksi internet."
                else -> "Gagal login. Silakan coba lagi."
            }
            Log.e("AuthService", "Login gagal: $message")
            Result.failure(Exception(message))
        }
    }


    suspend fun forgotPassword(email: String): Result<Unit> {
        return try {
            supabase.auth.resetPasswordForEmail(email)
            Log.d("AuthService", "Kirim OTP reset berhasil")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("AuthService", "Kirim OTP reset GAGAL: ${e.message}", e)
            Result.failure(e)
        }
    }



    fun isPasswordChangeRequired(): Boolean {
        return AuthMetadata.isPasswordChangeRequired(
            supabase.auth.currentUserOrNull()?.userMetadata
        )
    }

    suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> {
        return try {
            val currentEmail = supabase.auth.currentUserOrNull()?.email
                ?: return Result.failure(
                    Exception("Sesi login tidak ditemukan. Silakan login ulang.")
                )

            supabase.auth.signInWith(Email) {
                email = currentEmail
                password = currentPassword
            }
            supabase.auth.updateUser {
                password = newPassword
                data = buildJsonObject {
                    put(AuthMetadata.MUST_CHANGE_PASSWORD, false)
                }
            }

            Log.d("AuthService", "Ubah password berhasil")
            Result.success(Unit)
        } catch (e: Exception) {
            val message = when ((e as? AuthRestException)?.errorCode) {
                AuthErrorCode.InvalidCredentials -> "Password saat ini salah"
                AuthErrorCode.SamePassword ->
                    "Password baru harus berbeda dari password saat ini"
                AuthErrorCode.WeakPassword -> "Password baru terlalu lemah"
                AuthErrorCode.ReauthenticationNeeded,
                AuthErrorCode.ReauthNonceMissing ->
                    "Sesi keamanan perlu diperbarui. Silakan login ulang."
                else -> if (e is IOException || e.cause is IOException) {
                    "Tidak dapat terhubung ke server. Periksa koneksi internet."
                } else {
                    "Gagal mengubah password. Silakan coba lagi."
                }
            }
            Log.e("AuthService", "Ubah password gagal: $message")
            Result.failure(Exception(message))
        }
    }

    suspend fun restoreSession(): Boolean {
        return try {
            supabase.auth.loadFromStorage()
            val current = supabase.auth.currentSessionOrNull()
            Log.d("AuthService", "Sesi pengguna dipulihkan: ${current != null}")
            current != null
        } catch (e: Exception) {
            Log.d("AuthService", "error = $e")
            false
        }
    }

    suspend fun register(
        email: String,
        password: String,
    ): Result<AccountDto> {
        return try {
            supabase.auth.signUpWith(Email) {
                this.email = email.trim()
                this.password = password
            }

            val authUserId = supabase.auth.currentUserOrNull()?.id ?: return Result.failure(
                Exception("Auth user tidak ditemukan")
            )
            Log.d("UserService", "id user ditemukan: $authUserId")

            val emailUser = supabase.auth.currentUserOrNull()?.email ?: return Result.failure(
                Exception("Email user tidak ditemukan")
            )

            Result.success(
                AccountDto(
                    id = authUserId,
                    email = emailUser
                )
            )
        } catch (e: Exception) {
            val message = when {
                e.message?.contains("already registered", true) == true ->
                    "Email sudah terdaftar"

                else ->
                    "Gagal membuat akun"
            }
            Log.d("UserService", "Gagal membuat akun: $message")
            Result.failure(Exception(message))
        }
    }

    suspend fun logout(): Result<Unit> {
        return try {
            supabase.auth.signOut()
            Log.d("AuthService", "Logout berhasil")
            supabase.auth.clearSession()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteUser(userId: String): Result<Unit> {
        return try {
            supabase.auth.admin.deleteUser(userId)
            Log.d("AuthService", "Auth user berhasil dihapus: $userId")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("AuthService", "Gagal hapus auth user", e)
            Result.failure(e)
        }
    }


}