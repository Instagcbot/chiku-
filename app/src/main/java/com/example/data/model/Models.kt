package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MaterialCategory(val label: String) {
    NOTES("Notes"),
    QUESTION_BANK("Question Bank"),
    PYQ("PYQ");

    companion object {
        fun fromRaw(raw: String): MaterialCategory =
            entries.firstOrNull { it.name == raw } ?: NOTES
    }
}

enum class DoubtStatus(val label: String) {
    OPEN("Pending"),
    SOLVED("Solved");

    companion object {
        fun fromRaw(raw: String): DoubtStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class AlertType(val label: String) {
    EXAM_DATE("Exam Date"),
    ADMIT_CARD("Admit Card"),
    NEW_TEST("New Test"),
    NEW_MATERIAL("New PDF"),
    ANNOUNCEMENT("Alert");

    companion object {
        fun fromRaw(raw: String): AlertType =
            entries.firstOrNull { it.name == raw } ?: ANNOUNCEMENT
    }
}

object BatchClasses {
    val options = listOf("10th", "11th", "12th", "ALL")

    fun label(batch: String): String = when (batch) {
        "10th" -> "BSEB 10th"
        "11th" -> "BSEB 11th"
        "12th" -> "BSEB 12th"
        else -> "All BSEB (10/11/12)"
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val targetExam: String = "BSEB 10th (Matric)",
    val batchClass: String = "ALL",
    val purchasedBatches: List<String> = emptyList(),
    val role: String = "STUDENT",
    val subscriptionStatus: String = "FREE",
    val subscriptionPlan: String = "FREE",
    val lastPaymentId: String? = null,
    val subscriptionExpiresAt: Timestamp? = null,
    val streakDays: Long = 0L,
    val totalXp: Long = 0L,
    val testsTaken: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val hasActivePass: Boolean
        get() = subscriptionStatus == "ACTIVE_365" &&
            (subscriptionExpiresAt == null || subscriptionExpiresAt.toDate().time > System.currentTimeMillis())

    val daysRemaining: Int
        get() {
            val exp = subscriptionExpiresAt?.toDate()?.time ?: return 0
            val diffMs = exp - System.currentTimeMillis()
            return if (diffMs <= 0L) 0 else ((diffMs / (1000L * 60 * 60 * 24)) + 1).toInt().coerceAtLeast(1)
        }

    fun hasAccessToBatch(itemBatch: String): Boolean {
        if (!hasActivePass) return false
        if ("ALL" in purchasedBatches) return true
        if (purchasedBatches.isEmpty()) {
            return when (subscriptionPlan) {
                "BATCH_10" -> itemBatch == "10th" || itemBatch == "ALL"
                "BATCH_11" -> itemBatch == "11th" || itemBatch == "ALL"
                "BATCH_12" -> itemBatch == "12th" || itemBatch == "ALL"
                else -> true
            }
        }
        if (itemBatch == "ALL") return purchasedBatches.isNotEmpty()
        return itemBatch in purchasedBatches
    }

    val effectiveBatches: List<String>
        get() {
            if (!hasActivePass) return emptyList()
            if (purchasedBatches.isNotEmpty()) return purchasedBatches
            return when (subscriptionPlan) {
                "BATCH_10" -> listOf("10th")
                "BATCH_11" -> listOf("11th")
                "BATCH_12" -> listOf("12th")
                else -> listOf("ALL")
            }
        }

    val purchasedBatchesLabel: String
        get() {
            val list = effectiveBatches
            if (list.isEmpty()) return "Free"
            if ("ALL" in list) return "All BSEB (10/11/12)"
            return list.joinToString(", ") { BatchClasses.label(it) }
        }
}

@Keep
@IgnoreExtraProperties
data class PublicRank(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val targetExam: String = "BSEB 10th (Matric)",
    val totalXp: Long = 0L,
    val testsTaken: Long = 0L,
    val avgPercentage: Double = 0.0,
    val ranked: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OnlineTest(
    @DocumentId val id: String = "",
    val title: String = "",
    val examCategory: String = "BSEB Board",
    val batchClass: String = "ALL",
    val setName: String = "Set A",
    val description: String = "",
    val durationMinutes: Long = 30L,
    val marksPerQuestion: Double = 2.0,
    val negativeMarks: Double = 0.5,
    val passPercentage: Long = 40L,
    val questionCount: Long = 0L,
    val paidOnly: Boolean = false,
    val published: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TestQuestion(
    @DocumentId val id: String = "",
    val testId: String = "",
    val orderIndex: Long = 0L,
    val questionText: String = "",
    val optionA: String = "",
    val optionB: String = "",
    val optionC: String = "",
    val optionD: String = "",
    val correctIndex: Long = 0L,
    val explanation: String = "",
    val subjectTag: String = "General",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun optionAt(index: Int): String = when (index) {
        0 -> optionA
        1 -> optionB
        2 -> optionC
        3 -> optionD
        else -> ""
    }
}

@Keep
@IgnoreExtraProperties
data class TestAttempt(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userDisplayName: String = "",
    val testId: String = "",
    val testTitle: String = "",
    val score: Double = 0.0,
    val maxScore: Double = 0.0,
    val percentage: Double = 0.0,
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val unattemptedCount: Long = 0L,
    val timeSpentSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TestRanking(
    @DocumentId val id: String = "",
    val testId: String = "",
    val userId: String = "",
    val displayName: String = "",
    val score: Double = 0.0,
    val maxScore: Double = 0.0,
    val percentage: Double = 0.0,
    val timeSpentSeconds: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyMaterial(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "NOTES",
    val subject: String = "General",
    val examName: String = "BSEB Board",
    val batchClass: String = "ALL",
    val year: Long = 2024L,
    val description: String = "",
    val paidOnly: Boolean = false,
    val published: Boolean = true,
    val pageCount: Long = 1L,
    val fileSizeBytes: Long = 0L,
    val chunkCount: Long = 1L,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: MaterialCategory
        get() = MaterialCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class MaterialChunk(
    @DocumentId val id: String = "",
    val materialId: String = "",
    val chunkIndex: Long = 0L,
    val dataBase64: String = ""
)

@Keep
@IgnoreExtraProperties
data class DoubtTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val subject: String = "Maths",
    val questionText: String = "",
    val questionImageBase64: String? = null,
    val status: String = "OPEN",
    val solutionText: String? = null,
    val solutionImageBase64: String? = null,
    val solvedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: DoubtStatus
        get() = DoubtStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class PaymentSettings(
    @DocumentId val id: String = "payment_settings",
    val proPassTitle: String = "BSEB All-Classes Combo (10/11/12)",
    val proPassPriceInr: Long = 999L,
    val proPassOriginalPriceInr: Long = 2999L,
    val mentorPassTitle: String = "BSEB All-Classes + Doubt Pass",
    val mentorPassPriceInr: Long = 1299L,
    val mentorPassOriginalPriceInr: Long = 3499L,
    val class10Title: String = "BSEB Class 10th Paid Batch",
    val class10PriceInr: Long = 499L,
    val class10OriginalPriceInr: Long = 1499L,
    val class11Title: String = "BSEB Class 11th Paid Batch",
    val class11PriceInr: Long = 599L,
    val class11OriginalPriceInr: Long = 1799L,
    val class12Title: String = "BSEB Class 12th Paid Batch",
    val class12PriceInr: Long = 699L,
    val class12OriginalPriceInr: Long = 1999L,
    val durationDays: Long = 365L,
    val upiId: String = "testmitra@upi",
    val merchantName: String = "TestMitra",
    val supportMobile: String? = null,
    val paymentInstructions: String = "Scan QR or pay to UPI ID, then enter your Mobile Number and UTR / Reference Number for fast verification.",
    val scannerImageBase64: String? = null,
    val active: Boolean = true,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val mobileNumber: String = "",
    val utrNumber: String = "",
    val planId: String = "BATCH_10",
    val planTitle: String = "BSEB Class 10th Paid Batch",
    val batchClass: String = "ALL",
    val amountInr: Long = 499L,
    val durationDays: Long = 365L,
    val paymentMethod: String = "UPI QR Scanner",
    val transactionRef: String = "",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExamNotification(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val alertType: String = "ANNOUNCEMENT",
    val examName: String = "BSEB Board",
    val examDateLabel: String = "",
    val active: Boolean = true,
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val alertTypeEnum: AlertType
        get() = AlertType.fromRaw(alertType)
}

data class SubscriptionPlanOption(
    val planId: String,
    val batchClass: String,
    val title: String,
    val subtitle: String,
    val priceInr: Int,
    val originalPriceInr: Int,
    val durationDays: Int,
    val perks: List<String>
)
