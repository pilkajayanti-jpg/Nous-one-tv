package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Article
import com.example.data.model.Category
import com.example.data.model.UiState
import com.example.ui.theme.BroadcastElectricCyan
import com.example.ui.theme.BroadcastNavy

@Composable
fun CategoriesScreen(
    categoriesState: UiState<List<Category>>,
    myCategoriesState: UiState<List<Category>>,
    articlesState: UiState<List<Article>>,
    currentUserId: String?,
    isSignedIn: Boolean,
    isAdminLoggedIn: Boolean = false,
    onRequireSignIn: () -> Unit,
    onSelectCategoryToRead: (String) -> Unit,
    onCreateCategory: (String, String, Long, () -> Unit) -> Unit,
    onToggleCategoryActive: (String, Boolean) -> Unit,
    onDeleteCategory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    val activeCats = (categoriesState as? UiState.Success)?.data ?: emptyList()
    val myCats = (myCategoriesState as? UiState.Success)?.data ?: emptyList()
    val combinedCategories = remember(activeCats, myCats) {
        (activeCats + myCats).distinctBy { it.id }.sortedBy { it.sortOrder }
    }

    val hasManagerAccess = isSignedIn || isAdminLoggedIn

    Scaffold(
        modifier = modifier,
        floatingActionButton = {
            if (hasManagerAccess) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = BroadcastElectricCyan,
                    contentColor = BroadcastNavy,
                    modifier = Modifier.testTag("add_category_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah Kategori")
                }
            }
        }
    ) { innerPadding ->
        CategoriesContent(
            categoriesState = categoriesState,
            myCategoriesState = myCategoriesState,
            articlesState = articlesState,
            currentUserId = currentUserId,
            isSignedIn = isSignedIn,
            isAdminLoggedIn = isAdminLoggedIn,
            showInlineAddButton = false,
            onRequestAddCategory = { showCreateDialog = true },
            onSelectCategoryToRead = onSelectCategoryToRead,
            onToggleCategoryActive = onToggleCategoryActive,
            onDeleteCategory = onDeleteCategory,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        )
    }

    if (showCreateDialog) {
        CreateCategoryDialog(
            nextSortOrder = (combinedCategories.size + 1).toLong(),
            onCreateCategory = onCreateCategory,
            onDismiss = { showCreateDialog = false }
        )
    }
}

@Composable
fun CategoriesContent(
    categoriesState: UiState<List<Category>>,
    myCategoriesState: UiState<List<Category>>,
    articlesState: UiState<List<Article>>,
    currentUserId: String?,
    isSignedIn: Boolean,
    isAdminLoggedIn: Boolean = false,
    showInlineAddButton: Boolean = true,
    onRequestAddCategory: (() -> Unit)? = null,
    onSelectCategoryToRead: (String) -> Unit,
    onCreateCategory: (String, String, Long, () -> Unit) -> Unit = { _, _, _, onDone -> onDone() },
    onToggleCategoryActive: (String, Boolean) -> Unit,
    onDeleteCategory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showLocalDialog by remember { mutableStateOf(false) }

    val articles = (articlesState as? UiState.Success)?.data ?: emptyList()
    val activeCats = (categoriesState as? UiState.Success)?.data ?: emptyList()
    val myCats = (myCategoriesState as? UiState.Success)?.data ?: emptyList()
    val combinedCategories = remember(activeCats, myCats) {
        (activeCats + myCats).distinctBy { it.id }.sortedBy { it.sortOrder }
    }
    val hasManagerAccess = isSignedIn || isAdminLoggedIn

    when (categoriesState) {
        is UiState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
            }
        }
        is UiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(text = categoriesState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = BroadcastNavy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Category,
                                    contentDescription = null,
                                    tint = BroadcastElectricCyan,
                                    modifier = Modifier.size(32.dp)
                                )
                                Column {
                                    Text(
                                        text = if (hasManagerAccess) {
                                            "Manajemen & Rubrik Kategori Berita"
                                        } else {
                                            "Kategori & Rubrik Berita"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White
                                    )
                                    Text(
                                        text = if (hasManagerAccess) {
                                            "Ketuk kategori untuk membaca berita atau kelola rubrik aktif Anda."
                                        } else {
                                            "Ketuk rubrik untuk membaca berita dan menonton video liputan pilihan."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.78f)
                                    )
                                }
                            }
                            if (showInlineAddButton && hasManagerAccess) {
                                Button(
                                    onClick = {
                                        if (onRequestAddCategory != null) {
                                            onRequestAddCategory()
                                        } else {
                                            showLocalDialog = true
                                        }
                                    },
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = BroadcastElectricCyan,
                                        contentColor = BroadcastNavy
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("add_category_inline_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Tambah Kategori Baru", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                items(combinedCategories, key = { it.id }) { category ->
                    val articleCount = articles.count { it.categoryId == category.id }
                    val parsedColor = remember(category.colorHex) {
                        runCatching {
                            Color(android.graphics.Color.parseColor(category.colorHex))
                        }.getOrElse { BroadcastElectricCyan }
                    }
                    val isOwner = !currentUserId.isNullOrBlank() && category.createdBy == currentUserId
                    val canManageCategory = isOwner || isAdminLoggedIn

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectCategoryToRead(category.id) }
                            .testTag("category_item_${category.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(parsedColor)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = category.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "$articleCount artikel terbit • /${category.slug}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (canManageCategory) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = category.active,
                                        onCheckedChange = { onToggleCategoryActive(category.id, it) }
                                    )
                                    IconButton(onClick = { onDeleteCategory(category.id) }) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Hapus Kategori",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLocalDialog) {
        CreateCategoryDialog(
            nextSortOrder = (combinedCategories.size + 1).toLong(),
            onCreateCategory = onCreateCategory,
            onDismiss = { showLocalDialog = false }
        )
    }
}

@Composable
private fun CreateCategoryDialog(
    nextSortOrder: Long,
    onCreateCategory: (String, String, Long, () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = listOf("#00B4D8", "#E50914", "#10B981", "#F59E0B", "#6366F1", "#EC4899")
    var name by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf(palette.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Kategori Baru") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Kategori (mis. Sains, Otomotif)") },
                    singleLine = true,
                    modifier = Modifier.testTag("new_category_name_input")
                )
                Text("Pilih Warna Identitas:", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    palette.forEach { hex ->
                        val c = Color(android.graphics.Color.parseColor(hex))
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (selectedColor == hex) 3.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreateCategory(name, selectedColor, nextSortOrder) {
                        onDismiss()
                    }
                },
                enabled = name.trim().length >= 2,
                modifier = Modifier.testTag("confirm_create_category_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
