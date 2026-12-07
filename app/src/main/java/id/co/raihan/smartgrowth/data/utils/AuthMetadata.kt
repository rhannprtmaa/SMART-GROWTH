package id.co.raihan.smartgrowth.data.utils

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive

object AuthMetadata {

    const val MUST_CHANGE_PASSWORD = "must_change_password"

    fun isPasswordChangeRequired(metadata: JsonObject?): Boolean {
        return metadata
            ?.get(MUST_CHANGE_PASSWORD)
            ?.jsonPrimitive
            ?.booleanOrNull == true
    }
}
