package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.PinGateState
import com.example.ui.PinVerifyResult
import com.example.ui.components.TallyLogoMark
import com.example.util.BengaliFormatters
import com.example.util.PinSecurityHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PinLockGateScreen(
    shopName: String,
    gateState: PinGateState,
    onVerifyPin: suspend (String) -> PinVerifyResult,
    onSetupPin: (String) -> Unit,
    onSkipSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val isSetupMode = gateState.needsInitialSetup

    var firstPin by remember(isSetupMode) { mutableStateOf("") }
    var isConfirmStep by remember(isSetupMode) { mutableStateOf(false) }
    var enteredPin by remember(isSetupMode) { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isProcessing by remember { mutableStateOf(false) }

    var remainingLockoutSeconds by remember { mutableLongStateOf(0L) }

    LaunchedEffect(gateState.lockoutUntilMillis) {
        while (true) {
            val diffMs = gateState.lockoutUntilMillis - System.currentTimeMillis()
            if (diffMs > 0L) {
                remainingLockoutSeconds = (diffMs / 1000L) + 1L
                delay(500L)
            } else {
                remainingLockoutSeconds = 0L
                break
            }
        }
    }

    fun handleDigit(digit: Char) {
        if (isProcessing || remainingLockoutSeconds > 0L) return
        if (enteredPin.length >= 4) return
        errorMessage = null
        val updated = enteredPin + digit
        enteredPin = updated

        if (updated.length == 4) {
            if (isSetupMode) {
                if (!isConfirmStep) {
                    firstPin = updated
                    enteredPin = ""
                    isConfirmStep = true
                } else {
                    if (updated == firstPin) {
                        onSetupPin(updated)
                    } else {
                        errorMessage = "পিন দুটি মেলেনি! আবার নতুন পিন দিন।"
                        firstPin = ""
                        enteredPin = ""
                        isConfirmStep = false
                    }
                }
            } else {
                isProcessing = true
                scope.launch {
                    when (val result = onVerifyPin(updated)) {
                        is PinVerifyResult.Success -> {
                            enteredPin = ""
                            errorMessage = null
                        }
                        is PinVerifyResult.Invalid -> {
                            enteredPin = ""
                            errorMessage = "ভুল পিন! আর ${BengaliFormatters.toBengaliNumber(result.remainingBeforeCooldown)} বার চেষ্টা বাকি।"
                        }
                        is PinVerifyResult.LockedOut -> {
                            enteredPin = ""
                            remainingLockoutSeconds = result.remainingSeconds
                            errorMessage = null
                        }
                    }
                    isProcessing = false
                }
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.widthIn(max = 380.dp)
            ) {
                // Header Emblem & Shop Identity
                TallyLogoMark(size = 64.dp)

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = shopName.ifBlank { "আমার টালি খাতা" },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = if (isSetupMode) Icons.Default.Security else Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isSetupMode) "খাতা সুরক্ষিত করুন" else "পিন লক সুরক্ষিত",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Prompt Instruction
                Text(
                    text = when {
                        isSetupMode && !isConfirmStep -> "আপনার টালি খাতা খুলতে একটি ৪ সংখ্যার পিন সেট করুন"
                        isSetupMode && isConfirmStep -> "নিশ্চিত করতে একই ৪ সংখ্যার পিন আবার দিন"
                        else -> "অ্যাপ খুলতে আপনার ৪ সংখ্যার পিন দিন"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                // 4 PIN Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.testTag("pin_dots_row")
                ) {
                    repeat(4) { index ->
                        val filled = index < enteredPin.length
                        val dotColor by animateColorAsState(
                            targetValue = when {
                                errorMessage != null -> MaterialTheme.colorScheme.error
                                filled -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outline
                            },
                            label = "pinDotColor"
                        )
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) dotColor else MaterialTheme.colorScheme.surface
                                )
                                .border(
                                    width = 2.dp,
                                    color = dotColor,
                                    shape = CircleShape
                                )
                        )
                    }
                }

                // Status / Error Message
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.height(24.dp)
                ) {
                    when {
                        remainingLockoutSeconds > 0L -> {
                            Text(
                                text = "অনেকবার ভুল পিন! ${BengaliFormatters.toBengaliNumber(remainingLockoutSeconds)} সেকেন্ড অপেক্ষা করুন",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                        }
                        errorMessage != null -> {
                            Text(
                                text = errorMessage!!,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Bengali Numeric Keypad
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val rows = listOf(
                        listOf('1', '2', '3'),
                        listOf('4', '5', '6'),
                        listOf('7', '8', '9')
                    )
                    rows.forEach { rowDigits ->
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            rowDigits.forEach { digit ->
                                PinDigitButton(
                                    digit = digit,
                                    enabled = remainingLockoutSeconds <= 0L && !isProcessing,
                                    onClick = { handleDigit(digit) }
                                )
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Clear button
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .clickable(enabled = enteredPin.isNotEmpty()) {
                                    enteredPin = ""
                                    errorMessage = null
                                }
                                .testTag("pin_clear_button")
                        ) {
                            Text(
                                text = "মুছুন",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (enteredPin.isNotEmpty()) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                }
                            )
                        }

                        PinDigitButton(
                            digit = '0',
                            enabled = remainingLockoutSeconds <= 0L && !isProcessing,
                            onClick = { handleDigit('0') }
                        )

                        // Backspace button
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .clickable(enabled = enteredPin.isNotEmpty()) {
                                    if (enteredPin.isNotEmpty()) {
                                        enteredPin = enteredPin.dropLast(1)
                                        errorMessage = null
                                    }
                                }
                                .testTag("pin_backspace_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "একটি সংখ্যা মুছুন",
                                tint = if (enteredPin.isNotEmpty()) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                }
                            )
                        }
                    }
                }

                if (isSetupMode) {
                    TextButton(
                        onClick = onSkipSetup,
                        modifier = Modifier.testTag("pin_skip_setup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("এখন নয়, পরে সেট করবো")
                    }
                }
            }
        }
    }
}

@Composable
private fun PinDigitButton(
    digit: Char,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val bengaliLabel = BengaliFormatters.toBengaliDigits(digit.toString())
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 1.dp,
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("pin_digit_$digit")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = bengaliLabel,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                }
            )
        }
    }
}

@Composable
fun SetPinDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("৪ সংখ্যার পিন সেট করুন", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { raw ->
                        val cleaned = PinSecurityHelper.normalizePinDigits(raw).take(4)
                        pin = cleaned
                        error = null
                    },
                    label = { Text("নতুন পিন (৪ সংখ্যা)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("set_pin_input")
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { raw ->
                        val cleaned = PinSecurityHelper.normalizePinDigits(raw).take(4)
                        confirmPin = cleaned
                        error = null
                    },
                    label = { Text("পিন নিশ্চিত করুন") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_set_pin_input")
                )
                if (error != null) {
                    Text(
                        text = error!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        !PinSecurityHelper.isValidPin(pin) -> error = "৪ সংখ্যার পিন দিন।"
                        pin != confirmPin -> error = "পিন দুটি মেলেনি।"
                        else -> onConfirm(pin)
                    }
                },
                modifier = Modifier.testTag("save_new_pin_button")
            ) {
                Text("সংরক্ষণ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}

@Composable
fun ChangePinDialog(
    onDismiss: () -> Unit,
    onChangePin: suspend (currentPin: String, newPin: String) -> Boolean
) {
    val scope = rememberCoroutineScope()
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("পিন পরিবর্তন করুন", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = {
                        currentPin = PinSecurityHelper.normalizePinDigits(it).take(4)
                        error = null
                    },
                    label = { Text("বর্তমান পিন") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("current_pin_input")
                )
                OutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        newPin = PinSecurityHelper.normalizePinDigits(it).take(4)
                        error = null
                    },
                    label = { Text("নতুন পিন (৪ সংখ্যা)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_pin_input")
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = {
                        confirmPin = PinSecurityHelper.normalizePinDigits(it).take(4)
                        error = null
                    },
                    label = { Text("নতুন পিন নিশ্চিত করুন") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_new_pin_input")
                )
                if (error != null) {
                    Text(
                        text = error!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        !PinSecurityHelper.isValidPin(currentPin) -> error = "সঠিক বর্তমান পিন দিন।"
                        !PinSecurityHelper.isValidPin(newPin) -> error = "নতুন পিন অবশ্যই ৪ সংখ্যার হতে হবে।"
                        newPin != confirmPin -> error = "নতুন পিন দুটি মেলেনি।"
                        else -> {
                            scope.launch {
                                val ok = onChangePin(currentPin, newPin)
                                if (ok) {
                                    onDismiss()
                                } else {
                                    error = "বর্তমান পিনটি ভুল হয়েছে।"
                                }
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("confirm_change_pin_button")
            ) {
                Text("পরিবর্তন করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}

@Composable
fun DisablePinDialog(
    onDismiss: () -> Unit,
    onDisablePin: suspend (currentPin: String) -> Boolean
) {
    val scope = rememberCoroutineScope()
    var currentPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("পিন লক বন্ধ করবেন?", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "পিন লক বন্ধ করতে আপনার বর্তমান ৪ সংখ্যার পিন দিন।",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = {
                        currentPin = PinSecurityHelper.normalizePinDigits(it).take(4)
                        error = null
                    },
                    label = { Text("বর্তমান পিন") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("disable_pin_input")
                )
                if (error != null) {
                    Text(
                        text = error!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!PinSecurityHelper.isValidPin(currentPin)) {
                        error = "সঠিক ৪ সংখ্যার পিন দিন।"
                    } else {
                        scope.launch {
                            val ok = onDisablePin(currentPin)
                            if (ok) {
                                onDismiss()
                            } else {
                                error = "পিনটি সঠিক নয়।"
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("confirm_disable_pin_button")
            ) {
                Text("বন্ধ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}
