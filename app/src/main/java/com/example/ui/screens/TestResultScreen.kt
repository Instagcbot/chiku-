package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.TestRanking
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LuminousGold
import com.example.ui.viewmodel.CompletedTestSummary
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestResultScreen(
    summary: CompletedTestSummary,
    rankingsFlow: Flow<List<TestRanking>>,
    currentUserId: String,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val rankings by rankingsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var selectedTab by remember { mutableIntStateOf(0) }

    val myRankIndex = rankings.indexOfFirst { it.userId == currentUserId }
    val myRankLabel = if (myRankIndex >= 0) "#${myRankIndex + 1} / ${rankings.size}" else "#1"
    val percentile = if (rankings.size <= 1 || myRankIndex < 0) {
        100
    } else {
        (((rankings.size - myRankIndex).toDouble() / rankings.size) * 100).toInt()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Result & Rank Analysis") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Scorecard & Solutions") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Test Rank (${rankings.size})") })
            }

            if (selectedTab == 0) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(
                                    text = summary.test.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    Column {
                                        Text(
                                            text = "${"%.1f".format(summary.attempt.score)} / ${"%.1f".format(summary.attempt.maxScore)}",
                                            style = MaterialTheme.typography.displayLarge,
                                            color = LuminousGold
                                        )
                                        Text(
                                            text = "${"%.1f".format(summary.attempt.percentage)}% Score • ${summary.attempt.timeSpentSeconds}s taken",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "Rank $myRankLabel",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Text(
                                            text = "$percentile%ile",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = LuminousGold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatChipCard("Correct", "${summary.attempt.correctCount}", EmeraldSuccess, Modifier.weight(1f))
                            StatChipCard("Wrong", "${summary.attempt.wrongCount}", CrimsonAlert, Modifier.weight(1f))
                            StatChipCard("Skipped", "${summary.attempt.unattemptedCount}", MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
                        }
                    }

                    item {
                        Text("Question-by-Question Solutions", style = MaterialTheme.typography.titleLarge)
                    }

                    itemsIndexed(summary.questions) { idx, q ->
                        val chosen = summary.selectedAnswers[idx]
                        val correct = q.correctIndex.toInt()
                        val statusText = when {
                            chosen == null -> "UNATTEMPTED"
                            chosen == correct -> "CORRECT"
                            else -> "WRONG"
                        }
                        val statusColor = when {
                            chosen == null -> MaterialTheme.colorScheme.onSurfaceVariant
                            chosen == correct -> EmeraldSuccess
                            else -> CrimsonAlert
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Q${idx + 1} • ${q.subjectTag}", style = MaterialTheme.typography.labelLarge)
                                    Text(statusText, style = MaterialTheme.typography.labelSmall, color = statusColor, fontWeight = FontWeight.Bold)
                                }
                                Text(q.questionText, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Your Answer: ${chosen?.let { q.optionAt(it) } ?: "Not attempted"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = statusColor
                                )
                                Text(
                                    text = "Correct Answer: ${q.optionAt(correct)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = EmeraldSuccess,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (q.explanation.isNotBlank()) {
                                    Text(
                                        text = "Solution: ${q.explanation}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(rankings) { index, entry ->
                        val isMe = entry.userId == currentUserId
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isMe) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (index == 0) {
                                        Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = LuminousGold)
                                    } else {
                                        Text("#${index + 1}", style = MaterialTheme.typography.titleMedium)
                                    }
                                    Column {
                                        Text(
                                            text = if (isMe) "${entry.displayName} (You)" else entry.displayName,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "${entry.timeSpentSeconds}s • ${"%.1f".format(entry.percentage)}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                StatusPill(
                                    text = "${"%.1f".format(entry.score)} pts",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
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
private fun StatChipCard(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
