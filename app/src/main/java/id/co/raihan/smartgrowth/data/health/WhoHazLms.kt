package id.co.raihan.smartgrowth.data.health

import java.util.Locale

/**
 * Satu baris tabel LMS (Lambda-Mu-Sigma) WHO Child Growth Standards 2006.
 *
 * Rumus z-score:
 *   L != 0 : Z = ((X / M)^L - 1) / (L * S)
 *   L == 0 : Z = ln(X / M) / S
 *
 * Untuk indikator length/height-for-age, nilai L selalu 1,0.
 */
data class Lms(
    val l: Double,
    val m: Double,
    val s: Double
)

/**
 * Tabel LMS length/height-for-age WHO 2006 untuk usia 0-60 bulan.
 *
 * Sumber:
 * - WHO Child Growth Standards 2006, Length/height-for-age (LMS tables)
 *   https://www.who.int/tools/child-growth-standards/standards/length-height-for-age
 * - Tabel LMS yang sama, diunduh dari:
 *   https://raw.githubusercontent.com/rcpch/growth-references/main/who2006/WHO2006.csv
 *
 * Catatan metode:
 * - Bulan 0-24 memakai tabel length-for-age (diukur berbaring).
 * - Bulan 25-60 memakai tabel height-for-age (diukur berdiri).
 * - Bulan 24 memakai nilai length agar konsisten dengan grafik TB/U yang sudah
 *   dipakai aplikasi (garis median laki-laki 24 bulan = 87,1 cm).
 * - Perbedaan length dan height sekitar 0,7 cm; aplikasi belum menyimpan
 *   metode pengukuran, sehingga batas ini perlu dijelaskan di artikel.
 */
object WhoHazLms {

    private val boys = listOf(
        Lms(1.0, 49.8842, 0.03795), // 0
        Lms(1.0, 54.7244, 0.03557), // 1
        Lms(1.0, 58.4249, 0.03424), // 2
        Lms(1.0, 61.4292, 0.03328), // 3
        Lms(1.0, 63.886, 0.03257), // 4
        Lms(1.0, 65.9026, 0.03204), // 5
        Lms(1.0, 67.6236, 0.03165), // 6
        Lms(1.0, 69.1645, 0.03139), // 7
        Lms(1.0, 70.5994, 0.03124), // 8
        Lms(1.0, 71.9687, 0.03117), // 9
        Lms(1.0, 73.2812, 0.03118), // 10
        Lms(1.0, 74.5388, 0.03125), // 11
        Lms(1.0, 75.7488, 0.03137), // 12
        Lms(1.0, 76.9186, 0.03154), // 13
        Lms(1.0, 78.0497, 0.03174), // 14
        Lms(1.0, 79.1458, 0.03197), // 15
        Lms(1.0, 80.2113, 0.03222), // 16
        Lms(1.0, 81.2487, 0.0325), // 17
        Lms(1.0, 82.2587, 0.03279), // 18
        Lms(1.0, 83.2418, 0.0331), // 19
        Lms(1.0, 84.1996, 0.03342), // 20
        Lms(1.0, 85.1348, 0.03376), // 21
        Lms(1.0, 86.0477, 0.0341), // 22
        Lms(1.0, 86.941, 0.03445), // 23
        Lms(1.0, 87.1161, 0.03507), // 24 (length)
        Lms(1.0, 87.972, 0.03542), // 25
        Lms(1.0, 88.8065, 0.03576), // 26
        Lms(1.0, 89.6197, 0.0361), // 27
        Lms(1.0, 90.412, 0.03642), // 28
        Lms(1.0, 91.1828, 0.03674), // 29
        Lms(1.0, 91.9327, 0.03704), // 30
        Lms(1.0, 92.6631, 0.03733), // 31
        Lms(1.0, 93.3753, 0.03761), // 32
        Lms(1.0, 94.0711, 0.03787), // 33
        Lms(1.0, 94.7532, 0.03812), // 34
        Lms(1.0, 95.4236, 0.03836), // 35
        Lms(1.0, 96.0835, 0.03858), // 36
        Lms(1.0, 96.7337, 0.03879), // 37
        Lms(1.0, 97.3749, 0.039), // 38
        Lms(1.0, 98.0073, 0.03919), // 39
        Lms(1.0, 98.631, 0.03937), // 40
        Lms(1.0, 99.2459, 0.03954), // 41
        Lms(1.0, 99.8515, 0.03971), // 42
        Lms(1.0, 100.4485, 0.03986), // 43
        Lms(1.0, 101.0374, 0.04002), // 44
        Lms(1.0, 101.6186, 0.04016), // 45
        Lms(1.0, 102.1933, 0.04031), // 46
        Lms(1.0, 102.7625, 0.04045), // 47
        Lms(1.0, 103.3273, 0.04059), // 48
        Lms(1.0, 103.8886, 0.04073), // 49
        Lms(1.0, 104.4473, 0.04086), // 50
        Lms(1.0, 105.0041, 0.041), // 51
        Lms(1.0, 105.5596, 0.04113), // 52
        Lms(1.0, 106.1138, 0.04126), // 53
        Lms(1.0, 106.6668, 0.04139), // 54
        Lms(1.0, 107.2188, 0.04152), // 55
        Lms(1.0, 107.7697, 0.04165), // 56
        Lms(1.0, 108.3198, 0.04177), // 57
        Lms(1.0, 108.8689, 0.0419), // 58
        Lms(1.0, 109.417, 0.04202), // 59
        Lms(1.0, 109.9638, 0.04214), // 60
    )

    private val girls = listOf(
        Lms(1.0, 49.1477, 0.0379), // 0
        Lms(1.0, 53.6872, 0.0364), // 1
        Lms(1.0, 57.0673, 0.03568), // 2
        Lms(1.0, 59.8029, 0.0352), // 3
        Lms(1.0, 62.0899, 0.03486), // 4
        Lms(1.0, 64.0301, 0.03463), // 5
        Lms(1.0, 65.7311, 0.03448), // 6
        Lms(1.0, 67.2873, 0.03441), // 7
        Lms(1.0, 68.7498, 0.0344), // 8
        Lms(1.0, 70.1435, 0.03444), // 9
        Lms(1.0, 71.4818, 0.03452), // 10
        Lms(1.0, 72.771, 0.03464), // 11
        Lms(1.0, 74.015, 0.03479), // 12
        Lms(1.0, 75.2176, 0.03496), // 13
        Lms(1.0, 76.3817, 0.03514), // 14
        Lms(1.0, 77.5099, 0.03534), // 15
        Lms(1.0, 78.6055, 0.03555), // 16
        Lms(1.0, 79.671, 0.03576), // 17
        Lms(1.0, 80.7079, 0.03598), // 18
        Lms(1.0, 81.7182, 0.0362), // 19
        Lms(1.0, 82.7036, 0.03643), // 20
        Lms(1.0, 83.6654, 0.03666), // 21
        Lms(1.0, 84.604, 0.03688), // 22
        Lms(1.0, 85.5202, 0.03711), // 23
        Lms(1.0, 85.7153, 0.03764), // 24 (length)
        Lms(1.0, 86.5904, 0.03786), // 25
        Lms(1.0, 87.4462, 0.03808), // 26
        Lms(1.0, 88.283, 0.0383), // 27
        Lms(1.0, 89.1004, 0.03851), // 28
        Lms(1.0, 89.8991, 0.03872), // 29
        Lms(1.0, 90.6797, 0.03893), // 30
        Lms(1.0, 91.443, 0.03913), // 31
        Lms(1.0, 92.1906, 0.03933), // 32
        Lms(1.0, 92.9239, 0.03952), // 33
        Lms(1.0, 93.6444, 0.03971), // 34
        Lms(1.0, 94.3533, 0.03989), // 35
        Lms(1.0, 95.0515, 0.04006), // 36
        Lms(1.0, 95.7399, 0.04024), // 37
        Lms(1.0, 96.4187, 0.04041), // 38
        Lms(1.0, 97.0885, 0.04057), // 39
        Lms(1.0, 97.7493, 0.04073), // 40
        Lms(1.0, 98.4015, 0.04089), // 41
        Lms(1.0, 99.0448, 0.04105), // 42
        Lms(1.0, 99.6795, 0.0412), // 43
        Lms(1.0, 100.3058, 0.04135), // 44
        Lms(1.0, 100.9238, 0.0415), // 45
        Lms(1.0, 101.5337, 0.04164), // 46
        Lms(1.0, 102.136, 0.04179), // 47
        Lms(1.0, 102.7312, 0.04193), // 48
        Lms(1.0, 103.3197, 0.04206), // 49
        Lms(1.0, 103.9021, 0.0422), // 50
        Lms(1.0, 104.4786, 0.04233), // 51
        Lms(1.0, 105.0494, 0.04246), // 52
        Lms(1.0, 105.6148, 0.04259), // 53
        Lms(1.0, 106.1748, 0.04272), // 54
        Lms(1.0, 106.7295, 0.04285), // 55
        Lms(1.0, 107.2788, 0.04298), // 56
        Lms(1.0, 107.8227, 0.0431), // 57
        Lms(1.0, 108.3613, 0.04322), // 58
        Lms(1.0, 108.8948, 0.04334), // 59
        Lms(1.0, 109.4233, 0.04347), // 60
    )

    /**
     * Mengambil baris LMS sesuai jenis kelamin ("L"/"P") dan usia dalam bulan.
     * Mengembalikan null jika jenis kelamin atau usia di luar cakupan tabel.
     */
    fun forAge(gender: String?, ageMonths: Int): Lms? {
        if (ageMonths !in 0..60) return null

        val table = when (gender?.trim()?.uppercase(Locale.ROOT)) {
            "L" -> boys
            "P" -> girls
            else -> return null
        }

        return table[ageMonths]
    }
}
