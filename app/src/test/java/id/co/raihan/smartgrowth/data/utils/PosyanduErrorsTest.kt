package id.co.raihan.smartgrowth.data.utils

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class PosyanduErrorsTest {

    @Test
    fun `pesan RPC diekstrak dari JSON PostgREST`() {
        val error = Exception(
            """{"code":"P0001","details":null,"hint":null,"message":"Pendaftaran posyandu sudah ditutup"}"""
        )

        assertEquals(
            "Pendaftaran posyandu sudah ditutup.",
            PosyanduErrors.message(error)
        )
    }

    @Test
    fun `pesan validasi berbahasa Indonesia diteruskan`() {
        val error = Exception(
            """{"message":"Berat badan harus berada di antara 0,5 dan 50 kg"}"""
        )

        assertEquals(
            "Berat badan harus berada di antara 0,5 dan 50 kg.",
            PosyanduErrors.message(error)
        )
    }

    @Test
    fun `constraint daftar hadir dipetakan ramah`() {
        val error = Exception(
            """duplicate key value violates unique constraint "attendance_items_date_child_unique""""
        )

        assertEquals(
            "Anak sudah terdaftar pada tanggal ini.",
            PosyanduErrors.message(error)
        )
    }

    @Test
    fun `constraint pengukuran dipetakan ke saran koreksi`() {
        val error = Exception(
            """duplicate key value violates unique constraint "measurements_children_measure_date_unique""""
        )

        assertEquals(
            "Pengukuran anak pada tanggal ini sudah ada. Gunakan koreksi.",
            PosyanduErrors.message(error)
        )
    }

    @Test
    fun `error JWT menjadi pesan sesi`() {
        assertEquals(
            PosyanduErrors.SESSION,
            PosyanduErrors.message(Exception("JWT expired"))
        )
        assertEquals(
            PosyanduErrors.SESSION,
            PosyanduErrors.message(Exception("Sesi login tidak valid"))
        )
    }

    @Test
    fun `error jaringan menjadi pesan koneksi`() {
        assertEquals(
            PosyanduErrors.NETWORK,
            PosyanduErrors.message(IOException("timeout"))
        )
        assertEquals(
            PosyanduErrors.NETWORK,
            PosyanduErrors.message(Exception("gagal", IOException("offline")))
        )
    }

    @Test
    fun `permission denied menjadi pesan akses`() {
        assertEquals(
            PosyanduErrors.FORBIDDEN,
            PosyanduErrors.message(Exception("permission denied for function save_measurement"))
        )
    }

    @Test
    fun `error tak dikenal memakai pesan umum`() {
        assertEquals(
            PosyanduErrors.GENERIC,
            PosyanduErrors.message(Exception("SQLSTATE 42P01"))
        )
        assertEquals(PosyanduErrors.GENERIC, PosyanduErrors.message(null))
        assertEquals(PosyanduErrors.GENERIC, PosyanduErrors.message(Exception()))
    }

    @Test
    fun `pesan JSON dengan escape dibaca dengan benar`() {
        val error = Exception(
            """{"message":"Data anak tidak ditemukan"}"""
        )

        assertEquals("Data anak tidak ditemukan.", PosyanduErrors.message(error))
    }
}
