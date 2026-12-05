package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LuminousGold
import com.example.ui.viewmodel.ActiveTestSession
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TestRunnerScreen(
    session: ActiveTestSession,
    onTickTimer: () -> Unit,
    onSelectOption: (Int, Int) -> Unit,
    onClearOption: (Int) -> Unit,
    onToggleReview: (Int) -> Unit,
    onJumpToQuestion: (Int) -> Unit,
    onSubmitTest: () -> Unit,
    onExitTest: () -> Unit
) {
    var showPaletteSheet by remember { mutableStateOf(false) }
    var showSubmitDialog by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }

    BackHandler { showExitDialog = true }

    LaunchedEffect(session.test.id, session.remainingSeconds > 0) {
        while (session.remainingSeconds > 0) {
            delay(1000L)
            onTickTimer()
        }
    }

    LaunchedEffect(session.remainingSeconds) {
        if (session.remainingSeconds == 0) {
            onSubmitTest()
        }
    }

    val qIdx = session.currentQuestionIndex
    val question = session.questions.getOrNull(qIdx)
    val selectedOption = session.selectedAnswers[qIdx]
    val isMarked = qIdx in session.markedForReview

    val minutes = session.remainingSeconds / 60
    val seconds = session.remainingSeconds % 60
    val timerText = "%02d:%02d".format(minutes, seconds)
    val timerUrgent = session.remainingSeconds <= 60

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = session.test.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1
                        )
                        Text(
                            text = "Q${qIdx + 1} of ${session.questions.size} • +${session.test.marksPerQuestion} / -${session.test.negativeMarks}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { showExitDialog = true }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit test")
                    }
                },
                actions = {
                    Surface(
                        color = if (timerUrgent) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (timerUrgent) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(
                                text = timerText,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(
                        onClick = { showPaletteSheet = true },
                        modifier = Modifier.testTag("test_palette_button")
                    ) {
                        Icon(Icons.Default.GridView, contentDescription = "Question palette")
                    }
                }
            )
        },
        bottomBar = {
            BottomAppBar {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onClearOption(qIdx) },
                        enabled = selectedOption != null
                    ) {
                        Text("Clear")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (qIdx < session.questions.size - 1) {
                            Button(
                                onClick = { onJumpToQuestion(qIdx + 1) },
                                modifier = Modifier.testTag("next_question_button")
                            ) {
                                Text("Save & Next")
                            }
                        } else {
                            Button(
                                onClick = { showSubmitDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                modifier = Modifier.testTag("submit_test_button")
                            ) {
                                Text("Submit Test")
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (question != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LinearProgressIndicator(
                    progress = { (qIdx + 1).toFloat() / session.questions.size.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = question.subjectTag,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    TextButton(onClick = { onToggleReview(qIdx) }) {
                        Icon(
                            imageVector = if (isMarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = null,
                            tint = if (isMarked) LuminousGold else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isMarked) "Marked for Review" else "Mark for Review")
                    }
                }

                Text(
                    text = question.questionText,
                    style = MaterialTheme.typography.titleLarge
                )

                val options = listOf(question.optionA, question.optionB, question.optionC, question.optionD)
                val labels = listOf("A", "B", "C", "D")

                options.forEachIndexed { idx, optText ->
                    val isSelected = selectedOption == idx
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onSelectOption(qIdx, idx) }
                            .testTag("option_$idx"),
                        shape = MaterialTheme.shapes.medium,
                        color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = isSelected, onClick = { onSelectOption(qIdx, idx) })
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${labels[idx]}. ",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(text = optText, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = { onJumpToQuestion(qIdx - 1) },
                        enabled = qIdx > 0
                    ) {
                        Text("← Previous")
                    }
                    TextButton(onClick = { showSubmitDialog = true }) {
                        Text("Finish & Submit Early")
                    }
                }
            }
        }
    }

    if (showPaletteSheet) {
        ModalBottomSheet(onDismissRequest = { showPaletteSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Question Palette", style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Answered: ${session.selectedAnswers.size}", style = MaterialTheme.typography.labelMedium, color = EmeraldSuccess)
                    Text("Review: ${session.markedForReview.size}", style = MaterialTheme.typography.labelMedium, color = LuminousGold)
                    Text("Left: ${session.questions.size - session.selectedAnswers.size}", style = MaterialTheme.typography.labelMedium)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    session.questions.indices.forEach { index ->
                        val answered = index in session.selectedAnswers
                        val review = index in session.markedForReview
                        val bg = when {
                            review -> LuminousGold
                            answered -> EmeraldSuccess
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val fg = if (review || answered) Color.White else MaterialTheme.colorScheme.onSurface
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(bg)
                                .border(
                                    width = if (index == qIdx) 2.5.dp else 0.dp,
                                    color = if (index == qIdx) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable {
                                    onJumpToQuestion(index)
                                    showPaletteSheet = false
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${index + 1}",
                                color = fg,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        showPaletteSheet = false
                        showSubmitDialog = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Submit Test Now")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showSubmitDialog) {
        val answeredCount = session.selectedAnswers.size
        val unattempted = session.questions.size - answeredCount
        AlertDialog(
            onDismissRequest = { showSubmitDialog = false },
            title = { Text("Submit Online Test?") },
            text = {
                Text(
                    "Answered: $answeredCount\nUnattempted: $unattempted\nMarked for Review: ${session.markedForReview.size}\n\nYour score and All-India Rank will be calculated immediately."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitDialog = false
                        onSubmitTest()
                    }
                ) {
                    Text("Submit")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitDialog = false }) {
                    Text("Continue Test")
                }
            }
        )
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("Leave Test?") },
            text = { Text("Your current test progress will not be saved if you exit without submitting.") },
            confirmButton = {
                Button(
                    onClick = {
                        showExitDialog = false
                        onExitTest()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Exit Test")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text("Stay")
                }
            }
        )
    }
}
