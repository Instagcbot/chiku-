package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.OfflinePdfManager
import com.example.data.model.DoubtStatus
import com.example.data.model.DoubtTicket
import com.example.ui.components.Base64ImageCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LuminousGold
import com.example.ui.theme.MidnightInk

@Composable
fun DoubtsScreen(
    doubts: List<DoubtTicket>,
    pdfManager: OfflinePdfManager,
    isBusy: Boolean,
    onSubmitDoubt: (subject: String, questionText: String, imageUri: Uri?) -> Unit
) {
    var subject by remember { mutableStateOf("Mathematics") }
    var questionText by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) selectedImageUri = uri
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(text = "Photo Doubt Solver", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Upload your question picture and receive a solved picture & explanation",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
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
                        Image(
                            painter = painterResource(id = R.drawable.img_doubt_solve),
                            contentDescription = "Doubt solver illustration",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(MaterialTheme.shapes.medium)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Ask a Doubt", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Attach a photo of your question or write it below.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Subject (e.g. Maths, Physics, Reasoning)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = questionText,
                        onValueChange = { questionText = it },
                        label = { Text("Describe your doubt") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("doubt_question_input")
                    )

                    if (selectedImageUri != null) {
                        AsyncImage(
                            model = selectedImageUri,
                            contentDescription = "Selected doubt photo preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(MaterialTheme.shapes.medium)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("doubt_pick_photo_button")
                        ) {
                            Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (selectedImageUri == null) "Upload Photo" else "Change Photo")
                        }

                        Button(
                            onClick = {
                                onSubmitDoubt(subject, questionText, selectedImageUri)
                                questionText = ""
                                selectedImageUri = null
                            },
                            enabled = !isBusy && questionText.trim().length >= 2,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("doubt_submit_button")
                        ) {
                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Submit Doubt")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Your Doubt History (${doubts.size})",
                style = MaterialTheme.typography.titleLarge
            )
        }

        if (doubts.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Default.PhotoLibrary,
                    title = "No Doubts Submitted Yet",
                    subtitle = "Upload your first question photo above and mentors will reply with a solved photo."
                )
            }
        } else {
            items(doubts, key = { it.id }) { doubt ->
                val isSolved = doubt.statusEnum == DoubtStatus.SOLVED
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = doubt.subject,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            StatusPill(
                                text = if (isSolved) "SOLVED" else "PENDING",
                                containerColor = if (isSolved) MaterialTheme.colorScheme.tertiaryContainer else LuminousGold.copy(alpha = 0.22f),
                                contentColor = if (isSolved) MaterialTheme.colorScheme.onTertiaryContainer else MidnightInk
                            )
                        }

                        Text(
                            text = doubt.questionText,
                            style = MaterialTheme.typography.titleMedium
                        )

                        if (!doubt.questionImageBase64.isNullOrBlank()) {
                            Base64ImageCard(
                                base64 = doubt.questionImageBase64,
                                caption = "Your Question Picture",
                                pdfManager = pdfManager
                            )
                        }

                        if (isSolved) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = EmeraldSuccess,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Mentor Solution",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = EmeraldSuccess
                                        )
                                    }
                                    if (!doubt.solutionText.isNullOrBlank()) {
                                        Text(
                                            text = doubt.solutionText,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    if (!doubt.solutionImageBase64.isNullOrBlank()) {
                                        Base64ImageCard(
                                            base64 = doubt.solutionImageBase64,
                                            caption = "Solved Doubt Picture",
                                            pdfManager = pdfManager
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
}
