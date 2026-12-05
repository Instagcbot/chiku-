package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.BookmarkEntity
import com.example.data.local.OfflineMaterialEntity
import com.example.data.model.BatchClasses
import com.example.data.model.StudyMaterial
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LuminousGold
import com.example.ui.theme.MidnightInk

@Composable
fun MaterialsScreen(
    materials: List<StudyMaterial>,
    offlineMaterials: List<OfflineMaterialEntity>,
    bookmarks: List<BookmarkEntity>,
    profile: UserProfile?,
    isAdminView: Boolean,
    initialTab: Int = 0,
    onOpenMaterial: (StudyMaterial) -> Unit,
    onSaveOffline: (StudyMaterial) -> Unit,
    onOpenOffline: (OfflineMaterialEntity) -> Unit,
    onRemoveOffline: (String) -> Unit,
    onToggleBookmark: (StudyMaterial) -> Unit,
    onUpgradePass: () -> Unit
) {
    val preferredBatch = remember(profile?.batchClass, profile?.purchasedBatches, isAdminView) {
        if (isAdminView) {
            "ALL"
        } else {
            val purchased = profile?.effectiveBatches.orEmpty()
            when {
                profile?.batchClass in listOf("10th", "11th", "12th") -> profile!!.batchClass
                purchased.size == 1 && purchased.first() in listOf("10th", "11th", "12th") -> purchased.first()
                else -> "ALL"
            }
        }
    }

    var selectedBatch by remember { mutableStateOf(preferredBatch) }
    var batchInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(preferredBatch) {
        if (!batchInitialized && preferredBatch != "ALL") {
            selectedBatch = preferredBatch
            batchInitialized = true
        }
    }

    // Tabs: 0 = Notes & Q-Bank, 1 = Year-Wise PYQ, 2 = Offline Saved
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var selectedYear by remember { mutableStateOf<Long?>(null) }

    val offlineIds = remember(offlineMaterials) { offlineMaterials.map { it.materialId }.toSet() }
    val bookmarkIds = remember(bookmarks) { bookmarks.map { it.itemId }.toSet() }

    val batchFilteredMaterials = remember(materials, selectedBatch) {
        if (selectedBatch == "ALL") {
            materials
        } else {
            materials.filter { it.batchClass == selectedBatch || it.batchClass == "ALL" }
        }
    }

    val notesAndBanks = remember(batchFilteredMaterials) {
        batchFilteredMaterials.filter { it.category == "NOTES" || it.category == "QUESTION_BANK" }
    }
    val pyqs = remember(batchFilteredMaterials) {
        batchFilteredMaterials.filter { it.category == "PYQ" }
    }
    val pyqYears = remember(pyqs) {
        pyqs.map { it.year }.distinct().sortedDescending()
    }
    val filteredPyqs = remember(pyqs, selectedYear) {
        if (selectedYear == null) pyqs else pyqs.filter { it.year == selectedYear }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(text = "BSEB Library & PYQs", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Bihar Board (BSEB) 10th, 11th & 12th PDF notes, question banks & PYQs",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("ALL" to "All BSEB", "10th" to "BSEB 10th", "11th" to "BSEB 11th", "12th" to "BSEB 12th")) { (key, label) ->
                    FilterChip(
                        selected = selectedBatch == key,
                        onClick = {
                            selectedBatch = key
                            batchInitialized = true
                        },
                        label = { Text(label) }
                    )
                }
            }
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Notes (${notesAndBanks.size})") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("PYQ Years (${pyqs.size})") }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Offline (${offlineMaterials.size})") }
            )
        }

        when (selectedTab) {
            0 -> {
                if (notesAndBanks.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Default.MenuBook,
                        title = "No Notes for ${BatchClasses.label(selectedBatch)}",
                        subtitle = "Notes and Question Banks for ${BatchClasses.label(selectedBatch)} will appear here once uploaded."
                    )
                } else {
                    MaterialList(
                        items = notesAndBanks,
                        offlineIds = offlineIds,
                        bookmarkIds = bookmarkIds,
                        profile = profile,
                        isAdminView = isAdminView,
                        onOpenMaterial = onOpenMaterial,
                        onSaveOffline = onSaveOffline,
                        onToggleBookmark = onToggleBookmark,
                        onUpgradePass = onUpgradePass
                    )
                }
            }

            1 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (pyqYears.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = selectedYear == null,
                                    onClick = { selectedYear = null },
                                    label = { Text("All Years") }
                                )
                            }
                            items(pyqYears) { year ->
                                FilterChip(
                                    selected = selectedYear == year,
                                    onClick = { selectedYear = year },
                                    label = { Text("$year") }
                                )
                            }
                        }
                    }

                    if (filteredPyqs.isEmpty()) {
                        EmptyStatePanel(
                            icon = Icons.Default.PictureAsPdf,
                            title = "No PYQs for ${BatchClasses.label(selectedBatch)}",
                            subtitle = "Previous Year Question PDFs for ${BatchClasses.label(selectedBatch)} will appear here."
                        )
                    } else {
                        MaterialList(
                            items = filteredPyqs,
                            offlineIds = offlineIds,
                            bookmarkIds = bookmarkIds,
                            profile = profile,
                            isAdminView = isAdminView,
                            onOpenMaterial = onOpenMaterial,
                            onSaveOffline = onSaveOffline,
                            onToggleBookmark = onToggleBookmark,
                            onUpgradePass = onUpgradePass
                        )
                    }
                }
            }

            else -> {
                if (offlineMaterials.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Default.CloudOff,
                        title = "No Offline PDFs Saved",
                        subtitle = "Tap 'Save Offline' on any Note, Question Bank, or PYQ PDF to read without internet."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(offlineMaterials, key = { it.materialId }) { offline ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusPill(
                                            text = "${offline.category} • ${offline.year}",
                                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                        IconButton(onClick = { onRemoveOffline(offline.materialId) }) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Remove offline PDF",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    Text(offline.title, style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        text = "${offline.subject} • ${offline.examName} • ${offline.pageCount} pages",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Button(
                                        onClick = { onOpenOffline(offline) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Read Offline PDF")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MaterialList(
    items: List<StudyMaterial>,
    offlineIds: Set<String>,
    bookmarkIds: Set<String>,
    profile: UserProfile?,
    isAdminView: Boolean,
    onOpenMaterial: (StudyMaterial) -> Unit,
    onSaveOffline: (StudyMaterial) -> Unit,
    onToggleBookmark: (StudyMaterial) -> Unit,
    onUpgradePass: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items, key = { it.id }) { mat ->
            val unlocked = !mat.paidOnly || isAdminView || (profile?.hasAccessToBatch(mat.batchClass) == true)
            val isOffline = mat.id in offlineIds
            val isBookmarked = mat.id in bookmarkIds
            val sizeKb = (mat.fileSizeBytes / 1024L).coerceAtLeast(1L)

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("material_card_${mat.id}")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(
                                text = BatchClasses.label(mat.batchClass),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            StatusPill(
                                text = mat.categoryEnum.label,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            StatusPill(
                                text = "${mat.year}",
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (mat.paidOnly) {
                                StatusPill(
                                    text = "PAID",
                                    containerColor = LuminousGold.copy(alpha = 0.24f),
                                    contentColor = MidnightInk
                                )
                            }
                        }
                        IconButton(onClick = { onToggleBookmark(mat) }) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Toggle bookmark"
                            )
                        }
                    }

                    Text(text = mat.title, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${mat.examName} • ${mat.subject} • ${mat.pageCount} pages (${sizeKb} KB)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (mat.description.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = mat.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    if (unlocked) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onOpenMaterial(mat) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Read PDF")
                            }
                            OutlinedButton(
                                onClick = { if (!isOffline) onSaveOffline(mat) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isOffline) Icons.Default.CloudDone else Icons.Default.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = if (isOffline) EmeraldSuccess else MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (isOffline) "Saved" else "Save Offline")
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = onUpgradePass,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Unlock ${BatchClasses.label(mat.batchClass)} Pass")
                        }
                    }
                }
            }
        }
    }
}
