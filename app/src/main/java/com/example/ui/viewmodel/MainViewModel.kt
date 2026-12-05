package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.BookmarkEntity
import com.example.data.local.NetworkMonitor
import com.example.data.local.OfflineMaterialEntity
import com.example.data.local.OfflinePdfManager
import com.example.data.model.DoubtTicket
import com.example.data.model.ExamNotification
import com.example.data.model.OnlineTest
import com.example.data.model.PaymentRecord
import com.example.data.model.PaymentSettings
import com.example.data.model.PublicRank
import com.example.data.model.StudyMaterial
import com.example.data.model.SubscriptionPlanOption
import com.example.data.model.TestAttempt
import com.example.data.model.TestQuestion
import com.example.data.model.TestRanking
import com.example.data.model.UserProfile
import com.example.data.remote.ExamRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ActiveTestSession(
    val test: OnlineTest,
    val questions: List<TestQuestion>,
    val selectedAnswers: Map<Int, Int> = emptyMap(),
    val markedForReview: Set<Int> = emptySet(),
    val visitedIndices: Set<Int> = setOf(0),
    val currentQuestionIndex: Int = 0,
    val remainingSeconds: Int = 0
)

data class CompletedTestSummary(
    val attempt: TestAttempt,
    val test: OnlineTest,
    val questions: List<TestQuestion>,
    val selectedAnswers: Map<Int, Int>
)

data class PdfViewerSession(
    val materialId: String,
    val title: String,
    val subtitle: String,
    val file: File,
    val pageCount: Int,
    val isOfflineSaved: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: ExamRepository,
    private val appDb: AppDatabase,
    val pdfManager: OfflinePdfManager,
    networkMonitor: NetworkMonitor,
    val currentUserId: String,
    private val initialDisplayName: String,
    private val initialEmail: String
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _previewAsStudent = MutableStateFlow(false)
    val previewAsStudent: StateFlow<Boolean> = _previewAsStudent.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _activeTestSession = MutableStateFlow<ActiveTestSession?>(null)
    val activeTestSession: StateFlow<ActiveTestSession?> = _activeTestSession.asStateFlow()

    private val _lastCompletedTest = MutableStateFlow<CompletedTestSummary?>(null)
    val lastCompletedTest: StateFlow<CompletedTestSummary?> = _lastCompletedTest.asStateFlow()

    private val _pdfViewerSession = MutableStateFlow<PdfViewerSession?>(null)
    val pdfViewerSession: StateFlow<PdfViewerSession?> = _pdfViewerSession.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor.observeIsOnline()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val offlineMaterials: StateFlow<List<OfflineMaterialEntity>> =
        appDb.offlineMaterialDao().observeAllOfflineMaterials()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val bookmarks: StateFlow<List<BookmarkEntity>> =
        appDb.bookmarkDao().observeAllBookmarks()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .toUiState("Failed to load profile")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val testsState: StateFlow<UiState<List<OnlineTest>>> =
        _isAdmin.flatMapLatest { admin ->
            repository.observeTests(currentUserId, admin)
        }.toUiState("Failed to load tests")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val materialsState: StateFlow<UiState<List<StudyMaterial>>> =
        _isAdmin.flatMapLatest { admin ->
            repository.observeStudyMaterials(currentUserId, admin)
        }.toUiState("Failed to load study materials")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val attemptsState: StateFlow<UiState<List<TestAttempt>>> =
        repository.observeMyAttempts(currentUserId)
            .toUiState("Failed to load attempts")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val publicRanksState: StateFlow<UiState<List<PublicRank>>> =
        repository.observePublicRanks(currentUserId)
            .toUiState("Failed to load leaderboard")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val doubtsState: StateFlow<UiState<List<DoubtTicket>>> =
        _isAdmin.flatMapLatest { admin ->
            repository.observeDoubts(currentUserId, admin)
        }.toUiState("Failed to load doubts")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val paymentsState: StateFlow<UiState<List<PaymentRecord>>> =
        _isAdmin.flatMapLatest { admin ->
            repository.observePayments(currentUserId, admin)
        }.toUiState("Failed to load payments")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notificationsState: StateFlow<UiState<List<ExamNotification>>> =
        _isAdmin.flatMapLatest { admin ->
            repository.observeNotifications(currentUserId, admin)
        }.toUiState("Failed to load alerts")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val adminUsersState: StateFlow<UiState<List<UserProfile>>> =
        _isAdmin.flatMapLatest { admin ->
            if (admin) {
                repository.observeAllUsersForAdmin(currentUserId)
                    .toUiState("Failed to load users")
            } else {
                kotlinx.coroutines.flow.flowOf(UiState.Success(emptyList()))
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val paymentSettingsState: StateFlow<PaymentSettings> =
        repository.observePaymentSettings(currentUserId)
            .catch { emit(PaymentSettings()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PaymentSettings())

    val subscriptionPlansState: StateFlow<List<SubscriptionPlanOption>> =
        paymentSettingsState
            .map { settings -> buildPlansFromSettings(settings) }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000L),
                buildPlansFromSettings(PaymentSettings())
            )

    private fun buildPlansFromSettings(settings: PaymentSettings): List<SubscriptionPlanOption> {
        val days = settings.durationDays.toInt().coerceIn(1, 3650)
        return listOf(
            SubscriptionPlanOption(
                planId = "BATCH_10",
                batchClass = "10th",
                title = settings.class10Title,
                subtitle = "BSEB 10th (Matric) • $days-Day Access to 10th Notes, Q-Bank, PYQs & Tests",
                priceInr = settings.class10PriceInr.toInt(),
                originalPriceInr = settings.class10OriginalPriceInr.toInt(),
                durationDays = days,
                perks = listOf(
                    "Full access to BSEB 10th Paid Batch Online Tests",
                    "BSEB 10th Notes, Question Bank & Year-Wise PYQ PDFs",
                    "Offline PDF download + BSEB Class 10th Rank"
                )
            ),
            SubscriptionPlanOption(
                planId = "BATCH_11",
                batchClass = "11th",
                title = settings.class11Title,
                subtitle = "BSEB 11th • $days-Day Access to 11th Notes, Q-Bank, PYQs & Tests",
                priceInr = settings.class11PriceInr.toInt(),
                originalPriceInr = settings.class11OriginalPriceInr.toInt(),
                durationDays = days,
                perks = listOf(
                    "Full access to BSEB 11th Paid Batch Online Tests",
                    "BSEB 11th Notes, Question Bank & Year-Wise PYQ PDFs",
                    "Offline PDF download + BSEB Class 11th Rank"
                )
            ),
            SubscriptionPlanOption(
                planId = "BATCH_12",
                batchClass = "12th",
                title = settings.class12Title,
                subtitle = "BSEB 12th (Inter) • $days-Day Access to 12th Notes, Q-Bank, PYQs & Tests",
                priceInr = settings.class12PriceInr.toInt(),
                originalPriceInr = settings.class12OriginalPriceInr.toInt(),
                durationDays = days,
                perks = listOf(
                    "Full access to BSEB 12th Paid Batch Online Tests",
                    "BSEB 12th Notes, Question Bank & Year-Wise PYQ PDFs",
                    "Offline PDF download + BSEB Class 12th Rank"
                )
            ),
            SubscriptionPlanOption(
                planId = "PASS_365_PRO",
                batchClass = "ALL",
                title = settings.proPassTitle,
                subtitle = "$days-Day Access to BSEB 10th + 11th + 12th All Batches & Rank Analytics",
                priceInr = settings.proPassPriceInr.toInt(),
                originalPriceInr = settings.proPassOriginalPriceInr.toInt(),
                durationDays = days,
                perks = listOf(
                    "$days days unlimited access to BSEB 10th, 11th & 12th paid tests",
                    "All BSEB Notes, Question Banks & Year-wise PYQ PDFs unlocked",
                    "Offline PDF downloads & Priority Doubt Solving"
                )
            ),
            SubscriptionPlanOption(
                planId = "PASS_365_MENTOR",
                batchClass = "ALL",
                title = settings.mentorPassTitle,
                subtitle = "$days-Day BSEB All-Classes Combo + Priority Photo Doubt Solving",
                priceInr = settings.mentorPassPriceInr.toInt(),
                originalPriceInr = settings.mentorPassOriginalPriceInr.toInt(),
                durationDays = days,
                perks = listOf(
                    "Everything in ${settings.proPassTitle}",
                    "Priority mentor photo solutions for uploaded BSEB doubts",
                    "BSEB Exam alerts & $days-day validity guarantee"
                )
            )
        )
    }

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, initialDisplayName, initialEmail)
                .onSuccess { adminFlag ->
                    _isAdmin.value = adminFlag
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Profile sync issue"
                }
        }
    }

    private fun <T> Flow<T>.toUiState(fallbackError: String): Flow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(UiState.Error(root.message ?: fallbackError))
            }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun togglePreviewAsStudent() {
        _previewAsStudent.value = !_previewAsStudent.value
    }

    fun updateProfile(displayName: String, targetExam: String, batchClass: String = "ALL") {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateProfile(currentUserId, displayName, targetExam, batchClass)
                .onSuccess { _statusMessage.value = "Profile updated!" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Could not update profile" }
            _isBusy.value = false
        }
    }

    // --- Test Runner ---

    fun startTest(test: OnlineTest, onReady: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.fetchTestQuestions(test.id)
                .onSuccess { questions ->
                    if (questions.isEmpty()) {
                        _statusMessage.value = "This test has no questions yet. Add questions in Admin Control."
                    } else {
                        _activeTestSession.value = ActiveTestSession(
                            test = test,
                            questions = questions,
                            remainingSeconds = (test.durationMinutes * 60L).toInt().coerceAtLeast(60)
                        )
                        onReady()
                    }
                }
                .onFailure {
                    _statusMessage.value = it.localizedMessage ?: "Unable to load test questions"
                }
            _isBusy.value = false
        }
    }

    fun tickTestTimer() {
        val current = _activeTestSession.value ?: return
        if (current.remainingSeconds > 0) {
            _activeTestSession.value = current.copy(remainingSeconds = current.remainingSeconds - 1)
        }
    }

    fun selectAnswer(questionIndex: Int, optionIndex: Int) {
        val current = _activeTestSession.value ?: return
        _activeTestSession.value = current.copy(
            selectedAnswers = current.selectedAnswers + (questionIndex to optionIndex)
        )
    }

    fun clearAnswer(questionIndex: Int) {
        val current = _activeTestSession.value ?: return
        _activeTestSession.value = current.copy(
            selectedAnswers = current.selectedAnswers - questionIndex
        )
    }

    fun toggleMarkForReview(questionIndex: Int) {
        val current = _activeTestSession.value ?: return
        val nextSet = if (questionIndex in current.markedForReview) {
            current.markedForReview - questionIndex
        } else {
            current.markedForReview + questionIndex
        }
        _activeTestSession.value = current.copy(markedForReview = nextSet)
    }

    fun jumpToQuestion(index: Int) {
        val current = _activeTestSession.value ?: return
        val safeIdx = index.coerceIn(0, (current.questions.size - 1).coerceAtLeast(0))
        _activeTestSession.value = current.copy(
            currentQuestionIndex = safeIdx,
            visitedIndices = current.visitedIndices + safeIdx
        )
    }

    fun submitActiveTest(onSubmitted: () -> Unit) {
        val session = _activeTestSession.value ?: return
        val profile = (userProfileState.value as? UiState.Success)?.data ?: UserProfile(
            userId = currentUserId,
            displayName = initialDisplayName
        )
        val existingAttempts = (attemptsState.value as? UiState.Success)?.data ?: emptyList()

        var correct = 0
        var wrong = 0
        var unattempted = 0
        session.questions.forEachIndexed { idx, q ->
            val selected = session.selectedAnswers[idx]
            when {
                selected == null -> unattempted++
                selected.toLong() == q.correctIndex -> correct++
                else -> wrong++
            }
        }
        val score = correct * session.test.marksPerQuestion - wrong * session.test.negativeMarks
        val maxScore = session.questions.size * session.test.marksPerQuestion
        val percentage = if (maxScore > 0.0) ((score / maxScore) * 100.0).coerceIn(0.0, 100.0) else 0.0
        val totalAllocated = (session.test.durationMinutes * 60L).toInt()
        val spent = (totalAllocated - session.remainingSeconds).coerceAtLeast(1)

        viewModelScope.launch {
            _isBusy.value = true
            repository.submitTestAttempt(
                profile = profile,
                test = session.test,
                score = score,
                maxScore = maxScore,
                percentage = percentage,
                correctCount = correct,
                wrongCount = wrong,
                unattemptedCount = unattempted,
                timeSpentSeconds = spent,
                existingAttempts = existingAttempts
            ).onSuccess { attempt ->
                _lastCompletedTest.value = CompletedTestSummary(
                    attempt = attempt,
                    test = session.test,
                    questions = session.questions,
                    selectedAnswers = session.selectedAnswers
                )
                _activeTestSession.value = null
                onSubmitted()
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to submit test"
            }
            _isBusy.value = false
        }
    }

    fun observeRankingsForTest(testId: String): Flow<List<TestRanking>> =
        repository.observeTestRankings(currentUserId, testId)

    // --- PDF Materials & Offline Mode ---

    fun openMaterialPdf(material: StudyMaterial, onOpened: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val offlineEntity = appDb.offlineMaterialDao().getById(material.id)
                val file: File
                var isSaved = false
                if (offlineEntity != null && File(offlineEntity.localPdfPath).exists()) {
                    file = File(offlineEntity.localPdfPath)
                    isSaved = true
                } else {
                    val bytes = repository.downloadMaterialPdfBytes(material.id, pdfManager).getOrThrow()
                    file = pdfManager.saveTempPdf(material.id, bytes)
                }
                val pages = pdfManager.countPages(file)
                _pdfViewerSession.value = PdfViewerSession(
                    materialId = material.id,
                    title = material.title,
                    subtitle = "${material.categoryEnum.label} • ${material.examName} (${material.year})",
                    file = file,
                    pageCount = pages,
                    isOfflineSaved = isSaved
                )
                onOpened()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Unable to open PDF"
            }
            _isBusy.value = false
        }
    }

    fun openOfflineMaterial(entity: OfflineMaterialEntity, onOpened: () -> Unit) {
        viewModelScope.launch {
            val file = File(entity.localPdfPath)
            if (!file.exists()) {
                _statusMessage.value = "Offline PDF file missing. Please re-download."
                appDb.offlineMaterialDao().deleteById(entity.materialId)
                return@launch
            }
            try {
                val pages = pdfManager.countPages(file)
                _pdfViewerSession.value = PdfViewerSession(
                    materialId = entity.materialId,
                    title = entity.title,
                    subtitle = "${entity.category} • ${entity.examName} (${entity.year})",
                    file = file,
                    pageCount = pages,
                    isOfflineSaved = true
                )
                onOpened()
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Failed to render offline PDF"
            }
        }
    }

    fun saveMaterialOffline(material: StudyMaterial) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val bytes = repository.downloadMaterialPdfBytes(material.id, pdfManager).getOrThrow()
                val file = pdfManager.saveOfflinePdf(material.id, bytes)
                val pages = pdfManager.countPages(file)
                appDb.offlineMaterialDao().insert(
                    OfflineMaterialEntity(
                        materialId = material.id,
                        title = material.title,
                        category = material.categoryEnum.label,
                        subject = material.subject,
                        examName = material.examName,
                        year = material.year,
                        description = material.description,
                        pageCount = pages,
                        fileSizeBytes = bytes.size.toLong(),
                        localPdfPath = file.absolutePath
                    )
                )
                _pdfViewerSession.value?.let { current ->
                    if (current.materialId == material.id) {
                        _pdfViewerSession.value = current.copy(isOfflineSaved = true)
                    }
                }
                _statusMessage.value = "Saved for Offline Reading!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Offline save failed"
            }
            _isBusy.value = false
        }
    }

    fun removeOfflineMaterial(materialId: String) {
        viewModelScope.launch {
            pdfManager.deleteOfflinePdf(materialId)
            appDb.offlineMaterialDao().deleteById(materialId)
            _pdfViewerSession.value?.let { current ->
                if (current.materialId == materialId) {
                    _pdfViewerSession.value = current.copy(isOfflineSaved = false)
                }
            }
            _statusMessage.value = "Removed from offline storage"
        }
    }

    fun toggleBookmark(itemId: String, itemType: String, title: String, subtitle: String) {
        viewModelScope.launch {
            val currentlySaved = bookmarks.value.any { it.itemId == itemId }
            if (currentlySaved) {
                appDb.bookmarkDao().deleteById(itemId)
                _statusMessage.value = "Removed bookmark"
            } else {
                appDb.bookmarkDao().insert(
                    BookmarkEntity(
                        itemId = itemId,
                        itemType = itemType,
                        title = title,
                        subtitle = subtitle
                    )
                )
                _statusMessage.value = "Bookmarked!"
            }
        }
    }

    // --- Doubts & Payments ---

    fun submitDoubtWithUri(subject: String, questionText: String, imageUri: Uri?) {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val name = profile?.displayName ?: initialDisplayName
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val base64 = imageUri?.let { pdfManager.compressImageUriToBase64(it) }
                repository.submitDoubt(name, subject, questionText, base64)
                    .onSuccess { _statusMessage.value = "Doubt submitted! Mentors will reply with a solution." }
                    .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to submit doubt" }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Failed to process doubt image"
            }
            _isBusy.value = false
        }
    }

    fun solveDoubtWithUri(doubtId: String, solutionText: String, solutionImageUri: Uri?) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val base64 = solutionImageUri?.let { pdfManager.compressImageUriToBase64(it) }
                repository.solveDoubt(doubtId, solutionText, base64)
                    .onSuccess { _statusMessage.value = "Doubt marked as Solved!" }
                    .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to save solution" }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Failed to process solution photo"
            }
            _isBusy.value = false
        }
    }

    fun submitManualPayment(
        plan: SubscriptionPlanOption,
        finalAmountInr: Int,
        paymentMethod: String,
        mobileNumber: String,
        utrNumber: String
    ) {
        val profile = (userProfileState.value as? UiState.Success)?.data ?: UserProfile(
            userId = currentUserId,
            displayName = initialDisplayName
        )
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitUtrPayment(
                profile = profile,
                planId = plan.planId,
                planTitle = plan.title,
                batchClass = plan.batchClass,
                amountInr = finalAmountInr,
                durationDays = plan.durationDays.toLong(),
                paymentMethod = paymentMethod,
                mobileNumber = mobileNumber,
                utrNumber = utrNumber
            ).onSuccess {
                _statusMessage.value = "UTR submitted for ${plan.title}! Admin will verify & unlock shortly."
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Payment submission failed"
            }
            _isBusy.value = false
        }
    }

    fun savePaymentSettings(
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
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val base64 = if (scannerImageUri != null) {
                    pdfManager.compressImageUriToBase64(scannerImageUri)
                } else {
                    existingScannerBase64
                }
                repository.savePaymentSettings(
                    proPassTitle = proPassTitle,
                    proPassPriceInr = proPassPriceInr,
                    proPassOriginalPriceInr = proPassOriginalPriceInr,
                    mentorPassTitle = mentorPassTitle,
                    mentorPassPriceInr = mentorPassPriceInr,
                    mentorPassOriginalPriceInr = mentorPassOriginalPriceInr,
                    class10Title = class10Title,
                    class10PriceInr = class10PriceInr,
                    class10OriginalPriceInr = class10OriginalPriceInr,
                    class11Title = class11Title,
                    class11PriceInr = class11PriceInr,
                    class11OriginalPriceInr = class11OriginalPriceInr,
                    class12Title = class12Title,
                    class12PriceInr = class12PriceInr,
                    class12OriginalPriceInr = class12OriginalPriceInr,
                    durationDays = durationDays,
                    upiId = upiId,
                    merchantName = merchantName,
                    supportMobile = supportMobile,
                    paymentInstructions = paymentInstructions,
                    scannerImageBase64 = base64
                ).onSuccess {
                    _statusMessage.value = "Course pricing & QR scanner updated!"
                }.onFailure {
                    _statusMessage.value = it.localizedMessage ?: "Failed to save payment settings"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Failed to process QR scanner image"
            }
            _isBusy.value = false
        }
    }

    fun verifyAndUnlockPayment(payment: PaymentRecord) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.adminVerifyAndUnlockPayment(payment)
                .onSuccess {
                    _statusMessage.value = "Verified! ${payment.planTitle} unlocked for ${payment.userName}."
                }
                .onFailure {
                    _statusMessage.value = it.localizedMessage ?: "Verification failed"
                }
            _isBusy.value = false
        }
    }

    // --- Admin Controls ---

    fun createOnlineTest(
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
        questions: List<TestQuestion>,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.createTestWithQuestions(
                title = title,
                examCategory = examCategory,
                batchClass = batchClass,
                setName = setName,
                description = description,
                durationMinutes = durationMinutes,
                marksPerQuestion = marksPerQuestion,
                negativeMarks = negativeMarks,
                passPercentage = passPercentage,
                paidOnly = paidOnly,
                published = true,
                questions = questions
            ).onSuccess {
                _statusMessage.value = "Online Test published to $batchClass batch!"
                onSuccess()
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to create test"
            }
            _isBusy.value = false
        }
    }

    fun toggleTestPublished(testId: String, published: Boolean) {
        viewModelScope.launch {
            repository.toggleTestPublished(testId, published)
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun deleteTest(testId: String) {
        viewModelScope.launch {
            repository.deleteTest(testId)
                .onSuccess { _statusMessage.value = "Test deleted" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun uploadMaterialFromPdfUri(
        title: String,
        category: String,
        subject: String,
        examName: String,
        batchClass: String,
        year: Long,
        description: String,
        paidOnly: Boolean,
        pdfUri: Uri,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = pdfManager.readPdfFromUri(pdfUri)
                repository.uploadStudyMaterial(
                    title = title,
                    category = category,
                    subject = subject,
                    examName = examName,
                    batchClass = batchClass,
                    year = year,
                    description = description,
                    paidOnly = paidOnly,
                    published = true,
                    pageCount = res.pageCount,
                    pdfBytes = res.bytes,
                    pdfManager = pdfManager
                ).onSuccess {
                    _statusMessage.value = "PDF uploaded to $batchClass batch!"
                    onSuccess()
                }.onFailure {
                    _statusMessage.value = it.localizedMessage ?: "PDF upload failed"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Could not read PDF"
            }
            _isBusy.value = false
        }
    }

    fun createPdfFromTextAndUpload(
        title: String,
        category: String,
        subject: String,
        examName: String,
        batchClass: String,
        year: Long,
        description: String,
        bodyContent: String,
        paidOnly: Boolean,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val subtitle = "$category • $batchClass • $examName • $year"
                val res = pdfManager.generatePdfFromText(title, subtitle, bodyContent)
                repository.uploadStudyMaterial(
                    title = title,
                    category = category,
                    subject = subject,
                    examName = examName,
                    batchClass = batchClass,
                    year = year,
                    description = description,
                    paidOnly = paidOnly,
                    published = true,
                    pageCount = res.pageCount,
                    pdfBytes = res.bytes,
                    pdfManager = pdfManager
                ).onSuccess {
                    _statusMessage.value = "Generated & published PDF to $batchClass batch!"
                    onSuccess()
                }.onFailure {
                    _statusMessage.value = it.localizedMessage ?: "PDF upload failed"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "PDF generation failed"
            }
            _isBusy.value = false
        }
    }

    fun deleteMaterial(materialId: String) {
        viewModelScope.launch {
            repository.deleteStudyMaterial(materialId)
                .onSuccess { _statusMessage.value = "Material deleted" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun publishAlert(
        title: String,
        message: String,
        alertType: String,
        examName: String,
        examDateLabel: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.publishNotification(title, message, alertType, examName, examDateLabel)
                .onSuccess {
                    _statusMessage.value = "Exam Alert published!"
                    onSuccess()
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to publish alert" }
            _isBusy.value = false
        }
    }

    fun deleteAlert(id: String) {
        viewModelScope.launch {
            repository.deleteNotification(id)
                .onSuccess { _statusMessage.value = "Alert removed" }
        }
    }

    fun updatePaymentStatus(paymentId: String, status: String) {
        viewModelScope.launch {
            repository.adminUpdatePaymentStatus(paymentId, status)
                .onSuccess { _statusMessage.value = "Payment updated to $status" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Payment update failed" }
        }
    }

    fun grant365PassToUser(targetUserId: String, active: Boolean, batchClass: String = "ALL") {
        viewModelScope.launch {
            repository.adminGrant365Pass(targetUserId, active, batchClass)
                .onSuccess {
                    _statusMessage.value = if (active) "$batchClass Batch Pass granted!" else "Pass revoked"
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to update pass" }
        }
    }

    fun seedStarterPack() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.seedStarterExamPack(pdfManager)
                .onSuccess { _statusMessage.value = "Starter Exam Pack (Tests, Notes, PYQs, Alerts) published!" }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Seeding failed" }
            _isBusy.value = false
        }
    }
}
