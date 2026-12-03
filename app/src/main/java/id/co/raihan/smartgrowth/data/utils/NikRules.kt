package id.co.raihan.smartgrowth.data.utils

/**
 * Aturan format NIK di aplikasi.
 *
 * NIK boleh kosong pada data anak, tetapi bila diisi harus tepat 16 digit
 * angka. Validasi ini hanya untuk pengalaman pengguna; database dan proses
 * import tetap memeriksa ulang.
 */
object NikRules {

    const val LENGTH = 16

    const val ERROR_MESSAGE = "NIK harus 16 digit angka"

    fun isComplete(value: String): Boolean =
        value.length == LENGTH && value.all { it.isDigit() }

    fun isValid(value: String): Boolean = value.isBlank() || isComplete(value)

    fun errorMessage(value: String): String? =
        if (isValid(value)) null else ERROR_MESSAGE
}
