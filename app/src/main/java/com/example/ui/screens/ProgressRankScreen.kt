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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PublicRank
import com.example.data.model.TestAttempt
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PerformanceTrendChart
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LuminousGold

@Composable
fun ProgressRankScreen(
    attempts: List<TestAttempt>,
    leaderboard: List<PublicRank>,
    currentUserId: String
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val avgPct = remember(attempts) {
        if (attempts.isEmpty()) 0.0 else attempts.map { it.percentage }.average()
    }
    val myGlobalRank = remember(leaderboard, currentUserId) {
        val idx = leaderboard.indexOfFirst { it.userId == currentUserId }
        if (idx >= 0) "#${idx + 1}" else "#1"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(text = "Progress & Rank", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Track your accuracy trends, test scorecards, and BSEB student standing",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryBox("Global Rank", myGlobalRank, LuminousGold, Modifier.weight(1f))
                SummaryBox("Avg Score", "${"%.1f".format(avgPct)}%", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                SummaryBox("Tests", "${attempts.size}", EmeraldSuccess, Modifier.weight(1f))
            }
        }

        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("My Results") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Leaderboard (${leaderboard.size})") })
        }

        if (selectedTab == 0) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    PerformanceTrendChart(attempts = attempts)
                }

                if (attempts.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Default.TrendingUp,
                            title = "No Test Attempts Yet",
                            subtitle = "Attempt an online test to record your score, accuracy, and rank."
                        )
                    }
                } else {
                    item {
                        Text("Recent Test History", style = MaterialTheme.typography.titleLarge)
                    }
                    items(attempts, key = { it.id }) { attempt ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(attempt.testTitle, style = MaterialTheme.typography.titleMedium)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Correct: ${attempt.correctCount} • Wrong: ${attempt.wrongCount} • ${attempt.timeSpentSeconds}s",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${"%.1f".format(attempt.score)}/${"%.0f".format(attempt.maxScore)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    StatusPill(
                                        text = "${"%.1f".format(attempt.percentage)}%",
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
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
                itemsIndexed(leaderboard, key = { _, item -> item.userId }) { idx, rank ->
                    val isMe = rank.userId == currentUserId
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
                                if (idx < 3) {
                                    Icon(
                                        Icons.Default.EmojiEvents,
                                        contentDescription = "Top rank",
                                        tint = if (idx == 0) LuminousGold else MaterialTheme.colorScheme.secondary
                                    )
                                } else {
                                    Text("#${idx + 1}", style = MaterialTheme.typography.titleMedium)
                                }
                                Column {
                                    Text(
                                        text = if (isMe) "${rank.displayName} (You)" else rank.displayName,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "${rank.targetExam} • ${rank.testsTaken} tests • ${"%.1f".format(rank.avgPercentage)}% avg",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusPill(
                                text = "${rank.totalXp} XP",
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

@Composable
private fun SummaryBox(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
