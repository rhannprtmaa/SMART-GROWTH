package id.co.raihan.smartgrowth.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import id.co.raihan.smartgrowth.data.model.AllChild
import id.co.raihan.smartgrowth.data.model.filterChildrenForPicker
import id.co.raihan.smartgrowth.data.model.groupChildrenForPicker
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import id.co.raihan.smartgrowth.ui.theme.Pink4

/**
 * Pemilih profil anak yang dipakai layar Statistik dan Riwayat Pertumbuhan.
 *
 * - Kader/Admin: daftar anak dikelompokkan per orang tua, pencarian nama
 *   anak atau orang tua.
 * - Parent: daftar anak milik sendiri tanpa kelompok orang tua, pencarian
 *   nama anak.
 * - Selama belum ada anak yang dipilih atau saat pengguna menekan "Ganti",
 *   daftar mengisi sisa layar sampai bawah.
 * - Setelah anak dipilih, pemilih menyusut menjadi bar ringkas berisi nama
 *   anak dan tombol "Ganti" agar grafik/riwayat mendapat ruang penuh.
 */
@Composable
fun SelectChildren(
    selectedChild: String,
    onChildSelected: (Int) -> Unit,
    children: List<AllChild>,
    isUser: Boolean = true,
    isAdmin: Boolean = false,
    selectedChildId: Int = -1,
    expanded: Boolean = selectedChildId == -1,
    onExpandedChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    when {
        isAdmin -> ChildProfilePicker(
            selectedChild = selectedChild,
            selectedChildId = selectedChildId,
            onChildSelected = onChildSelected,
            children = children,
            groupedByParent = true,
            searchPlaceholder = "Cari nama anak atau orang tua",
            expanded = expanded,
            onExpandedChange = onExpandedChange,
            modifier = modifier
        )

        isUser -> ChildProfilePicker(
            selectedChild = selectedChild,
            selectedChildId = selectedChildId,
            onChildSelected = onChildSelected,
            children = children,
            groupedByParent = false,
            searchPlaceholder = "Cari nama anak",
            expanded = expanded,
            onExpandedChange = onExpandedChange,
            modifier = modifier
        )
    }
}

@Composable
private fun ChildProfilePicker(
    selectedChild: String,
    selectedChildId: Int,
    onChildSelected: (Int) -> Unit,
    children: List<AllChild>,
    groupedByParent: Boolean,
    searchPlaceholder: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    val fillHeight = expanded && children.isNotEmpty()
    val groups = remember(children, searchQuery) {
        groupChildrenForPicker(children, searchQuery)
    }
    val filteredChildren = remember(children, searchQuery) {
        filterChildrenForPicker(children, searchQuery)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (expanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (selectedChildId == -1) {
                            "Pilih Profile Anak"
                        } else {
                            "Ganti Profile Anak"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        textAlign = TextAlign.Center,
                        color = Color.White
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(Pink4)
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = selectedChild,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 8.dp)
                    .then(if (fillHeight) Modifier.weight(1f) else Modifier)
                    .padding(bottom = if (fillHeight) 12.dp else 0.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = searchPlaceholder
                    )
                    when {
                        children.isEmpty() -> PickerInfoText("Belum ada data anak")

                        groupedByParent && groups.isEmpty() ->
                            PickerInfoText("Anak tidak ditemukan")

                        !groupedByParent && filteredChildren.isEmpty() ->
                            PickerInfoText("Anak tidak ditemukan")

                        groupedByParent -> LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (fillHeight) Modifier.weight(1f)
                                    else Modifier.heightIn(max = 240.dp)
                                ),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            groups.forEach { group ->
                                item(key = "parent-${group.parentName}") {
                                    Text(
                                        text = group.parentName,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                                    )
                                }
                                items(
                                    items = group.children,
                                    key = { "child-${it.id}" }
                                ) { child ->
                                    ChildPickerRow(
                                        child = child,
                                        selected = child.id == selectedChildId,
                                        showNik = true,
                                        onClick = {
                                            onChildSelected(child.id)
                                            searchQuery = ""
                                            onExpandedChange(false)
                                        }
                                    )
                                }
                            }
                        }

                        else -> LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (fillHeight) Modifier.weight(1f)
                                    else Modifier.heightIn(max = 240.dp)
                                ),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items(
                                items = filteredChildren,
                                key = { "child-${it.id}" }
                            ) { child ->
                                ChildPickerRow(
                                    child = child,
                                    selected = child.id == selectedChildId,
                                    showNik = false,
                                    onClick = {
                                        onChildSelected(child.id)
                                        searchQuery = ""
                                        onExpandedChange(false)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            SelectedChildBar(
                selectedChild = selectedChild,
                onChangeClick = {
                    searchQuery = ""
                    onExpandedChange(true)
                }
            )
        }
    }
}

@Composable
private fun SelectedChildBar(
    selectedChild: String,
    onChangeClick: () -> Unit
) {
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp),
        colors = CardDefaults.cardColors(containerColor = Pink4)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Anak dipilih",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray
                )
                Text(
                    text = selectedChild,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(onClick = onChangeClick) {
                Text(
                    text = "Ganti",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun PickerInfoText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = Color.Gray
    )
}

@Composable
private fun ChildPickerRow(
    child: AllChild,
    selected: Boolean,
    showNik: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Pink4 else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = child.name,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.DarkGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showNik) {
                Text(
                    text = child.nik?.takeUnless { it.isBlank() } ?: "-",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Dipilih",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
fun PreviewSelectChildren() {
    Innovillage6thTheme {
        var selectedChildId by remember { mutableStateOf(-1) }
        var pickerExpanded by remember { mutableStateOf(false) }
        val isPickerOpen = selectedChildId == -1 || pickerExpanded
        val children = listOf(
            AllChild(id = 1, name = "Budi", nik = "1234567890123456", parentName = "Siti"),
            AllChild(id = 2, name = "Ani", nik = "1234567890123457", parentName = "Siti"),
            AllChild(id = 3, name = "Cahyo", nik = "1234567890123458", parentName = "Andi")
        )
        Column(modifier = Modifier.fillMaxWidth().height(640.dp)) {
            SelectChildren(
                selectedChild = children.firstOrNull { it.id == selectedChildId }?.name
                    ?: "Pilih Anak",
                onChildSelected = { selectedChildId = it },
                children = children,
                isUser = false,
                isAdmin = true,
                selectedChildId = selectedChildId,
                expanded = isPickerOpen,
                onExpandedChange = { pickerExpanded = it },
                modifier = if (isPickerOpen) Modifier.weight(1f) else Modifier
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
fun PreviewSelectChildrenParent() {
    Innovillage6thTheme {
        val children = listOf(
            AllChild(id = 1, name = "Budi", nik = "1234567890123456", parentName = "Siti"),
            AllChild(id = 2, name = "Ani", nik = "1234567890123457", parentName = "Siti")
        )
        Column(modifier = Modifier.fillMaxWidth().height(640.dp)) {
            SelectChildren(
                selectedChild = "Pilih Anak",
                onChildSelected = {},
                children = children,
                isUser = true,
                isAdmin = false,
                selectedChildId = -1,
                expanded = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 240)
@Composable
fun PreviewSelectChildrenCompact() {
    Innovillage6thTheme {
        Column(modifier = Modifier.fillMaxWidth()) {
            SelectChildren(
                selectedChild = "Budi",
                onChildSelected = {},
                children = listOf(
                    AllChild(id = 1, name = "Budi", nik = "1234567890123456", parentName = "Siti")
                ),
                isUser = false,
                isAdmin = true,
                selectedChildId = 1,
                expanded = false,
                onExpandedChange = {}
            )
        }
    }
}
