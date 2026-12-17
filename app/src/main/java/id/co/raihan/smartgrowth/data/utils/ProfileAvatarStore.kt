package id.co.raihan.smartgrowth.data.utils

import android.content.Context

/**
 * Preset avatar profil chibi yang bisa dipilih pengguna. Pilihan disimpan lokal
 * per akun di perangkat (tidak diunggah ke Storage/DB).
 */
enum class ParentAvatar(val storageKey: String, val label: String) {
    MALE("male", "Ayah"),
    FEMALE("female", "Ibu"),
    NEUTRAL("neutral", "Netral"),
    IBU_HIJAB_PINK("ibu_hijab_pink", "Ibu Hijab"),
    IBU_HIJAB_CREAM("ibu_hijab_cream", "Hijab Krem"),
    AYAH_PECI("ayah_peci", "Ayah Peci"),
    AYAH_KACAMATA("ayah_kacamata", "Ayah Kacamata"),
    IBU_KUNCIR("ibu_kuncir", "Ibu Kuncir"),
    IBU_KACAMATA("ibu_kacamata", "Ibu Kacamata"),
    AYAH_KUMIS("ayah_kumis", "Ayah Kumis"),
    NENEK("nenek", "Nenek"),
    KAKEK("kakek", "Kakek")
}

object ProfileAvatarStore {
    private const val PREFS_NAME = "profile_avatar_prefs"
    private const val KEY_PREFIX = "parent_avatar_"

    fun get(context: Context, userId: String?): ParentAvatar {
        if (userId.isNullOrBlank()) return ParentAvatar.NEUTRAL
        val key = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PREFIX + userId, null)
        return ParentAvatar.entries.firstOrNull { it.storageKey == key }
            ?: ParentAvatar.NEUTRAL
    }

    fun set(context: Context, userId: String?, avatar: ParentAvatar) {
        if (userId.isNullOrBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PREFIX + userId, avatar.storageKey)
            .apply()
    }
}

/**
 * Avatar default yang deterministik dari id/nama untuk tampilan Kader saat
 * pilihan avatar lokal milik Parent tidak tersedia di perangkat Kader.
 */
fun defaultParentAvatar(seed: String?): ParentAvatar {
    if (seed.isNullOrBlank()) return ParentAvatar.NEUTRAL
    val index = (seed.hashCode() and Int.MAX_VALUE) % ParentAvatar.entries.size
    return ParentAvatar.entries[index]
}
