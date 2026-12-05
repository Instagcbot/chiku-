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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.BatchClasses
import com.example.data.model.OnlineTest
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.theme.LuminousGold
import com.example.ui.theme.MidnightInk

@Composable
fun TestsScreen(
    tests: List<OnlineTest>,
    profile: UserProfile?,
    isAdminView: Boolean,
    onStartTest: (OnlineTest) -> Unit,
    onUpgradePass: () -> Unit,
    onOpenAdmin: () -> Unit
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

    val categories = remember(tests) {
        listOf("All") + tests.map { it.examCategory }.distinct().sorted()
    }
    var selectedCategory by remember { mutableStateOf("All") }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, FREE, PRO

    val filtered = remember(tests, selectedBatch, selectedCategory, filterMode) {
        tests.filter { test ->
            val batchOk = selectedBatch == "ALL" || test.batchClass == selectedBatch || test.batchClass == "ALL"
            val catOk = selectedCategory == "All" || test.examCategory == selectedCategory
            val modeOk = when (filterMode) {
                "FREE" -> !test.paidOnly
                "PRO" -> test.paidOnly
                else -> true
            }
            batchOk && catOk && modeOk
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(text = "BSEB Online Test Series", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Bihar Board (BSEB) 10th, 11th & 12th timed test sets with live rank",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))

            // Class Batch Filter Row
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

            Spacer(Modifier.height(6.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterMode == "ALL",
                        onClick = { filterMode = "ALL" },
                        label = { Text("All (${filtered.size})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filterMode == "FREE",
                        onClick = { filterMode = "FREE" },
                        label = { Text("Free") }
                    )
                }
                item {
                    FilterChip(
                        selected = filterMode == "PRO",
                        onClick = { filterMode = "PRO" },
                        label = { Text("Paid Batch") }
                    )
                }
                items(categories.filter { it != "All" }) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = {
                            selectedCategory = if (selectedCategory == cat) "All" else cat
                        },
                        label = { Text(cat) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                EmptyStatePanel(
                    icon = Icons.Default.Quiz,
                    title = "No Tests Found for ${BatchClasses.label(selectedBatch)}",
                    subtitle = if (isAdminView) {
                        "Create a timed test for ${BatchClasses.label(selectedBatch)} or seed the Starter Pack in Admin Control."
                    } else {
                        "Tests for ${BatchClasses.label(selectedBatch)} will appear here once published."
                    }
                )
                if (isAdminView) {
                    Button(onClick = onOpenAdmin) {
                        Text("Open Admin Test Builder")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { test ->
                    val unlocked = !test.paidOnly || isAdminView || (profile?.hasAccessToBatch(test.batchClass) == true)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_card_${test.id}"),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(
                                        text = BatchClasses.label(test.batchClass),
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    StatusPill(
                                        text = test.setName,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (test.paidOnly) {
                                    StatusPill(
                                        text = "PAID BATCH",
                                        containerColor = LuminousGold.copy(alpha = 0.22f),
                                        contentColor = MidnightInk
                                    )
                                } else {
                                    StatusPill(
                                        text = "FREE",
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            Text(text = test.title, style = MaterialTheme.typography.titleLarge)
                            if (test.description.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = test.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Timer,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "${test.durationMinutes} min",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                Text(
                                    text = "${test.questionCount} Qs",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                Text(
                                    text = "+${test.marksPerQuestion} / -${test.negativeMarks}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }

                            Spacer(Modifier.height(14.dp))
                            if (unlocked) {
                                Button(
                                    onClick = { onStartTest(test) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("start_test_${test.id}")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Start Timed Test")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onUpgradePass,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.primary
                                    )
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.Default.WorkspacePremium, contentDescription = null, modifier = Modifier.size(18.dp), tint = LuminousGold)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Unlock ${BatchClasses.label(test.batchClass)} Pass")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
