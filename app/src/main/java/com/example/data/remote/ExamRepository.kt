package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.local.OfflinePdfManager
import com.example.data.model.DoubtTicket
import com.example.data.model.ExamNotification
import com.example.data.model.MaterialChunk
import com.example.data.model.OnlineTest
import com.example.data.model.PaymentRecord
import com.example.data.model.PaymentSettings
import com.example.data.model.PublicRank
import com.example.data.model.StudyMaterial
import com.example.data.model.TestAttempt
import com.example.data.model.TestQuestion
import com.example.data.model.TestRanking
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID

class ExamRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, uid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    private val bootstrapAdminEmails = setOf(
        "kumarpranav6212@gmail.com",
        "anilmbd010101@gmail.com"
    )

    suspend fun checkIsAdmin(uid: String): Boolean {
        val current = auth.currentUser
        val emailLower = current?.email?.lowercase()
        if (emailLower != null && emailLower in bootstrapAdminEmails && current.isEmailVerified) {
            return true
        }
        return try {
            db.collection("admins").document(uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun ensureUserProfile(
        uid: String,
        displayName: String,
        email: String
    ): Result<Boolean> = try {
        val currentUid = requireUserId()
        check(currentUid == uid) { "Authenticated user mismatch" }
        val isAdminUser = checkIsAdmin(uid)
        val userRef = db.collection("users").document(uid)
        val snap = userRef.get().await()
        val safeName = displayName.ifBlank { email.substringBefore("@").ifBlank { "Student" } }.take(80)
        val safeEmail = email.ifBlank { "student@rankpulse.app" }.take(160)

        if (!snap.exists()) {
            val payload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "email" to safeEmail,
                "targetExam" to "BSEB 10th (Matric)",
                "batchClass" to "ALL",
                "purchasedBatches" to emptyList<String>(),
                "role" to if (isAdminUser) "ADMIN" else "STUDENT",
                "subscriptionStatus" to "FREE",
                "subscriptionPlan" to "FREE",
                "streakDays" to 0L,
                "totalXp" to 0L,
                "testsTaken" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userRef.set(payload).await()
        } else if (isAdminUser && snap.getString("role") != "ADMIN") {
            userRef.update(
                mapOf(
                    "role" to "ADMIN",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        val rankRef = db.collection("public_ranks").document(uid)
        if (!rankRef.get().await().exists()) {
            rankRef.set(
                mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "targetExam" to "BSEB 10th (Matric)",
                    "totalXp" to 0L,
                    "testsTaken" to 0L,
                    "avgPercentage" to 0.0,
                    "ranked" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(isAdminUser)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$uid")
        Result.failure(e)
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    suspend fun updateProfile(
        uid: String,
        displayName: String,
        targetExam: String,
        batchClass: String = "ALL"
    ): Result<Unit> = try {
        val authUid = requireUserId()
        check(authUid == uid)
        val cleanName = displayName.trim().take(80)
        val cleanExam = targetExam.trim().take(60)
        val cleanBatch = batchClass.takeIf { it in listOf("10th", "11th", "12th", "ALL") } ?: "ALL"
        require(cleanName.isNotEmpty() && cleanExam.isNotEmpty()) { "Name and target exam required" }
        val batch = db.batch()
        batch.update(
            db.collection("users").document(uid),
            mapOf(
                "displayName" to cleanName,
                "targetExam" to cleanExam,
                "batchClass" to cleanBatch,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.collection("public_ranks").document(uid),
            mapOf(
                "displayName" to cleanName,
                "targetExam" to cleanExam,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
        Result.failure(e)
    }

    fun observeTests(uid: String, isAdmin: Boolean): Flow<List<OnlineTest>> = flow {
        val query = if (isAdmin) {
            db.collection("tests")
        } else {
            db.collection("tests").whereEqualTo("published", true)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(OnlineTest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "tests", uid)
        )
    }

    suspend fun fetchTestQuestions(testId: String): Result<List<TestQuestion>> = try {
        requireUserId()
        val snap = db.collection("tests").document(testId)
            .collection("questions")
            .whereEqualTo("testId", testId)
            .get()
            .await()
        val list = snap.toObjects(TestQuestion::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.orderIndex }
        Result.success(list)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "tests/$testId/questions")
        Result.failure(e)
    }

    fun observeTestRankings(uid: String, testId: String): Flow<List<TestRanking>> = flow {
        emitAll(
            db.collection("tests").document(testId)
                .collection("rankings")
                .whereEqualTo("testId", testId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TestRanking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<TestRanking> { it.score }
                                .thenBy { it.timeSpentSeconds }
                        )
                }
                .logFirestoreErrors(OperationType.LIST, "tests/$testId/rankings", uid)
        )
    }

    suspend fun submitTestAttempt(
        profile: UserProfile,
        test: OnlineTest,
        score: Double,
        maxScore: Double,
        percentage: Double,
        correctCount: Int,
        wrongCount: Int,
        unattemptedCount: Int,
        timeSpentSeconds: Int,
        existingAttempts: List<TestAttempt>
    ): Result<TestAttempt> = try {
        val uid = requireUserId()
        val attemptId = newId("att")
        val attemptRef = db.collection("test_attempts").document(attemptId)
        val rankingRef = db.collection("tests").document(test.id).collection("rankings").document(uid)
        val userRef = db.collection("users").document(uid)
        val publicRankRef = db.collection("public_ranks").document(uid)

        val earnedXp = (correctCount * 15L + 20L).coerceAtLeast(10L)
        val newTotalXp = profile.totalXp + earnedXp
        val newTestsTaken = profile.testsTaken + 1L
        val newStreak = (profile.streakDays + 1L).coerceAtLeast(1L)
        val allPercentages = existingAttempts.map { it.percentage } + percentage
        val avgPct = if (allPercentages.isEmpty()) percentage else allPercentages.average()

        val batch = db.batch()
        batch.set(
            attemptRef,
            mapOf(
                "userId" to uid,
                "userDisplayName" to profile.displayName.ifBlank { "Student" },
                "testId" to test.id,
                "testTitle" to test.title,
                "score" to score,
                "maxScore" to maxScore,
                "percentage" to percentage.coerceIn(0.0, 100.0),
                "correctCount" to correctCount.toLong(),
                "wrongCount" to wrongCount.toLong(),
                "unattemptedCount" to unattemptedCount.toLong(),
                "timeSpentSeconds" to timeSpentSeconds.toLong().coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            rankingRef,
            mapOf(
                "testId" to test.id,
                "userId" to uid,
                "displayName" to profile.displayName.ifBlank { "Student" },
                "score" to score,
                "maxScore" to maxScore,
                "percentage" to percentage.coerceIn(0.0, 100.0),
                "timeSpentSeconds" to timeSpentSeconds.toLong().coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            userRef,
            mapOf(
                "totalXp" to newTotalXp,
                "testsTaken" to newTestsTaken,
                "streakDays" to newStreak,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            publicRankRef,
            mapOf(
                "userId" to uid,
                "displayName" to profile.displayName.ifBlank { "Student" },
                "targetExam" to profile.targetExam,
                "totalXp" to newTotalXp,
                "testsTaken" to newTestsTaken,
                "avgPercentage" to avgPct.coerceIn(0.0, 100.0),
                "ranked" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()

        Result.success(
            TestAttempt(
                id = attemptId,
                userId = uid,
                userDisplayName = profile.displayName,
                testId = test.id,
                testTitle = test.title,
                score = score,
                maxScore = maxScore,
                percentage = percentage.coerceIn(0.0, 100.0),
                correctCount = correctCount.toLong(),
                wrongCount = wrongCount.toLong(),
                unattemptedCount = unattemptedCount.toLong(),
                timeSpentSeconds = timeSpentSeconds.toLong(),
                createdAt = Timestamp.now()
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "test_attempts")
        Result.failure(e)
    }

    fun observeMyAttempts(uid: String): Flow<List<TestAttempt>> = flow {
        emitAll(
            db.collection("test_attempts")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TestAttempt::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "test_attempts", uid)
        )
    }

    fun observePublicRanks(uid: String): Flow<List<PublicRank>> = flow {
        emitAll(
            db.collection("public_ranks")
                .whereEqualTo("ranked", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PublicRank::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.totalXp }
                }
                .logFirestoreErrors(OperationType.LIST, "public_ranks", uid)
        )
    }

    fun observeStudyMaterials(uid: String, isAdmin: Boolean): Flow<List<StudyMaterial>> = flow {
        val query = if (isAdmin) {
            db.collection("study_materials")
        } else {
            db.collection("study_materials").whereEqualTo("published", true)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(StudyMaterial::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "study_materials", uid)
        )
    }

    suspend fun downloadMaterialPdfBytes(
        materialId: String,
        pdfManager: OfflinePdfManager
    ): Result<ByteArray> = try {
        requireUserId()
        val snap = db.collection("study_materials").document(materialId)
            .collection("chunks")
            .whereEqualTo("materialId", materialId)
            .get()
            .await()
        val chunks = snap.toObjects(MaterialChunk::class.java)
            .sortedBy { it.chunkIndex }
            .map { it.dataBase64 }
        require(chunks.isNotEmpty()) { "PDF content is not available for this material." }
        Result.success(pdfManager.combineBase64Chunks(chunks))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "study_materials/$materialId/chunks")
        Result.failure(e)
    }

    fun observeDoubts(uid: String, isAdmin: Boolean): Flow<List<DoubtTicket>> = flow {
        val query = if (isAdmin) {
            db.collection("doubts")
        } else {
            db.collection("doubts").whereEqualTo("userId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(DoubtTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "doubts", uid)
        )
    }

    suspend fun submitDoubt(
        studentName: String,
        subject: String,
        questionText: String,
        questionImageBase64: String?
    ): Result<Unit> = try {
        val uid = requireUserId()
        val doubtId = newId("dbt")
        val payload = mapOf(
            "userId" to uid,
            "studentName" to studentName.trim().ifBlank { "Student" }.take(80),
            "subject" to subject.trim().ifBlank { "General" }.take(80),
            "questionText" to questionText.trim().take(2000),
            "questionImageBase64" to questionImageBase64?.takeIf { it.isNotBlank() },
            "status" to "OPEN",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
        db.collection("doubts").document(doubtId).set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "doubts")
        Result.failure(e)
    }

    suspend fun solveDoubt(
        doubtId: String,
        solutionText: String,
        solutionImageBase64: String?
    ): Result<Unit> = try {
        val adminUid = requireUserId()
        val payload = mapOf(
            "status" to "SOLVED",
            "solutionText" to solutionText.trim().take(4000),
            "solutionImageBase64" to solutionImageBase64?.takeIf { it.isNotBlank() },
            "solvedBy" to adminUid,
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
        db.collection("doubts").document(doubtId).update(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "doubts/$doubtId")
        Result.failure(e)
    }

    fun observePayments(uid: String, isAdmin: Boolean): Flow<List<PaymentRecord>> = flow {
        val query = if (isAdmin) {
            db.collection("payments")
        } else {
            db.collection("payments").whereEqualTo("userId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "payments", uid)
        )
    }

    fun observePaymentSettings(uid: String): Flow<PaymentSettings> = flow {
        emitAll(
            db.collection("app_config").document("payment_settings")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(PaymentSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: PaymentSettings()
                    } else {
                        PaymentSettings()
                    }
                }
                .logFirestoreErrors(OperationType.GET, "app_config/payment_settings", uid)
        )
    }

    suspend fun savePaymentSettings(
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
        supportMobile: String?,
        paymentInstructions: String,
        scannerImageBase64: String?
    ): Result<Unit> = try {
        val adminUid = requireUserId()
        val payload = mapOf(
            "proPassTitle" to proPassTitle.trim().ifBlank { "BSEB All-Classes Combo (10/11/12)" }.take(120),
            "proPassPriceInr" to proPassPriceInr.coerceIn(1L, 100000L),
            "proPassOriginalPriceInr" to proPassOriginalPriceInr.coerceIn(proPassPriceInr.coerceAtLeast(1L), 200000L),
            "mentorPassTitle" to mentorPassTitle.trim().ifBlank { "BSEB All-Classes + Doubt Pass" }.take(120),
            "mentorPassPriceInr" to mentorPassPriceInr.coerceIn(1L, 100000L),
            "mentorPassOriginalPriceInr" to mentorPassOriginalPriceInr.coerceIn(mentorPassPriceInr.coerceAtLeast(1L), 200000L),
            "class10Title" to class10Title.trim().ifBlank { "BSEB Class 10th Paid Batch" }.take(120),
            "class10PriceInr" to class10PriceInr.coerceIn(1L, 100000L),
            "class10OriginalPriceInr" to class10OriginalPriceInr.coerceIn(class10PriceInr.coerceAtLeast(1L), 200000L),
            "class11Title" to class11Title.trim().ifBlank { "BSEB Class 11th Paid Batch" }.take(120),
            "class11PriceInr" to class11PriceInr.coerceIn(1L, 100000L),
            "class11OriginalPriceInr" to class11OriginalPriceInr.coerceIn(class11PriceInr.coerceAtLeast(1L), 200000L),
            "class12Title" to class12Title.trim().ifBlank { "BSEB Class 12th Paid Batch" }.take(120),
            "class12PriceInr" to class12PriceInr.coerceIn(1L, 100000L),
            "class12OriginalPriceInr" to class12OriginalPriceInr.coerceIn(class12PriceInr.coerceAtLeast(1L), 200000L),
            "durationDays" to durationDays.coerceIn(1L, 3650L),
            "upiId" to upiId.trim().ifBlank { "testmitra@upi" }.take(100),
            "merchantName" to merchantName.trim().ifBlank { "TestMitra" }.take(80),
            "supportMobile" to supportMobile?.trim()?.takeIf { it.isNotBlank() }?.take(20),
            "paymentInstructions" to paymentInstructions.trim().take(500),
            "scannerImageBase64" to scannerImageBase64?.takeIf { it.isNotBlank() },
            "active" to true,
            "updatedBy" to adminUid,
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>

        db.collection("app_config").document("payment_settings").set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "app_config/payment_settings")
        Result.failure(e)
    }

    suspend fun submitUtrPayment(
        profile: UserProfile,
        planId: String,
        planTitle: String,
        batchClass: String,
        amountInr: Int,
        durationDays: Long,
        paymentMethod: String,
        mobileNumber: String,
        utrNumber: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        val paymentId = newId("pay")
        val cleanUtr = utrNumber.trim().take(80)
        val cleanMobile = mobileNumber.trim().take(20)
        val cleanDays = durationDays.coerceIn(1L, 3650L)
        val cleanBatch = batchClass.takeIf { it in listOf("10th", "11th", "12th", "ALL") } ?: "ALL"

        db.collection("payments").document(paymentId).set(
            mapOf(
                "userId" to uid,
                "userName" to profile.displayName.ifBlank { "Student" }.take(80),
                "mobileNumber" to cleanMobile,
                "utrNumber" to cleanUtr,
                "planId" to planId,
                "planTitle" to planTitle.trim().take(120),
                "batchClass" to cleanBatch,
                "amountInr" to amountInr.toLong().coerceIn(1L, 100000L),
                "durationDays" to cleanDays,
                "paymentMethod" to paymentMethod.trim().take(60),
                "transactionRef" to cleanUtr,
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "payments")
        Result.failure(e)
    }

    fun observeNotifications(uid: String, isAdmin: Boolean): Flow<List<ExamNotification>> = flow {
        val query = if (isAdmin) {
            db.collection("notifications")
        } else {
            db.collection("notifications").whereEqualTo("active", true)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(ExamNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "notifications", uid)
        )
    }

    // --- Admin Operations ---

    fun observeAllUsersForAdmin(uid: String): Flow<List<UserProfile>> = flow {
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(OperationType.LIST, "users", uid)
        )
    }

    suspend fun createTestWithQuestions(
        title: String,
        examCategory: String,
        batchClass: String = "ALL",
        setName: String,
        description: String,
        durationMinutes: Int,
        marksPerQuestion: Double,
        negativeMarks: Double,
        passPercentage: Int,
        paidOnly: Boolean,
        published: Boolean,
        questions: List<TestQuestion>
    ): Result<String> = try {
        val adminUid = requireUserId()
        val testId = newId("tst")
        val cleanBatch = batchClass.takeIf { it in listOf("10th", "11th", "12th", "ALL") } ?: "ALL"
        val testRef = db.collection("tests").document(testId)
        val batch = db.batch()
        batch.set(
            testRef,
            mapOf(
                "title" to title.trim().take(140),
                "examCategory" to examCategory.trim().take(60),
                "batchClass" to cleanBatch,
                "setName" to setName.trim().take(60),
                "description" to description.trim().take(600),
                "durationMinutes" to durationMinutes.toLong().coerceIn(1L, 360L),
                "marksPerQuestion" to marksPerQuestion.coerceIn(0.5, 100.0),
                "negativeMarks" to negativeMarks.coerceIn(0.0, 50.0),
                "passPercentage" to passPercentage.toLong().coerceIn(0L, 100L),
                "questionCount" to questions.size.toLong(),
                "paidOnly" to paidOnly,
                "published" to published,
                "createdBy" to adminUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        questions.forEachIndexed { idx, q ->
            val qId = newId("q")
            batch.set(
                testRef.collection("questions").document(qId),
                mapOf(
                    "testId" to testId,
                    "orderIndex" to idx.toLong(),
                    "questionText" to q.questionText.trim().take(2000),
                    "optionA" to q.optionA.trim().take(500),
                    "optionB" to q.optionB.trim().take(500),
                    "optionC" to q.optionC.trim().take(500),
                    "optionD" to q.optionD.trim().take(500),
                    "correctIndex" to q.correctIndex.coerceIn(0L, 3L),
                    "explanation" to q.explanation.trim().take(2000),
                    "subjectTag" to q.subjectTag.trim().ifBlank { "General" }.take(60),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
        Result.success(testId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "tests")
        Result.failure(e)
    }

    suspend fun addQuestionToTest(testId: String, question: TestQuestion, nextIndex: Int): Result<Unit> = try {
        requireUserId()
        val testRef = db.collection("tests").document(testId)
        val qRef = testRef.collection("questions").document(newId("q"))
        val batch = db.batch()
        batch.set(
            qRef,
            mapOf(
                "testId" to testId,
                "orderIndex" to nextIndex.toLong(),
                "questionText" to question.questionText.trim().take(2000),
                "optionA" to question.optionA.trim().take(500),
                "optionB" to question.optionB.trim().take(500),
                "optionC" to question.optionC.trim().take(500),
                "optionD" to question.optionD.trim().take(500),
                "correctIndex" to question.correctIndex.coerceIn(0L, 3L),
                "explanation" to question.explanation.trim().take(2000),
                "subjectTag" to question.subjectTag.trim().ifBlank { "General" }.take(60),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            testRef,
            mapOf(
                "questionCount" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "tests/$testId/questions")
        Result.failure(e)
    }

    suspend fun toggleTestPublished(testId: String, published: Boolean): Result<Unit> = try {
        requireUserId()
        db.collection("tests").document(testId).update(
            mapOf(
                "published" to published,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "tests/$testId")
        Result.failure(e)
    }

    suspend fun deleteTest(testId: String): Result<Unit> = try {
        requireUserId()
        db.collection("tests").document(testId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "tests/$testId")
        Result.failure(e)
    }

    suspend fun uploadStudyMaterial(
        title: String,
        category: String,
        subject: String,
        examName: String,
        batchClass: String = "ALL",
        year: Long,
        description: String,
        paidOnly: Boolean,
        published: Boolean,
        pageCount: Int,
        pdfBytes: ByteArray,
        pdfManager: OfflinePdfManager
    ): Result<String> = try {
        val adminUid = requireUserId()
        val materialId = newId("mat")
        val cleanBatch = batchClass.takeIf { it in listOf("10th", "11th", "12th", "ALL") } ?: "ALL"
        val chunks = pdfManager.splitToBase64Chunks(pdfBytes)
        require(chunks.isNotEmpty() && chunks.size <= 55) { "PDF size out of supported chunk range" }

        val matRef = db.collection("study_materials").document(materialId)
        val batch = db.batch()
        batch.set(
            matRef,
            mapOf(
                "title" to title.trim().take(160),
                "category" to category,
                "subject" to subject.trim().take(80),
                "examName" to examName.trim().take(80),
                "batchClass" to cleanBatch,
                "year" to year.coerceIn(1990L, 2100L),
                "description" to description.trim().take(1000),
                "paidOnly" to paidOnly,
                "published" to published,
                "pageCount" to pageCount.toLong().coerceAtLeast(1L),
                "fileSizeBytes" to pdfBytes.size.toLong().coerceAtLeast(1L),
                "chunkCount" to chunks.size.toLong(),
                "createdBy" to adminUid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        chunks.forEachIndexed { idx, b64 ->
            batch.set(
                matRef.collection("chunks").document("chunk_$idx"),
                mapOf(
                    "materialId" to materialId,
                    "chunkIndex" to idx.toLong(),
                    "dataBase64" to b64
                )
            )
        }
        batch.commit().await()
        Result.success(materialId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "study_materials")
        Result.failure(e)
    }

    suspend fun deleteStudyMaterial(materialId: String): Result<Unit> = try {
        requireUserId()
        db.collection("study_materials").document(materialId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "study_materials/$materialId")
        Result.failure(e)
    }

    suspend fun publishNotification(
        title: String,
        message: String,
        alertType: String,
        examName: String,
        examDateLabel: String
    ): Result<Unit> = try {
        val adminUid = requireUserId()
        val notifId = newId("ntf")
        db.collection("notifications").document(notifId).set(
            mapOf(
                "title" to title.trim().take(140),
                "message" to message.trim().take(1000),
                "alertType" to alertType,
                "examName" to examName.trim().take(80),
                "examDateLabel" to examDateLabel.trim().take(60),
                "active" to true,
                "createdBy" to adminUid,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "notifications")
        Result.failure(e)
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> = try {
        requireUserId()
        db.collection("notifications").document(notificationId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "notifications/$notificationId")
        Result.failure(e)
    }

    suspend fun adminVerifyAndUnlockPayment(payment: PaymentRecord): Result<Unit> = try {
        requireUserId()
        val validDays = payment.durationDays.coerceIn(1L, 3650L)
        val expiresAt = Timestamp(Date(System.currentTimeMillis() + validDays * 24L * 60L * 60L * 1000L))
        val targetBatch = payment.batchClass.takeIf { it in listOf("10th", "11th", "12th", "ALL") }
            ?: when (payment.planId) {
                "BATCH_10" -> "10th"
                "BATCH_11" -> "11th"
                "BATCH_12" -> "12th"
                else -> "ALL"
            }

        val userSnap = db.collection("users").document(payment.userId).get().await()
        val existingBatches = (userSnap.get("purchasedBatches") as? List<*>)
            ?.mapNotNull { it as? String }
            .orEmpty()
        val mergedBatches = (existingBatches + targetBatch).distinct().take(10)

        val batch = db.batch()
        batch.update(
            db.collection("payments").document(payment.id),
            mapOf(
                "status" to "PAID",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            db.collection("users").document(payment.userId),
            mapOf(
                "subscriptionStatus" to "ACTIVE_365",
                "subscriptionPlan" to payment.planId.ifBlank { "PASS_365_PRO" },
                "batchClass" to targetBatch,
                "purchasedBatches" to mergedBatches,
                "lastPaymentId" to payment.id,
                "subscriptionExpiresAt" to expiresAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "payments/${payment.id}")
        Result.failure(e)
    }

    suspend fun adminUpdatePaymentStatus(paymentId: String, newStatus: String): Result<Unit> = try {
        requireUserId()
        db.collection("payments").document(paymentId).update(
            mapOf(
                "status" to newStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "payments/$paymentId")
        Result.failure(e)
    }

    suspend fun adminGrant365Pass(
        targetUserId: String,
        active: Boolean,
        batchClass: String = "ALL"
    ): Result<Unit> = try {
        requireUserId()
        val cleanBatch = batchClass.takeIf { it in listOf("10th", "11th", "12th", "ALL") } ?: "ALL"
        val expiresAt = Timestamp(Date(System.currentTimeMillis() + 365L * 24L * 60L * 60L * 1000L))
        val payload = if (active) {
            val userSnap = db.collection("users").document(targetUserId).get().await()
            val existingBatches = (userSnap.get("purchasedBatches") as? List<*>)
                ?.mapNotNull { it as? String }
                .orEmpty()
            val merged = (existingBatches + cleanBatch).distinct().take(10)
            val planCode = when (cleanBatch) {
                "10th" -> "BATCH_10"
                "11th" -> "BATCH_11"
                "12th" -> "BATCH_12"
                else -> "ADMIN_GRANTED_365"
            }
            mapOf(
                "subscriptionStatus" to "ACTIVE_365",
                "subscriptionPlan" to planCode,
                "batchClass" to cleanBatch,
                "purchasedBatches" to merged,
                "subscriptionExpiresAt" to expiresAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        } else {
            mapOf(
                "subscriptionStatus" to "FREE",
                "subscriptionPlan" to "FREE",
                "purchasedBatches" to emptyList<String>(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }
        db.collection("users").document(targetUserId).update(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$targetUserId")
        Result.failure(e)
    }

    suspend fun seedStarterExamPack(pdfManager: OfflinePdfManager): Result<Unit> = try {
        requireUserId()
        val freeQuestions = listOf(
            TestQuestion(
                questionText = "If x + 1/x = 5, what is the value of x² + 1/x²?",
                optionA = "21",
                optionB = "23",
                optionC = "25",
                optionD = "27",
                correctIndex = 1L,
                explanation = "(x + 1/x)² = x² + 1/x² + 2 => 25 - 2 = 23.",
                subjectTag = "Quantitative Aptitude"
            ),
            TestQuestion(
                questionText = "Which Constitutional Amendment lowered the voting age in India from 21 to 18?",
                optionA = "42nd Amendment",
                optionB = "44th Amendment",
                optionC = "61st Amendment",
                optionD = "73rd Amendment",
                correctIndex = 2L,
                explanation = "The 61st Constitutional Amendment Act, 1988 lowered the voting age to 18.",
                subjectTag = "Polity"
            ),
            TestQuestion(
                questionText = "Find the next number in the series: 3, 9, 27, 81, ?",
                optionA = "162",
                optionB = "243",
                optionC = "324",
                optionD = "216",
                correctIndex = 1L,
                explanation = "Each term is multiplied by 3: 81 × 3 = 243.",
                subjectTag = "Reasoning"
            ),
            TestQuestion(
                questionText = "The SI unit of electrical resistance is:",
                optionA = "Volt",
                optionB = "Ampere",
                optionC = "Ohm",
                optionD = "Watt",
                correctIndex = 2L,
                explanation = "Electrical resistance is measured in Ohms (Ω).",
                subjectTag = "Physics"
            ),
            TestQuestion(
                questionText = "Select the synonym of 'METICULOUS':",
                optionA = "Careless",
                optionB = "Thorough",
                optionC = "Hasty",
                optionD = "Vague",
                correctIndex = 1L,
                explanation = "Meticulous means showing great attention to detail; thorough.",
                subjectTag = "English"
            )
        )
        createTestWithQuestions(
            title = "BSEB 10th (Matric) Science & Maths Mock #1",
            examCategory = "BSEB 10th",
            batchClass = "10th",
            setName = "Set A • Free",
            description = "Timed 15-minute Bihar Board (BSEB) Class 10th mock test with +2 / -0.5 marking.",
            durationMinutes = 15,
            marksPerQuestion = 2.0,
            negativeMarks = 0.5,
            passPercentage = 40,
            paidOnly = false,
            published = true,
            questions = freeQuestions
        ).getOrThrow()

        val proQuestions = listOf(
            TestQuestion(
                questionText = "A train 180 m long passes a pole in 9 seconds. What is its speed in km/h?",
                optionA = "64 km/h",
                optionB = "72 km/h",
                optionC = "80 km/h",
                optionD = "54 km/h",
                correctIndex = 1L,
                explanation = "Speed = 180/9 = 20 m/s = 20 × 18/5 = 72 km/h.",
                subjectTag = "Mathematics"
            ),
            TestQuestion(
                questionText = "Who is known as the Father of the Indian Space Program?",
                optionA = "Homi J. Bhabha",
                optionB = "Vikram Sarabhai",
                optionC = "Satish Dhawan",
                optionD = "A.P.J. Abdul Kalam",
                correctIndex = 1L,
                explanation = "Dr. Vikram Sarabhai founded INCOSPAR and pioneered India's space program.",
                subjectTag = "Science"
            ),
            TestQuestion(
                questionText = "Which acid is present in vinegar?",
                optionA = "Citric Acid",
                optionB = "Acetic Acid",
                optionC = "Tartaric Acid",
                optionD = "Lactic Acid",
                correctIndex = 1L,
                explanation = "Vinegar contains 5–8% acetic acid (ethanoic acid).",
                subjectTag = "Chemistry"
            ),
            TestQuestion(
                questionText = "If A is the brother of B, B is the sister of C, and C is the father of D, how is D related to A?",
                optionA = "Brother",
                optionB = "Nephew or Niece",
                optionC = "Uncle",
                optionD = "Cousin",
                correctIndex = 1L,
                explanation = "A and C are siblings, and D is C's child, so D is A's nephew or niece.",
                subjectTag = "Reasoning"
            )
        )
        createTestWithQuestions(
            title = "BSEB 10th Paid Batch Full Test #1",
            examCategory = "BSEB 10th",
            batchClass = "10th",
            setName = "BSEB 10th Paid",
            description = "Bihar Board Class 10th Paid Batch full-length test with rank & percentile analysis.",
            durationMinutes = 25,
            marksPerQuestion = 4.0,
            negativeMarks = 1.0,
            passPercentage = 50,
            paidOnly = true,
            published = true,
            questions = proQuestions
        ).getOrThrow()

        createTestWithQuestions(
            title = "BSEB 12th (Inter) Physics & Maths Mock #1",
            examCategory = "BSEB 12th",
            batchClass = "12th",
            setName = "BSEB 12th Paid",
            description = "Bihar Board Class 12th Paid Batch Physics & Maths practice test.",
            durationMinutes = 25,
            marksPerQuestion = 4.0,
            negativeMarks = 1.0,
            passPercentage = 50,
            paidOnly = true,
            published = true,
            questions = proQuestions
        ).getOrThrow()

        val notesPdf = pdfManager.generatePdfFromText(
            title = "BSEB Class 10th Maths Formula Notes",
            subtitle = "BSEB 10TH PAID BATCH • NOTES",
            bodyText = """
                1. ALGEBRA IDENTITIES
                • (a + b)² = a² + 2ab + b²
                • (a - b)² = a² - 2ab + b²
                • a² - b² = (a + b)(a - b)
                • If x + 1/x = k, then x² + 1/x² = k² - 2 and x³ + 1/x³ = k³ - 3k.

                2. QUADRATIC & ARITHMETIC PROGRESSION
                • nth term of AP: an = a + (n - 1)d
                • Discriminant D = b² - 4ac

                3. GEOMETRY QUICK FACTS
                • Sum of interior angles of an n-sided polygon = (n - 2) × 180°
                • Area of equilateral triangle = (√3 / 4) a²
                • Circumradius of right triangle = Hypotenuse / 2.
            """.trimIndent()
        )
        uploadStudyMaterial(
            title = "BSEB 10th Paid Batch Maths Formula Notes",
            category = "NOTES",
            subject = "Mathematics",
            examName = "BSEB 10th",
            batchClass = "10th",
            year = 2025L,
            description = "BSEB Class 10th Paid Batch chapter-wise algebra, AP, and geometry notes.",
            paidOnly = true,
            published = true,
            pageCount = notesPdf.pageCount,
            pdfBytes = notesPdf.bytes,
            pdfManager = pdfManager
        ).getOrThrow()

        val pyq2024 = pdfManager.generatePdfFromText(
            title = "BSEB 11th 2024 Solved Question Bank",
            subtitle = "BSEB YEAR-WISE PYQ ARCHIVE • 2024",
            bodyText = """
                PAPER DETAILS: BSEB Class 11th | Year: 2024

                Q1. Which river is known as Dakshin Ganga?
                Ans: Godavari. It is the largest peninsular river system in India.

                Q2. If sin θ + cos θ = √2, find tan θ + cot θ.
                Ans: Squaring both sides gives 1 + 2 sin θ cos θ = 2 => sin θ cos θ = 1/2.
                tan θ + cot θ = 1 / (sin θ cos θ) = 2.

                Q3. Who authored the book 'Wings of Fire'?
                Ans: Dr. A.P.J. Abdul Kalam with Arun Tiwari.

                Q4. A sum doubles itself in 8 years at simple interest. What is the rate of interest?
                Ans: Rate = 100 / 8 = 12.5% per annum.
            """.trimIndent()
        )
        uploadStudyMaterial(
            title = "BSEB 11th 2024 Solved PYQ & Question Bank",
            category = "PYQ",
            subject = "Physics & Maths",
            examName = "BSEB 11th",
            batchClass = "11th",
            year = 2024L,
            description = "Year-by-year 2024 solved previous year question paper PDF for BSEB 11th.",
            paidOnly = false,
            published = true,
            pageCount = pyq2024.pageCount,
            pdfBytes = pyq2024.bytes,
            pdfManager = pdfManager
        ).getOrThrow()

        val pyq2023 = pdfManager.generatePdfFromText(
            title = "BSEB Class 12th 2023 Question Bank & PYQ",
            subtitle = "BSEB YEAR-WISE PYQ ARCHIVE • 2023",
            bodyText = """
                PAPER DETAILS: BSEB Class 12th (Inter) | Year: 2023

                Q1. Fundamental Duties were added to the Indian Constitution on the recommendation of which committee?
                Ans: Swaran Singh Committee (42nd Amendment, 1976).

                Q2. Find the compound interest on ₹10,000 at 10% p.a. for 2 years compounded annually.
                Ans: CI = 10000 × (1.1² - 1) = ₹2,100.

                Q3. Which vitamin deficiency causes Scurvy?
                Ans: Vitamin C (Ascorbic Acid).
            """.trimIndent()
        )
        uploadStudyMaterial(
            title = "BSEB 12th 2023 Paid PYQ PDF",
            category = "PYQ",
            subject = "All Subjects",
            examName = "BSEB 12th",
            batchClass = "12th",
            year = 2023L,
            description = "BSEB Class 12th Year 2023 complete PYQ PDF with detailed answer keys.",
            paidOnly = true,
            published = true,
            pageCount = pyq2023.pageCount,
            pdfBytes = pyq2023.bytes,
            pdfManager = pdfManager
        ).getOrThrow()

        publishNotification(
            title = "BSEB Matric (10th) & Inter (12th) 2026 Batch Live",
            message = "BSEB Class 10th, 11th & 12th Paid Batches, Model Sets & Year-Wise PYQ PDFs (2023-2025) are now live.",
            alertType = "EXAM_DATE",
            examName = "BSEB 10th & 12th",
            examDateLabel = "15 Jan 2027"
        ).getOrThrow()

        publishNotification(
            title = "BSEB Doubt Solver Photo Desk Open",
            message = "Upload a clear photo of any tough BSEB question in the Doubts tab and receive a step-by-step solved photo.",
            alertType = "ANNOUNCEMENT",
            examName = "BSEB Board",
            examDateLabel = "Active Now"
        ).getOrThrow()

        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
