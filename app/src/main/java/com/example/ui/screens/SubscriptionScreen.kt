package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.OfflinePdfManager
import com.example.data.model.BatchClasses
import com.example.data.model.PaymentRecord
import com.example.data.model.PaymentSettings
import com.example.data.model.SubscriptionPlanOption
import com.example.data.model.UserProfile
import com.example.ui.components.Base64ImageCard
import com.example.ui.components.ProPassBadge
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LuminousGold
import com.example.ui.theme.MidnightInk

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionScreen(
    profile: UserProfile?,
    plans: List<SubscriptionPlanOption>,
    paymentSettings: PaymentSettings,
    payments: List<PaymentRecord>,
    pdfManager: OfflinePdfManager,
    isBusy: Boolean,
    onSubmitPayment: (
        plan: SubscriptionPlanOption,
        finalAmountInr: Int,
        paymentMethod: String,
        mobileNumber: String,
        utrNumber: String
    ) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var checkoutPlan by remember { mutableStateOf<SubscriptionPlanOption?>(null) }
    var couponCode by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("UPI QR Scanner") }
    var mobileNumber by remember { mutableStateOf("") }
    var utrNumber by remember { mutableStateOf("") }
    var copiedUpi by remember { mutableStateOf(false) }

    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${paymentSettings.durationDays}-Day Test Series & Payments") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(MaterialTheme.shapes.large)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_pro_pass_banner),
                        contentDescription = "Test Series Pass",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, MidnightInk.copy(alpha = 0.92f))))
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                    ) {
                        if (profile?.hasActivePass == true) {
                            ProPassBadge(daysRemaining = profile.daysRemaining)
                            Spacer(Modifier.height(6.dp))
                        }
                        Text(
                            text = if (profile?.hasActivePass == true) {
                                "Active Batch: ${profile.purchasedBatchesLabel}"
                            } else {
                                "${paymentSettings.merchantName} • BSEB 10/11/12"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                        Text(
                            text = "${paymentSettings.durationDays} days validity • BSEB Notes, Question Bank, PYQ PDFs & Tests",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            if (profile?.hasActivePass == true) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = EmeraldSuccess.copy(alpha = 0.14f)),
                        border = BorderStroke(1.dp, EmeraldSuccess.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Purchased Batch Active: ${profile.purchasedBatchesLabel}",
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldSuccess,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${profile.daysRemaining} days remaining • All unlocked batch Notes, Question Banks & Tests are ready.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            // Admin Payment Scanner Quick Info Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text(paymentSettings.merchantName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "UPI ID: ${paymentSettings.upiId}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(paymentSettings.upiId))
                                    copiedUpi = true
                                }
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy UPI ID", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (copiedUpi) "Copied" else "Copy UPI")
                            }
                        }

                        if (!paymentSettings.scannerImageBase64.isNullOrBlank()) {
                            Base64ImageCard(
                                base64 = paymentSettings.scannerImageBase64,
                                caption = "Payment QR Scanner • ${paymentSettings.upiId}",
                                pdfManager = pdfManager,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Text(
                            text = paymentSettings.paymentInstructions,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!paymentSettings.supportMobile.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(15.dp), tint = EmeraldSuccess)
                                Text(
                                    text = "Payment Helpdesk: ${paymentSettings.supportMobile}",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }

            items(plans, key = { it.planId }) { plan ->
                val isBatchUnlocked = profile?.hasAccessToBatch(plan.batchClass) == true
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.5.dp,
                        if (isBatchUnlocked) EmeraldSuccess.copy(alpha = 0.7f) else LuminousGold.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WorkspacePremium,
                                    contentDescription = null,
                                    tint = if (isBatchUnlocked) EmeraldSuccess else LuminousGold
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(plan.title, style = MaterialTheme.typography.titleLarge)
                            }
                            StatusPill(
                                text = if (isBatchUnlocked) "ACTIVE ✓" else BatchClasses.label(plan.batchClass),
                                containerColor = if (isBatchUnlocked) EmeraldSuccess.copy(alpha = 0.18f) else LuminousGold.copy(alpha = 0.22f),
                                contentColor = if (isBatchUnlocked) EmeraldSuccess else MidnightInk
                            )
                        }
                        Text(
                            text = plan.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        plan.perks.forEach { perk ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldSuccess, modifier = Modifier.size(16.dp))
                                Text(perk, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "₹${plan.priceInr}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "₹${plan.originalPriceInr}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    textDecoration = TextDecoration.LineThrough,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = {
                                    copiedUpi = false
                                    checkoutPlan = plan
                                },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("buy_plan_${plan.planId}")
                            ) {
                                Text(if (profile?.hasActivePass == true) "Extend ${plan.durationDays}d" else "Pay via QR & UTR")
                            }
                        }
                    }
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.ReceiptLong, contentDescription = null)
                    Text("Payment History & UTR Status (${payments.size})", style = MaterialTheme.typography.titleLarge)
                }
            }

            if (payments.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No payments recorded yet. Select a pass, scan the QR or pay via UPI, and submit your UTR & Mobile Number!",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(payments, key = { it.id }) { pay ->
                    val statusColors = when (pay.status) {
                        "PAID" -> EmeraldSuccess.copy(alpha = 0.16f) to EmeraldSuccess
                        "PENDING" -> LuminousGold.copy(alpha = 0.25f) to MidnightInk
                        else -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                    }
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
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(pay.planTitle, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${pay.paymentMethod} • ${pay.durationDays}d",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (pay.utrNumber.isNotBlank()) {
                                    Text(
                                        text = "UTR: ${pay.utrNumber}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                if (pay.mobileNumber.isNotBlank()) {
                                    Text(
                                        text = "Mobile: ${pay.mobileNumber}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("₹${pay.amountInr}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                StatusPill(
                                    text = pay.status,
                                    containerColor = statusColors.first,
                                    contentColor = statusColors.second
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    checkoutPlan?.let { plan ->
        val discount = if (couponCode.trim().equals("RANK50", ignoreCase = true)) 100 else 0
        val finalPrice = (plan.priceInr - discount).coerceAtLeast(1)
        val methods = listOf("UPI QR Scanner", "UPI App (GPay / PhonePe / Paytm)", "Bank Transfer / IMPS")
        val mobileDigits = mobileNumber.filter { it.isDigit() }
        val isFormValid = mobileDigits.length in 10..15 && utrNumber.trim().length >= 6

        AlertDialog(
            onDismissRequest = { checkoutPlan = null },
            title = { Text("Scan QR & Submit UTR") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(plan.title, style = MaterialTheme.typography.titleMedium)

                    // QR Scanner / UPI Panel
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), MaterialTheme.shapes.medium)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (!paymentSettings.scannerImageBase64.isNullOrBlank()) {
                                Base64ImageCard(
                                    base64 = paymentSettings.scannerImageBase64,
                                    caption = "Scan & Pay ₹$finalPrice • ${paymentSettings.upiId}",
                                    pdfManager = pdfManager,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.QrCode2,
                                    contentDescription = "Payment QR Scanner",
                                    modifier = Modifier.size(64.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "${paymentSettings.merchantName} • ${paymentSettings.upiId}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            TextButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(paymentSettings.upiId))
                                    copiedUpi = true
                                }
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (copiedUpi) "UPI ID Copied!" else "Copy UPI ID")
                            }
                            Text(
                                text = paymentSettings.paymentInstructions,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    OutlinedTextField(
                        value = mobileNumber,
                        onValueChange = { input ->
                            if (input.length <= 15) mobileNumber = input
                        },
                        label = { Text("Mobile Number *") },
                        placeholder = { Text("10-digit mobile number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payment_mobile_input")
                    )

                    OutlinedTextField(
                        value = utrNumber,
                        onValueChange = { utrNumber = it },
                        label = { Text("UTR / Transaction Ref Number *") },
                        placeholder = { Text("e.g. 429911223344") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payment_utr_input")
                    )

                    OutlinedTextField(
                        value = couponCode,
                        onValueChange = { couponCode = it },
                        label = { Text("Coupon Code (Try RANK50)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                    methods.forEach { method ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { paymentMethod = method },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = paymentMethod == method, onClick = { paymentMethod = method })
                            Text(method, style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    Text(
                        text = "Payable Total: ₹$finalPrice (${plan.durationDays} Days Validity)",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldSuccess,
                        fontWeight = FontWeight.Bold
                    )
                    if (!isFormValid) {
                        Text(
                            text = "Enter valid 10-digit Mobile Number & UTR (min 6 chars) after paying ₹$finalPrice.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSubmitPayment(plan, finalPrice, paymentMethod, mobileNumber, utrNumber)
                        mobileNumber = ""
                        utrNumber = ""
                        checkoutPlan = null
                    },
                    enabled = !isBusy && isFormValid,
                    modifier = Modifier.testTag("confirm_payment_button")
                ) {
                    Text("Submit UTR • ₹$finalPrice")
                }
            },
            dismissButton = {
                TextButton(onClick = { checkoutPlan = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
