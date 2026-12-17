package id.co.raihan.smartgrowth.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import id.co.raihan.smartgrowth.data.model.AllChild
import id.co.raihan.smartgrowth.data.model.groupChildrenForPicker
import id.co.raihan.smartgrowth.ui.theme.Innovillage6thTheme
import id.co.raihan.smartgrowth.ui.theme.Pink4

/**
 * Pemilih profil anak.
 *
 * - Kader/Admin: daftar anak langsung tampil, dikelompokkan per orang tua,
 *   dengan pencarian nama anak atau nama orang tua.
 * - Parent: dropdown karena daftar hanya berisi anak milik akun sendiri.
 */
@Composable
fun SelectChildren(
    selectedChild: String,
    onChildSelected: (Int) -> Unit,
    children: List<AllChild>,
    isUser: Boolean = true,
    isAdmin: Boolean = false,
    selectedChildId: Int = -1
) {
    if (isAdmin) {
        AdminChildPicker(
            selectedChild = selectedChild,
            selectedChildId = selectedChildId,
            onChildSelected = onChildSelected,
            children = children
        )
        return
    }

    if (isUser) {
        ParentChildDropdown(
            selectedChild = selectedChild,
            onChildSelected = onChildSelected,
            children = children
        )
    }
}

@Composable
private fun ParentChildDropdown(
    selectedChild: String,
    onChildSelected: (Int) -> Unit,
    children: List<AllChild>
) {
    var showDropdown by remember { mutableStateOf(false) }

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
                text = "Pilih Profile Anak",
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
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Pink4)
                    .padding(horizontal = 20.dp)
                    .clickable { showDropdown = true },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = selectedChild,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Color.Black
                )
            }
            DropdownMenu(
                expanded = showDropdown,
                onDismissRequest = { showDropdown = false },
                modifier = Modifier
                    .background(Color.White)
                    .width(200.dp)
                    .align(Alignment.TopEnd),
                offset = DpOffset(0.dp, 4.dp)
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Pilih Anak",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.Black
                        )
                    },
                    onClick = {
                        onChildSelected(-1)
                        showDropdown = false
                    }
                )
                children.forEach { child ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = child.name,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.Black
                            )
                        },
                        onClick = {
                            onChildSelected(child.id)
                            showDropdown = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminChildPicker(
    selectedChild: String,
    selectedChildId: Int,
    onChildSelected: (Int) -> Unit,
    children: List<AllChild>
) {
    var searchQuery by remember { mutableStateOf("") }
    val groups = remember(children, searchQuery) {
        groupChildrenForPicker(children, searchQuery)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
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
                    text = "Pilih Profile Anak",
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
                .padding(top = 8.dp),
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
                    placeholder = "Cari nama anak atau orang tua"
                )
                when {
                    children.isEmpty() -> Text(
                        text = "Belum ada data anak",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )

                    groups.isEmpty() -> Text(
                        text = "Anak tidak ditemukan",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )

                    else -> LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp),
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
                                    onClick = { onChildSelected(child.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChildPickerRow(
    child: AllChild,
    selected: Boolean,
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
            Text(
                text = child.nik?.takeUnless { it.isBlank() } ?: "-",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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

@Preview(showBackground = true)
@Composable
fun PreviewSelectChildren() {
    Innovillage6thTheme {
        var selectedChildId by remember { mutableStateOf(-1) }
        val children = listOf(
            AllChild(id = 1, name = "Budi", nik = "1234567890123456", parentName = "Siti"),
            AllChild(id = 2, name = "Ani", nik = "1234567890123457", parentName = "Siti"),
            AllChild(id = 3, name = "Cahyo", nik = "1234567890123458", parentName = "Andi")
        )
        Column(modifier = Modifier.fillMaxSize()) {
            SelectChildren(
                selectedChild = children.firstOrNull { it.id == selectedChildId }?.name
                    ?: "Pilih Anak",
                onChildSelected = { selectedChildId = it },
                children = children,
                isUser = false,
                isAdmin = true,
                selectedChildId = selectedChildId
            )
        }
    }
}
