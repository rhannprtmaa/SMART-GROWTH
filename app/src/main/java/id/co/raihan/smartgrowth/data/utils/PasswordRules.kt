package id.co.raihan.smartgrowth.data.utils

object PasswordRules {

    const val MIN_LENGTH = 8

    const val CURRENT_REQUIRED = "Password saat ini wajib diisi"
    const val NEW_REQUIRED = "Password baru wajib diisi"
    const val TOO_SHORT = "Password baru minimal 8 karakter"
    const val SAME_AS_CURRENT = "Password baru harus berbeda dari password saat ini"
    const val CONFIRM_MISMATCH = "Konfirmasi password tidak sama"

    fun errorMessage(
        currentPassword: String,
        newPassword: String,
        confirmPassword: String
    ): String? {
        return when {
            currentPassword.isBlank() -> CURRENT_REQUIRED
            newPassword.isBlank() -> NEW_REQUIRED
            newPassword.length < MIN_LENGTH -> TOO_SHORT
            newPassword == currentPassword -> SAME_AS_CURRENT
            newPassword != confirmPassword -> CONFIRM_MISMATCH
            else -> null
        }
    }
}
