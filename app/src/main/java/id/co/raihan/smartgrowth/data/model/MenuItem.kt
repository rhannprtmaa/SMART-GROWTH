package id.co.raihan.smartgrowth.data.model

import androidx.compose.ui.graphics.Color
import id.co.raihan.smartgrowth.R
import id.co.raihan.smartgrowth.ui.theme.bakunparent
import id.co.raihan.smartgrowth.ui.theme.inkes
import id.co.raihan.smartgrowth.ui.theme.jalper
import id.co.raihan.smartgrowth.ui.theme.statper
import id.co.raihan.smartgrowth.ui.theme.tpanak

data class MenuItem(
    val title: String,
    val icon: Int,
    val color: Color,
    val routes: String
)


val menuItemsKader = listOf(
    MenuItem(
        title = "Daftar Hadir Posyandu",
        icon = R.drawable.calendar,
        color = tpanak,
        routes = "attendance_kader"
    ),
    MenuItem(
        title = "Statistik Pertumbuhan",
        icon = R.drawable.statistik,
        color = statper,
        routes = "detail"
    ),
    MenuItem(
        title = "Perjalanan Pertumbuhan",
        icon = R.drawable.babyfeet,
        color = jalper,
        routes = "history"
    ),MenuItem(
        title = "Informasi Kesehatan",
        icon = R.drawable.openbook,
        color = inkes,
        routes = "health"
    ),MenuItem(
        title = "Daftar Profil Anak",
        icon = R.drawable.children,
        color = tpanak,
        routes = "children_kader"
    ),MenuItem(
        title = "Buat Akun Orang Tua",
        icon = R.drawable.family,
        color = bakunparent,
        routes = "register"
    )
)

val menuItemsParent = listOf(
    MenuItem(
        title = "Daftar Hadir Posyandu",
        icon = R.drawable.calendar,
        color = tpanak,
        routes = "attendance_parent"
    ),
    MenuItem(
        title = "Statistik Pertumbuhan",
        icon = R.drawable.statistik,
        color = statper,
        routes = "detail"
    ),
    MenuItem(
        title = "Perjalanan Pertumbuhan",
        icon = R.drawable.babyfeet,
        color = jalper,
        routes = "history"
    ),
    MenuItem(
        title = "Informasi Kesehatan",
        icon = R.drawable.openbook,
        color = inkes,
        routes = "health"
    ),
    MenuItem(
        title = "Tambah Anak",
        icon = R.drawable.children,
        color = tpanak,
        routes = "add-children"
    )
)
