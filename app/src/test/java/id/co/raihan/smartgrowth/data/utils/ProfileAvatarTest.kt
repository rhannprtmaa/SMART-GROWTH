package id.co.raihan.smartgrowth.data.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileAvatarTest {

    @Test
    fun `semua preset avatar parent memiliki storage key dan label unik`() {
        assertEquals(12, ParentAvatar.entries.size)
        assertEquals(12, ParentAvatar.entries.map { it.storageKey }.toSet().size)
        assertEquals(12, ParentAvatar.entries.map { it.label }.toSet().size)
        assertTrue(ParentAvatar.entries.all { it.storageKey.isNotBlank() && it.label.isNotBlank() })
    }

    @Test
    fun `key lama tetap kompatibel`() {
        assertEquals("male", ParentAvatar.MALE.storageKey)
        assertEquals("female", ParentAvatar.FEMALE.storageKey)
        assertEquals("neutral", ParentAvatar.NEUTRAL.storageKey)
    }

    @Test
    fun `avatar default kader deterministik dan tidak null`() {
        assertEquals(defaultParentAvatar("user-123"), defaultParentAvatar("user-123"))
        assertEquals(ParentAvatar.NEUTRAL, defaultParentAvatar(null))
        assertEquals(ParentAvatar.NEUTRAL, defaultParentAvatar("  "))
        assertTrue(defaultParentAvatar("user-123") in ParentAvatar.entries)
    }
}
