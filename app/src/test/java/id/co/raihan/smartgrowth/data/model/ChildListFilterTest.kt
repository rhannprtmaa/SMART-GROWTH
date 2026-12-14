package id.co.raihan.smartgrowth.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ChildListFilterTest {

    @Test
    fun `filter perlu validasi mencakup pending dan rejected`() {
        val result = filterChildren(
            children = children(),
            query = "",
            filter = ChildValidationFilter.NEED_VALIDATION
        )

        assertEquals(2, result.size)
        assertTrue(result.any { it.name == "Aisyah" })
        assertTrue(result.any { it.name == "Bilal" })
    }

    @Test
    fun `filter terverifikasi hanya berisi anak verified`() {
        val result = filterChildren(
            children = children(),
            query = "",
            filter = ChildValidationFilter.VERIFIED
        )

        assertEquals(listOf("Citra"), result.map { it.name })
    }

    @Test
    fun `filter ditolak hanya berisi anak rejected`() {
        val result = filterChildren(
            children = children(),
            query = "",
            filter = ChildValidationFilter.REJECTED
        )

        assertEquals(listOf("Bilal"), result.map { it.name })
    }

    @Test
    fun `pencarian mencocokkan nama anak atau orang tua tanpa membedakan huruf`() {
        val byChild = filterChildren(
            children = children(),
            query = "aisyah",
            filter = ChildValidationFilter.ALL
        )
        assertEquals(listOf("Aisyah"), byChild.map { it.name })

        val byParent = filterChildren(
            children = children(),
            query = "siti",
            filter = ChildValidationFilter.ALL
        )
        assertEquals(listOf("Aisyah"), byParent.map { it.name })
    }

    @Test
    fun `anak yang perlu validasi diurutkan lebih dulu`() {
        val result = filterChildren(
            children = children(),
            query = "",
            filter = ChildValidationFilter.ALL
        )

        assertEquals(listOf("Aisyah", "Bilal", "Citra"), result.map { it.name })
    }

    private fun children(): List<ChildSummary> = listOf(
        child(
            id = 1,
            name = "Citra",
            status = ValidationStatus.VERIFIED,
            parentName = "Dewi"
        ),
        child(
            id = 2,
            name = "Bilal",
            status = ValidationStatus.REJECTED,
            parentName = "Rina"
        ),
        child(
            id = 3,
            name = "Aisyah",
            status = ValidationStatus.PENDING,
            parentName = "Siti"
        )
    )

    private fun child(
        id: Int,
        name: String,
        status: ValidationStatus,
        parentName: String,
    ) = ChildSummary(
        id = id,
        usersId = "parent-$id",
        name = name,
        nik = null,
        gender = "P",
        birth = LocalDate.of(2025, 1, 1),
        childNo = 1,
        validationStatus = status,
        parentName = parentName
    )
}
