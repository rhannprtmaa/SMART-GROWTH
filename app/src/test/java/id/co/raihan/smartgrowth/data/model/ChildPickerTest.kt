package id.co.raihan.smartgrowth.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChildPickerTest {

    @Test
    fun `anak dikelompokkan berdasarkan orang tua dan diurutkan`() {
        val children = listOf(
            child(id = 1, name = "Budi", parentName = "Siti"),
            child(id = 2, name = "Ani", parentName = "Siti"),
            child(id = 3, name = "Cahyo", parentName = "Andi")
        )

        val groups = groupChildrenForPicker(children, query = "")

        assertEquals(listOf("Andi", "Siti"), groups.map { it.parentName })
        assertEquals(listOf("Cahyo"), groups[0].children.map { it.name })
        assertEquals(listOf("Ani", "Budi"), groups[1].children.map { it.name })
    }

    @Test
    fun `pencarian mencocokkan nama orang tua`() {
        val children = listOf(
            child(id = 1, name = "Budi", parentName = "Siti"),
            child(id = 2, name = "Cahyo", parentName = "Andi")
        )

        val groups = groupChildrenForPicker(children, query = "siti")

        assertEquals(listOf("Siti"), groups.map { it.parentName })
        assertEquals(listOf("Budi"), groups.first().children.map { it.name })
    }

    @Test
    fun `pencarian mencocokkan nama anak`() {
        val children = listOf(
            child(id = 1, name = "Budi", parentName = "Siti"),
            child(id = 2, name = "Cahyo", parentName = "Andi")
        )

        val groups = groupChildrenForPicker(children, query = "cahyo")

        assertEquals(listOf("Andi"), groups.map { it.parentName })
    }

    @Test
    fun `orang tua kosong memakai label fallback`() {
        val children = listOf(
            child(id = 1, name = "Budi", parentName = null),
            child(id = 2, name = "Ani", parentName = "   ")
        )

        val groups = groupChildrenForPicker(children, query = "")

        assertEquals(listOf("Orang tua tidak diketahui"), groups.map { it.parentName })
        assertEquals(listOf("Ani", "Budi"), groups.first().children.map { it.name })
    }

    @Test
    fun `pencarian tanpa hasil mengembalikan daftar kosong`() {
        val groups = groupChildrenForPicker(
            children = listOf(child(id = 1, name = "Budi", parentName = "Siti")),
            query = "tidak ada"
        )

        assertTrue(groups.isEmpty())
    }

    @Test
    fun `daftar parent datar disaring berdasarkan nama anak dan diurutkan`() {
        val children = listOf(
            child(id = 1, name = "Budi", parentName = "Siti"),
            child(id = 2, name = "Ani", parentName = "Siti"),
            child(id = 3, name = "Budi Santoso", parentName = "Andi")
        )

        assertEquals(
            listOf("Ani", "Budi", "Budi Santoso"),
            filterChildrenForPicker(children, "").map { it.name }
        )
        assertEquals(
            listOf("Budi", "Budi Santoso"),
            filterChildrenForPicker(children, "budi").map { it.name }
        )
    }

    @Test
    fun `pencarian parent tidak mencocokkan nama orang tua`() {
        val children = listOf(
            child(id = 1, name = "Budi", parentName = "Siti"),
            child(id = 2, name = "Ani", parentName = "Andi")
        )

        assertTrue(filterChildrenForPicker(children, "siti").isEmpty())
    }

    private fun child(id: Int, name: String, parentName: String?) = AllChild(
        id = id,
        name = name,
        nik = "123456789012345$id",
        parentName = parentName
    )
}
