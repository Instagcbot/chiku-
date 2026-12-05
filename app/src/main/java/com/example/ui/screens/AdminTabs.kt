package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.OfflinePdfManager
import com.example.data.model.BatchClasses
import com.example.data.model.DoubtStatus
import com.example.data.model.DoubtTicket
import com.example.data.model.ExamNotification
import com.example.data.model.OnlineTest
import com.example.data.model.PaymentRecord
import com.example.data.model.PaymentSettings
import com.example.data.model.StudyMaterial
import com.example.data.model.TestQuestion
import com.example.data.model.UserProfile
import com.example.ui.components.Base64ImageCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LuminousGold
import com.example.ui.theme.MidnightInk

@Composable
fun AdminTestsTab(
    tests: List<OnlineTest>,
    isBusy: Boolean,
    onCreateTest: (
        title: String,
        examCategory: String,
        batchClass: String,
        setName: String,
        description: String,
        durationMinutes: Int,
        marksPerQuestion: Double,
        negativeMarks: Double,
        passPercentage: Int,
        paidOnly: Boolean,
        questions: List<TestQuestion>
    ) -> Unit,
    onTogglePublished: (String, Boolean) -> Unit,
    onDeleteTest: (String) -> Unit,
    onSeedStarterPack: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("BSEB 10th") }
    var batchClass by remember { mutableStateOf("10th") }
    var setName by remember { mutableStateOf("Set A") }
    var description by remember { mutableStateOf("") }
    var durationStr by remember { mutableStateOf("20") }
    var marksStr by remember { mutableStateOf("2.0") }
    var negMarksStr by remember { mutableStateOf("0.5") }
    var passPctStr by remember { mutableStateOf("40") }
    var paidOnly by remember { mutableStateOf(true) }

    // Draft Question inputs
    var qText by remember { mutableStateOf("") }
    var optA by remember { mutableStateOf("") }
    var optB by remember { mutableStateOf("") }
    var optC by remember { mutableStateOf("") }
    var optD by remember { mutableStateOf("") }
    var correctIdx by remember { mutableIntStateOf(0) }
    var explanation by remember { mutableStateOf("") }
    var subjectTag by remember { mutableStateOf("General") }
    val draftQuestions = remember { mutableStateListOf<TestQuestion>() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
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
                        Text("Quick Starter Pack", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Publish sample timed tests, Notes PDF, 2023–2024 PYQ PDFs & alerts in 1 tap.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onSeedStarterPack,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("admin_seed_pack_button")
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Seed")
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Create BSEB Online Test & Sets", style = MaterialTheme.typography.titleLarge)
                    Text("BSEB Batch / Class (10th, 11th, 12th)", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BatchClasses.options.forEach { batchOpt ->
                            item {
                                FilterChip(
                                    selected = batchClass == batchOpt,
                                    onClick = {
                                        batchClass = batchOpt
                                        if (category.startsWith("BSEB")) {
                                            category = BatchClasses.label(batchOpt)
                                        }
                                    },
                                    label = { Text(BatchClasses.label(batchOpt)) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Test Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = category,
                            onValueChange = { category = it },
                            label = { Text("Exam") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = setName,
                            onValueChange = { setName = it },
                            label = { Text("Set Name") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = durationStr,
                            onValueChange = { durationStr = it },
                            label = { Text("Timer (min)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = marksStr,
                            onValueChange = { marksStr = it },
                            label = { Text("+Marks") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = negMarksStr,
                            onValueChange = { negMarksStr = it },
                            label = { Text("-Negative") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Instructions / Description") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Paid Batch Only (${BatchClasses.label(batchClass)})", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = paidOnly, onCheckedChange = { paidOnly = it })
                    }

                    Text("Add MCQ Question (${draftQuestions.size} added)", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = qText,
                        onValueChange = { qText = it },
                        label = { Text("Question Text") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = optA, onValueChange = { optA = it }, label = { Text("Option A") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = optB, onValueChange = { optB = it }, label = { Text("Option B") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = optC, onValueChange = { optC = it }, label = { Text("Option C") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = optD, onValueChange = { optD = it }, label = { Text("Option D") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Correct:", style = MaterialTheme.typography.labelLarge)
                        listOf("A", "B", "C", "D").forEachIndexed { idx, lbl ->
                            FilterChip(
                                selected = correctIdx == idx,
                                onClick = { correctIdx = idx },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = subjectTag,
                            onValueChange = { subjectTag = it },
                            label = { Text("Subject Tag") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = explanation,
                            onValueChange = { explanation = it },
                            label = { Text("Explanation") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (qText.isNotBlank() && optA.isNotBlank() && optB.isNotBlank() && optC.isNotBlank() && optD.isNotBlank()) {
                                draftQuestions.add(
                                    TestQuestion(
                                        questionText = qText.trim(),
                                        optionA = optA.trim(),
                                        optionB = optB.trim(),
                                        optionC = optC.trim(),
                                        optionD = optD.trim(),
                                        correctIndex = correctIdx.toLong(),
                                        explanation = explanation.trim(),
                                        subjectTag = subjectTag.trim().ifBlank { "General" }
                                    )
                                )
                                qText = ""
                                optA = ""
                                optB = ""
                                optC = ""
                                optD = ""
                                explanation = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add Question to Test")
                    }

                    Button(
                        onClick = {
                            onCreateTest(
                                title,
                                category,
                                batchClass,
                                setName,
                                description,
                                durationStr.toIntOrNull()?.coerceIn(1, 360) ?: 20,
                                marksStr.toDoubleOrNull()?.coerceIn(0.5, 100.0) ?: 2.0,
                                negMarksStr.toDoubleOrNull()?.coerceIn(0.0, 50.0) ?: 0.5,
                                passPctStr.toIntOrNull()?.coerceIn(0, 100) ?: 40,
                                paidOnly,
                                draftQuestions.toList()
                            )
                            title = ""
                            description = ""
                            draftQuestions.clear()
                        },
                        enabled = !isBusy && title.trim().length >= 2 && draftQuestions.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_publish_test_button")
                    ) {
                        Text("Publish Online Test (${draftQuestions.size} Qs)")
                    }
                }
            }
        }

        item {
            Text("Manage Existing Tests (${tests.size})", style = MaterialTheme.typography.titleLarge)
        }
        items(tests, key = { it.id }) { test ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                        Text(test.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${BatchClasses.label(test.batchClass)} • ${if (test.paidOnly) "PAID" else "FREE"} • ${test.examCategory} • ${test.setName} • ${test.durationMinutes}m • ${test.questionCount} Qs",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(
                            checked = test.published,
                            onCheckedChange = { onTogglePublished(test.id, it) }
                        )
                        IconButton(onClick = { onDeleteTest(test.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete test", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminMaterialsTab(
    materials: List<StudyMaterial>,
    isBusy: Boolean,
    onUploadPdfUri: (
        title: String,
        category: String,
        subject: String,
        examName: String,
        batchClass: String,
        year: Long,
        description: String,
        paidOnly: Boolean,
        uri: Uri
    ) -> Unit,
    onCreatePdfFromText: (
        title: String,
        category: String,
        subject: String,
        examName: String,
        batchClass: String,
        year: Long,
        description: String,
        body: String,
        paidOnly: Boolean
    ) -> Unit,
    onDeleteMaterial: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("NOTES") } // NOTES, QUESTION_BANK, PYQ
    var batchClass by remember { mutableStateOf("10th") }
    var subject by remember { mutableStateOf("Mathematics") }
    var examName by remember { mutableStateOf("BSEB 10th") }
    var yearStr by remember { mutableStateOf("2025") }
    var description by remember { mutableStateOf("") }
    var bodyText by remember { mutableStateOf("") }
    var paidOnly by remember { mutableStateOf(true) }
    var pickedPdfUri by remember { mutableStateOf<Uri?>(null) }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pickedPdfUri = uri
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Upload BSEB Notes / Q-Bank / PYQ PDF", style = MaterialTheme.typography.titleLarge)

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("NOTES" to "Notes PDF", "QUESTION_BANK" to "Question Bank", "PYQ" to "Year-Wise PYQ").forEach { (key, label) ->
                            item {
                                FilterChip(
                                    selected = category == key,
                                    onClick = { category = key },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    Text("Select BSEB Class / Batch", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BatchClasses.options.forEach { batchOpt ->
                            item {
                                FilterChip(
                                    selected = batchClass == batchOpt,
                                    onClick = {
                                        batchClass = batchOpt
                                        if (examName.startsWith("BSEB")) {
                                            examName = BatchClasses.label(batchOpt)
                                        }
                                    },
                                    label = { Text(BatchClasses.label(batchOpt)) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("PDF Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = examName, onValueChange = { examName = it }, label = { Text("Exam") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = yearStr, onValueChange = { yearStr = it }, label = { Text("Year") }, modifier = Modifier.weight(0.75f))
                    }
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Short Description") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Paid Batch Only (${BatchClasses.label(batchClass)})", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = paidOnly, onCheckedChange = { paidOnly = it })
                    }

                    OutlinedButton(
                        onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (pickedPdfUri == null) "Option A: Pick .PDF File from Device" else "PDF Selected ✓ (Tap to change)")
                    }

                    if (pickedPdfUri != null) {
                        Button(
                            onClick = {
                                val uri = pickedPdfUri ?: return@Button
                                onUploadPdfUri(
                                    title,
                                    category,
                                    subject,
                                    examName,
                                    batchClass,
                                    yearStr.toLongOrNull()?.coerceIn(1990L, 2100L) ?: 2025L,
                                    description,
                                    paidOnly,
                                    uri
                                )
                                title = ""
                                description = ""
                                pickedPdfUri = null
                            },
                            enabled = !isBusy && title.trim().length >= 2,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Upload to ${BatchClasses.label(batchClass)}")
                        }
                    }

                    Text("Option B: Write Content & Auto-Create PDF", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = bodyText,
                        onValueChange = { bodyText = it },
                        label = { Text("Notes / Questions / PYQ Content") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onCreatePdfFromText(
                                title,
                                category,
                                subject,
                                examName,
                                batchClass,
                                yearStr.toLongOrNull()?.coerceIn(1990L, 2100L) ?: 2025L,
                                description,
                                bodyText,
                                paidOnly
                            )
                            title = ""
                            description = ""
                            bodyText = ""
                        },
                        enabled = !isBusy && title.trim().length >= 2 && bodyText.trim().length >= 10,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_generate_pdf_button")
                    ) {
                        Text("Generate PDF & Publish")
                    }
                }
            }
        }

        item {
            Text("Published PDFs (${materials.size})", style = MaterialTheme.typography.titleLarge)
        }
        items(materials, key = { it.id }) { mat ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                        Text(mat.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${mat.categoryEnum.label} • ${BatchClasses.label(mat.batchClass)} • ${if (mat.paidOnly) "PAID" else "FREE"} • ${mat.year} • ${mat.examName} • ${mat.pageCount}p",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeleteMaterial(mat.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete material", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
fun AdminDoubtsTab(
    doubts: List<DoubtTicket>,
    pdfManager: OfflinePdfManager,
    isBusy: Boolean,
    onSolveDoubt: (doubtId: String, solutionText: String, solutionImageUri: Uri?) -> Unit
) {
    var activeSolveDoubtId by remember { mutableStateOf<String?>(null) }
    var solutionText by remember { mutableStateOf("") }
    var solutionImageUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) solutionImageUri = uri
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Student Doubt Queue (${doubts.size})", style = MaterialTheme.typography.titleLarge)
        }
        items(doubts, key = { it.id }) { doubt ->
            val isSolved = doubt.statusEnum == DoubtStatus.SOLVED
            val isEditingThis = activeSolveDoubtId == doubt.id

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${doubt.studentName} • ${doubt.subject}", style = MaterialTheme.typography.titleMedium)
                        StatusPill(
                            text = if (isSolved) "SOLVED" else "OPEN",
                            containerColor = if (isSolved) MaterialTheme.colorScheme.tertiaryContainer else LuminousGold.copy(alpha = 0.22f),
                            contentColor = if (isSolved) MaterialTheme.colorScheme.onTertiaryContainer else MidnightInk
                        )
                    }
                    Text(doubt.questionText, style = MaterialTheme.typography.bodyLarge)
                    if (!doubt.questionImageBase64.isNullOrBlank()) {
                        Base64ImageCard(
                            base64 = doubt.questionImageBase64,
                            caption = "Student Doubt Photo",
                            pdfManager = pdfManager
                        )
                    }

                    if (isSolved && !isEditingThis) {
                        Text(
                            text = "Solution: ${doubt.solutionText.orEmpty()}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldSuccess
                        )
                        if (!doubt.solutionImageBase64.isNullOrBlank()) {
                            Base64ImageCard(
                                base64 = doubt.solutionImageBase64,
                                caption = "Uploaded Solution Photo",
                                pdfManager = pdfManager
                            )
                        }
                    }

                    if (!isEditingThis) {
                        OutlinedButton(
                            onClick = {
                                activeSolveDoubtId = doubt.id
                                solutionText = doubt.solutionText ?: ""
                                solutionImageUri = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (isSolved) "Update Solution" else "Solve & Upload Solution Photo")
                        }
                    } else {
                        OutlinedTextField(
                            value = solutionText,
                            onValueChange = { solutionText = it },
                            label = { Text("Step-by-step Explanation") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (solutionImageUri != null) {
                            AsyncImage(
                                model = solutionImageUri,
                                contentDescription = "Solution photo preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(MaterialTheme.shapes.medium)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Solution Pic")
                            }
                            Button(
                                onClick = {
                                    onSolveDoubt(doubt.id, solutionText, solutionImageUri)
                                    activeSolveDoubtId = null
                                },
                                enabled = !isBusy && (solutionText.isNotBlank() || solutionImageUri != null),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Mark Solved")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminPaymentsTab(
    payments: List<PaymentRecord>,
    users: List<UserProfile>,
    paymentSettings: PaymentSettings,
    pdfManager: OfflinePdfManager,
    isBusy: Boolean,
    onSavePaymentSettings: (
        proPassTitle: String,
        proPassPriceInr: Long,
        proPassOriginalPriceInr: Long,
        mentorPassTitle: String,
        mentorPassPriceInr: Long,
        mentorPassOriginalPriceInr: Long,
        class10Title: String,
        class10PriceInr: Long,
        class10OriginalPriceInr: Long,
        class11Title: String,
        class11PriceInr: Long,
        class11OriginalPriceInr: Long,
        class12Title: String,
        class12PriceInr: Long,
        class12OriginalPriceInr: Long,
        durationDays: Long,
        upiId: String,
        merchantName: String,
        supportMobile: String,
        paymentInstructions: String,
        scannerImageUri: Uri?,
        existingScannerBase64: String?
    ) -> Unit,
    onVerifyAndUnlockPayment: (PaymentRecord) -> Unit,
    onUpdatePaymentStatus: (String, String) -> Unit,
    onGrant365Pass: (String, Boolean, String) -> Unit
) {
    val totalRevenue = remember(payments) {
        payments.filter { it.status == "PAID" }.sumOf { it.amountInr }
    }
    val pendingCount = remember(payments) {
        payments.count { it.status == "PENDING" }
    }
    val sortedPayments = remember(payments) {
        payments.sortedWith(compareByDescending<PaymentRecord> { it.status == "PENDING" })
    }

    var c10Title by remember(paymentSettings) { mutableStateOf(paymentSettings.class10Title) }
    var c10PriceStr by remember(paymentSettings) { mutableStateOf(paymentSettings.class10PriceInr.toString()) }
    var c10OrigStr by remember(paymentSettings) { mutableStateOf(paymentSettings.class10OriginalPriceInr.toString()) }
    var c11Title by remember(paymentSettings) { mutableStateOf(paymentSettings.class11Title) }
    var c11PriceStr by remember(paymentSettings) { mutableStateOf(paymentSettings.class11PriceInr.toString()) }
    var c11OrigStr by remember(paymentSettings) { mutableStateOf(paymentSettings.class11OriginalPriceInr.toString()) }
    var c12Title by remember(paymentSettings) { mutableStateOf(paymentSettings.class12Title) }
    var c12PriceStr by remember(paymentSettings) { mutableStateOf(paymentSettings.class12PriceInr.toString()) }
    var c12OrigStr by remember(paymentSettings) { mutableStateOf(paymentSettings.class12OriginalPriceInr.toString()) }

    var proTitle by remember(paymentSettings) { mutableStateOf(paymentSettings.proPassTitle) }
    var proPriceStr by remember(paymentSettings) { mutableStateOf(paymentSettings.proPassPriceInr.toString()) }
    var proOrigStr by remember(paymentSettings) { mutableStateOf(paymentSettings.proPassOriginalPriceInr.toString()) }
    var mentorTitle by remember(paymentSettings) { mutableStateOf(paymentSettings.mentorPassTitle) }
    var mentorPriceStr by remember(paymentSettings) { mutableStateOf(paymentSettings.mentorPassPriceInr.toString()) }
    var mentorOrigStr by remember(paymentSettings) { mutableStateOf(paymentSettings.mentorPassOriginalPriceInr.toString()) }
    var durationStr by remember(paymentSettings) { mutableStateOf(paymentSettings.durationDays.toString()) }
    var upiId by remember(paymentSettings) { mutableStateOf(paymentSettings.upiId) }
    var merchantName by remember(paymentSettings) { mutableStateOf(paymentSettings.merchantName) }
    var supportMobile by remember(paymentSettings) { mutableStateOf(paymentSettings.supportMobile.orEmpty()) }
    var instructions by remember(paymentSettings) { mutableStateOf(paymentSettings.paymentInstructions) }
    var pickedScannerUri by remember { mutableStateOf<Uri?>(null) }
    var clearedExistingScanner by remember(paymentSettings) { mutableStateOf(false) }

    val qrPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedScannerUri = uri
            clearedExistingScanner = false
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Course & Test Series Revenue",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                    )
                    Text(
                        text = "₹$totalRevenue",
                        style = MaterialTheme.typography.displayLarge,
                        color = LuminousGold
                    )
                    Text(
                        text = "${payments.count { it.status == "PAID" }} paid • $pendingCount pending UTR • ${users.count { it.hasActivePass }} active pass holders",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        // Course Pricing & QR Scanner Settings
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Course Price & Payment QR Scanner", style = MaterialTheme.typography.titleLarge)
                    }
                    Text(
                        text = "Set how much to charge for each pass, update UPI details, and upload your QR scanner picture.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (pickedScannerUri != null) {
                        AsyncImage(
                            model = pickedScannerUri,
                            contentDescription = "Selected QR Scanner",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(MaterialTheme.shapes.medium)
                        )
                    } else if (!clearedExistingScanner && !paymentSettings.scannerImageBase64.isNullOrBlank()) {
                        Base64ImageCard(
                            base64 = paymentSettings.scannerImageBase64,
                            caption = "Current Payment QR Scanner",
                            pdfManager = pdfManager,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                qrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_upload_qr_button")
                        ) {
                            Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (pickedScannerUri != null || (!clearedExistingScanner && !paymentSettings.scannerImageBase64.isNullOrBlank())) "Change QR Pic" else "Upload QR Scanner")
                        }
                        if (pickedScannerUri != null || (!clearedExistingScanner && !paymentSettings.scannerImageBase64.isNullOrBlank())) {
                            OutlinedButton(
                                onClick = {
                                    pickedScannerUri = null
                                    clearedExistingScanner = true
                                }
                            ) {
                                Text("Remove QR")
                            }
                        }
                    }

                    Text("BSEB 10th, 11th & 12th Batch Prices", style = MaterialTheme.typography.titleMedium)

                    OutlinedTextField(
                        value = c10Title,
                        onValueChange = { c10Title = it },
                        label = { Text("BSEB Class 10th Batch Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = c10PriceStr,
                            onValueChange = { c10PriceStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("10th Price (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = c10OrigStr,
                            onValueChange = { c10OrigStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("10th MRP (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = c11Title,
                        onValueChange = { c11Title = it },
                        label = { Text("BSEB Class 11th Batch Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = c11PriceStr,
                            onValueChange = { c11PriceStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("11th Price (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = c11OrigStr,
                            onValueChange = { c11OrigStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("11th MRP (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = c12Title,
                        onValueChange = { c12Title = it },
                        label = { Text("BSEB Class 12th Batch Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = c12PriceStr,
                            onValueChange = { c12PriceStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("12th Price (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = c12OrigStr,
                            onValueChange = { c12OrigStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("12th MRP (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("BSEB All-Classes Combo Passes", style = MaterialTheme.typography.titleMedium)

                    OutlinedTextField(
                        value = proTitle,
                        onValueChange = { proTitle = it },
                        label = { Text("BSEB All-Classes Combo Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = proPriceStr,
                            onValueChange = { proPriceStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Price (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_pro_price_input")
                        )
                        OutlinedTextField(
                            value = proOrigStr,
                            onValueChange = { proOrigStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("MRP (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = mentorTitle,
                        onValueChange = { mentorTitle = it },
                        label = { Text("BSEB All-Classes + Mentor Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = mentorPriceStr,
                            onValueChange = { mentorPriceStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Pass 2 Price (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = mentorOrigStr,
                            onValueChange = { mentorOrigStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Pass 2 MRP (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = durationStr,
                            onValueChange = { durationStr = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Validity (Days)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = supportMobile,
                            onValueChange = { supportMobile = it },
                            label = { Text("Support Mobile") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = upiId,
                            onValueChange = { upiId = it },
                            label = { Text("UPI ID") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = merchantName,
                            onValueChange = { merchantName = it },
                            label = { Text("App / Academy Name") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_academy_name_input")
                        )
                    }

                    OutlinedTextField(
                        value = instructions,
                        onValueChange = { instructions = it },
                        label = { Text("Student Payment Instructions") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            val c10P = (c10PriceStr.toLongOrNull() ?: 299L).coerceIn(1L, 100000L)
                            val c10O = (c10OrigStr.toLongOrNull() ?: 999L).coerceAtLeast(c10P)
                            val c11P = (c11PriceStr.toLongOrNull() ?: 349L).coerceIn(1L, 100000L)
                            val c11O = (c11OrigStr.toLongOrNull() ?: 1199L).coerceAtLeast(c11P)
                            val c12P = (c12PriceStr.toLongOrNull() ?: 399L).coerceIn(1L, 100000L)
                            val c12O = (c12OrigStr.toLongOrNull() ?: 1299L).coerceAtLeast(c12P)
                            val proP = (proPriceStr.toLongOrNull() ?: 499L).coerceIn(1L, 100000L)
                            val proO = (proOrigStr.toLongOrNull() ?: 1499L).coerceAtLeast(proP)
                            val menP = (mentorPriceStr.toLongOrNull() ?: 799L).coerceIn(1L, 100000L)
                            val menO = (mentorOrigStr.toLongOrNull() ?: 2499L).coerceAtLeast(menP)
                            val days = (durationStr.toLongOrNull() ?: 365L).coerceIn(1L, 3650L)
                            val existingB64 = if (clearedExistingScanner) null else paymentSettings.scannerImageBase64
                            onSavePaymentSettings(
                                proTitle,
                                proP,
                                proO,
                                mentorTitle,
                                menP,
                                menO,
                                c10Title,
                                c10P,
                                c10O,
                                c11Title,
                                c11P,
                                c11O,
                                c12Title,
                                c12P,
                                c12O,
                                days,
                                upiId,
                                merchantName,
                                supportMobile,
                                instructions,
                                pickedScannerUri,
                                existingB64
                            )
                            pickedScannerUri = null
                        },
                        enabled = !isBusy && upiId.trim().length >= 3 && merchantName.trim().length >= 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_save_payment_settings")
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Course Price & QR Scanner")
                    }
                }
            }
        }

        item {
            Text("UTR & Mobile Payment Verification (${payments.size})", style = MaterialTheme.typography.titleLarge)
        }
        items(sortedPayments, key = { it.id }) { pay ->
            val statusColors = when (pay.status) {
                "PAID" -> EmeraldSuccess.copy(alpha = 0.16f) to EmeraldSuccess
                "PENDING" -> LuminousGold.copy(alpha = 0.25f) to MidnightInk
                else -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${pay.userName} • ₹${pay.amountInr}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${pay.planTitle} • ${BatchClasses.label(pay.batchClass)} • ${pay.paymentMethod} • ${pay.durationDays}d",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            text = pay.status,
                            containerColor = statusColors.first,
                            contentColor = statusColors.second
                        )
                    }

                    Text(
                        text = "UTR: ${pay.utrNumber.ifBlank { pay.transactionRef }}   •   Mobile: ${pay.mobileNumber.ifBlank { "N/A" }}",
                        style = MaterialTheme.typography.labelLarge
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (pay.status != "PAID") {
                            Button(
                                onClick = { onVerifyAndUnlockPayment(pay) },
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Verify & Unlock")
                            }
                            if (pay.status == "PENDING") {
                                OutlinedButton(
                                    onClick = { onUpdatePaymentStatus(pay.id, "REJECTED") },
                                    enabled = !isBusy
                                ) {
                                    Text("Reject")
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onUpdatePaymentStatus(pay.id, "REFUNDED") },
                                enabled = !isBusy
                            ) {
                                Text("Mark Refunded")
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Manage User Passes (${users.size})", style = MaterialTheme.typography.titleLarge)
        }
        items(users, key = { it.userId }) { user ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(user.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${user.email} • ${user.subscriptionStatus}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Unlocked: ${user.purchasedBatchesLabel} • Selected: ${BatchClasses.label(user.batchClass)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (user.hasActivePass) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (user.hasActivePass) {
                            OutlinedButton(onClick = { onGrant365Pass(user.userId, false, "ALL") }) {
                                Text("Revoke")
                            }
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BatchClasses.options.forEach { batchOpt ->
                            val hasThis = user.hasActivePass && (batchOpt in user.effectiveBatches || "ALL" in user.effectiveBatches)
                            item {
                                FilterChip(
                                    selected = hasThis,
                                    onClick = { onGrant365Pass(user.userId, true, batchOpt) },
                                    label = { Text("Grant ${if (batchOpt == "ALL") "All" else batchOpt}") }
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
fun AdminAlertsTab(
    notifications: List<ExamNotification>,
    isBusy: Boolean,
    onPublishAlert: (title: String, message: String, alertType: String, examName: String, examDateLabel: String) -> Unit,
    onDeleteAlert: (String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var alertType by remember { mutableStateOf("EXAM_DATE") }
    var examName by remember { mutableStateOf("BSEB 10th & 12th") }
    var dateLabel by remember { mutableStateOf("15 Jan 2027") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Broadcast BSEB Exam Alert", style = MaterialTheme.typography.titleLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("EXAM_DATE", "ADMIT_CARD", "NEW_TEST", "NEW_MATERIAL", "ANNOUNCEMENT").forEach { type ->
                            item {
                                FilterChip(
                                    selected = alertType == type,
                                    onClick = { alertType = type },
                                    label = { Text(type) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Alert Title") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text("Message") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = examName, onValueChange = { examName = it }, label = { Text("BSEB Class / Exam") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = dateLabel, onValueChange = { dateLabel = it }, label = { Text("Date / Tag") }, modifier = Modifier.weight(1f))
                    }
                    Button(
                        onClick = {
                            onPublishAlert(title, message, alertType, examName, dateLabel)
                            title = ""
                            message = ""
                        },
                        enabled = !isBusy && title.trim().length >= 2 && message.trim().length >= 2,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Publish Notification")
                    }
                }
            }
        }

        items(notifications, key = { it.id }) { alert ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                        Text(alert.title, style = MaterialTheme.typography.titleMedium)
                        Text("${alert.examName} • ${alert.examDateLabel}", style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(onClick = { onDeleteAlert(alert.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete alert", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
