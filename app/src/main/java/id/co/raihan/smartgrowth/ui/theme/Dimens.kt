package id.co.raihan.smartgrowth.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Token spacing 4 dp. Gunakan ini di layar dan komponen baru agar jarak
 * konsisten dengan referensi UI yang sudah ada.
 */
object Spacing {
    val XS = 4.dp
    val S = 8.dp
    val M = 12.dp
    val L = 16.dp
    val XL = 20.dp
    val XXL = 24.dp
    val XXXL = 32.dp
}

/**
 * Radius yang dipakai aplikasi. Jangan menulis RoundedCornerShape(angka)
 * langsung di layar baru.
 */
object Radius {
    val Small = 8.dp
    val Medium = 12.dp
    val Field = 14.dp
    val Card = 20.dp
    val Header = 32.dp
}

/**
 * Elevation card dan bottom navigation.
 */
object Elevation {
    val None = 0.dp
    val Card = 6.dp
    val CardStrong = 8.dp
    val Overlay = 12.dp
}
