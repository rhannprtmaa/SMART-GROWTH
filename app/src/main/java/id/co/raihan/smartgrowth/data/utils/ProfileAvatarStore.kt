package id.co.raihan.smartgrowth.data.utils

import android.content.Context

/**
 * Preset avatar profil yang bisa dipilih pengguna. Pilihan disimpan lokal
 * per akun di perangkat (tidak diunggah ke Storage/DB).
 */
enum class ParentAvatar(val storageKey: String) {
    MALE("male"),
    FEMALE("female"),
    NEUTRAL("neutral")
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
