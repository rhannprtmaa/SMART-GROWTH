package id.co.raihan.smartgrowth.ui.components

import id.co.raihan.smartgrowth.R

enum class BottomNavItem(
    val route: String,
    val icon: Int,
) {
    HOME(
        route = "home",
        icon = R.drawable.home
    ),
    DETAIL(
        route = "detail",
        icon = R.drawable.detail
    ),
    ADD(
        route = "attendance_kader",
        icon = R.drawable.add
    ),
    HISTORY(
        route = "history",
        icon = R.drawable.history,
    ),
    PARENT(
        route = "parent",
        icon = R.drawable.parent,
    )
}

enum class BottomNavItemParent(
    val route: String,
    val icon: Int,
) {
    HOME(
        route = "home_parent",
        icon = R.drawable.home
    ),
    DETAIL(
        route = "detail",
        icon = R.drawable.detail
    ),
    HISTORY(
        route = "history",
        icon = R.drawable.history,
    ),
    PROFILE(
        route = "profile",
        icon = R.drawable.profile,
    )
}