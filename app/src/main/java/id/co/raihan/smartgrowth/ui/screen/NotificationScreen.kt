package id.co.raihan.smartgrowth.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import id.co.raihan.smartgrowth.R
import id.co.raihan.smartgrowth.ui.components.AppTopBar
import id.co.raihan.smartgrowth.ui.components.NotifItem
import id.co.raihan.smartgrowth.ui.components.TitleNotif
import id.co.raihan.smartgrowth.ui.theme.ErrorContainer
import id.co.raihan.smartgrowth.ui.theme.ErrorRed
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import id.co.raihan.smartgrowth.ui.theme.PageBackground
import id.co.raihan.smartgrowth.ui.theme.Success
import id.co.raihan.smartgrowth.ui.theme.SuccessContainer
import id.co.raihan.smartgrowth.ui.theme.Warning
import id.co.raihan.smartgrowth.ui.theme.WarningContainer

@Composable
fun NotificationScreen(
    navController: NavController,
    contentPadding: PaddingValues
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBackground)
            .padding(contentPadding)
    ) {
        AppTopBar(
            title = "Notifikasi",
            showBack = true,
            onBackClick = {
                navController.popBackStack()
            }
        )
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                TitleNotif("Hari Ini")
            }
            item {
                NotifItem(
                    title = "Berhasil",
                    desc = "membuat akun 'A.Ulfa Tenripada'",
                    time = "14:39",
                    color = SuccessContainer,
                    tintIcon = Success,
                    painter = painterResource(R.drawable.done)
                )
            }
            item {
                NotifItem(
                    title = "Gagal",
                    desc = "membuat akun 'A.Ulfa Tenripada'",
                    time = "14:39",
                    color = ErrorContainer,
                    tintIcon = ErrorRed,
                    painter = painterResource(R.drawable.close)
                )
            }
            item {
                TitleNotif("Kemarin")
            }
            item {
                NotifItem(
                    title = "Jadwal",
                    desc = "Waktu Pengukuran akan tiba Besok! Jangan lupa datang ya bu'",
                    time = "14:39",
                    color = WarningContainer,
                    tintIcon = Warning,
                    painter = painterResource(R.drawable.calendar)
                )
            }
        }

    }
}

@Preview(showBackground = true)
@Composable
fun PreviewDetailScreen() {
    Innovillage6thTheme {
        NotificationScreen(
            navController = rememberNavController(),
            contentPadding = PaddingValues()
        )
    }
}
