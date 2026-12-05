package com.example.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.DoubtTicket
import com.example.data.model.ExamNotification
import com.example.data.model.OnlineTest
import com.example.data.model.PaymentRecord
import com.example.data.model.PaymentSettings
import com.example.data.model.StudyMaterial
import com.example.data.model.UserProfile
import com.example.ui.viewmodel.MainViewModel

@Composable
fun AdminControlScreen(
    viewModel: MainViewModel,
    tests: List<OnlineTest>,
    materials: List<StudyMaterial>,
    doubts: List<DoubtTicket>,
    payments: List<PaymentRecord>,
    paymentSettings: PaymentSettings,
    users: List<UserProfile>,
    notifications: List<ExamNotification>,
    isBusy: Boolean
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Tests", "PDF / PYQ", "Doubts", "Payments", "Alerts")

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(text = "BSEB Admin Control", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "Manage BSEB 10th, 11th & 12th tests, notes/PYQ PDFs, doubts, app name & batch fees",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label) }
                )
            }
        }

        when (selectedTab) {
            0 -> AdminTestsTab(
                tests = tests,
                isBusy = isBusy,
                onCreateTest = { title, cat, batch, set, desc, dur, marks, neg, passPct, paid, qs ->
                    viewModel.createOnlineTest(title, cat, batch, set, desc, dur, marks, neg, passPct, paid, qs) {}
                },
                onTogglePublished = viewModel::toggleTestPublished,
                onDeleteTest = viewModel::deleteTest,
                onSeedStarterPack = viewModel::seedStarterPack
            )

            1 -> AdminMaterialsTab(
                materials = materials,
                isBusy = isBusy,
                onUploadPdfUri = { title, cat, subj, exam, batch, yr, desc, paid, uri ->
                    viewModel.uploadMaterialFromPdfUri(title, cat, subj, exam, batch, yr, desc, paid, uri) {}
                },
                onCreatePdfFromText = { title, cat, subj, exam, batch, yr, desc, body, paid ->
                    viewModel.createPdfFromTextAndUpload(title, cat, subj, exam, batch, yr, desc, body, paid) {}
                },
                onDeleteMaterial = viewModel::deleteMaterial
            )

            2 -> AdminDoubtsTab(
                doubts = doubts,
                pdfManager = viewModel.pdfManager,
                isBusy = isBusy,
                onSolveDoubt = viewModel::solveDoubtWithUri
            )

            3 -> AdminPaymentsTab(
                payments = payments,
                users = users,
                paymentSettings = paymentSettings,
                pdfManager = viewModel.pdfManager,
                isBusy = isBusy,
                onSavePaymentSettings = viewModel::savePaymentSettings,
                onVerifyAndUnlockPayment = viewModel::verifyAndUnlockPayment,
                onUpdatePaymentStatus = viewModel::updatePaymentStatus,
                onGrant365Pass = { uid, active, batch ->
                    viewModel.grant365PassToUser(uid, active, batch)
                }
            )

            else -> AdminAlertsTab(
                notifications = notifications,
                isBusy = isBusy,
                onPublishAlert = { title, msg, type, exam, dateLabel ->
                    viewModel.publishAlert(title, msg, type, exam, dateLabel) {}
                },
                onDeleteAlert = viewModel::deleteAlert
            )
        }
    }
}
