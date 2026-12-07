package id.co.raihan.smartgrowth.data.utils

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthMetadataTest {

    @Test
    fun `flag true mewajibkan ganti password`() {
        val metadata = buildJsonObject {
            put(AuthMetadata.MUST_CHANGE_PASSWORD, true)
        }

        assertTrue(AuthMetadata.isPasswordChangeRequired(metadata))
    }

    @Test
    fun `flag false tidak mewajibkan ganti password`() {
        val metadata = buildJsonObject {
            put(AuthMetadata.MUST_CHANGE_PASSWORD, false)
        }

        assertFalse(AuthMetadata.isPasswordChangeRequired(metadata))
    }

    @Test
    fun `metadata tanpa flag tidak mewajibkan ganti password`() {
        val metadata = buildJsonObject {
            put("other", "value")
        }

        assertFalse(AuthMetadata.isPasswordChangeRequired(metadata))
    }

    @Test
    fun `metadata null tidak mewajibkan ganti password`() {
        assertFalse(AuthMetadata.isPasswordChangeRequired(null))
    }
}
