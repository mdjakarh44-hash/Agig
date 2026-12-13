package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerSummary
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.ui.theme.LocalTallyColors
import com.example.util.BengaliFormatters
import java.util.Calendar
import java.util.TimeZone

@Composable
fun CustomerFormDialog(
    initialCustomer: CustomerEntity? = null,
    onDismiss: () -> Unit,
    onConfirm: (name: String, phone: String, address: String) -> Unit
) {
    var name by remember(initialCustomer) { mutableStateOf(initialCustomer?.name ?: "") }
    var phone by remember(initialCustomer) { mutableStateOf(initialCustomer?.phone ?: "") }
    var address by remember(initialCustomer) { mutableStateOf(initialCustomer?.address ?: "") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialCustomer == null) "নতুন গ্রাহক যুক্ত করুন" else "গ্রাহকের তথ্য সম্পাদনা",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMessage = null
                    },
                    label = { Text("গ্রাহকের নাম *") },
                    placeholder = { Text("যেমন: রহিম স্টোর") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_name_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = {
                        phone = it
                        errorMessage = null
                    },
                    label = { Text("মোবাইল নম্বর") },
                    placeholder = { Text("যেমন: 017XXXXXXXX") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_phone_input")
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("ঠিকানা") },
                    placeholder = { Text("বাজার বা এলাকার নাম") },
                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_address_input")
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    when {
                        cleanName.isEmpty() -> errorMessage = "অনুগ্রহ করে গ্রাহকের নাম লিখুন।"
                        !BengaliFormatters.isValidPhone(phone) -> errorMessage = "সঠিক মোবাইল নম্বর দিন (৬-১৫ সংখ্যা)।"
                        else -> onConfirm(cleanName, phone.trim(), address.trim())
                    }
                },
                modifier = Modifier.testTag("save_customer_button")
            ) {
                Text(if (initialCustomer == null) "সংরক্ষণ করুন" else "আপডেট করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionFormDialog(
    customers: List<CustomerSummary> = emptyList(),
    fixedCustomerId: Long? = null,
    fixedCustomerName: String? = null,
    initialType: TransactionType = TransactionType.GIVEN,
    existingTransaction: TransactionEntity? = null,
    onDismiss: () -> Unit,
    onConfirm: (
        customerId: Long,
        type: TransactionType,
        amountRaw: String,
        description: String,
        timestamp: Long
    ) -> Unit
) {
    val tallyColors = LocalTallyColors.current
    var selectedCustomerId by remember {
        mutableStateOf(
            existingTransaction?.customerId
                ?: fixedCustomerId
                ?: customers.firstOrNull()?.customer?.id
        )
    }
    var customerMenuExpanded by remember { mutableStateOf(false) }

    var type by remember(existingTransaction, initialType) {
        mutableStateOf(existingTransaction?.type ?: initialType)
    }
    var amountText by remember(existingTransaction) {
        mutableStateOf(
            existingTransaction?.amount?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: ""
        )
    }
    var description by remember(existingTransaction) {
        mutableStateOf(existingTransaction?.description ?: "")
    }
    var timestamp by remember(existingTransaction) {
        mutableLongStateOf(existingTransaction?.timestamp ?: System.currentTimeMillis())
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val selectedCustomerName = fixedCustomerName
        ?: customers.firstOrNull { it.customer.id == selectedCustomerId }?.customer?.name
        ?: "গ্রাহক নির্বাচন করুন"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existingTransaction == null) "নতুন লেনদেন যুক্ত করুন" else "লেনদেন সম্পাদনা করুন",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                if (fixedCustomerId == null && existingTransaction == null) {
                    ExposedDropdownMenuBox(
                        expanded = customerMenuExpanded,
                        onExpandedChange = { customerMenuExpanded = !customerMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedCustomerName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("গ্রাহক *") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerMenuExpanded)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .testTag("tx_customer_selector")
                        )
                        ExposedDropdownMenu(
                            expanded = customerMenuExpanded,
                            onDismissRequest = { customerMenuExpanded = false }
                        ) {
                            customers.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item.customer.name) },
                                    onClick = {
                                        selectedCustomerId = item.customer.id
                                        customerMenuExpanded = false
                                        errorMessage = null
                                    }
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "গ্রাহক: $selectedCustomerName",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Type selector
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = type == TransactionType.GIVEN,
                        onClick = { type = TransactionType.GIVEN },
                        label = { Text("টাকা দিলাম (বাকি)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tallyColors.payableContainer,
                            selectedLabelColor = tallyColors.payable
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tx_type_given")
                    )
                    FilterChip(
                        selected = type == TransactionType.RECEIVED,
                        onClick = { type = TransactionType.RECEIVED },
                        label = { Text("টাকা জমা (পেলাম)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tallyColors.receivableContainer,
                            selectedLabelColor = tallyColors.receivable
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tx_type_received")
                    )
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMessage = null
                    },
                    label = { Text("টাকার পরিমাণ (৳) *") },
                    placeholder = { Text("যেমন: 500 বা ৫০০") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_amount_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("100" to "৳ ১০০", "500" to "৳ ৫০০", "1000" to "৳ ১,০০০", "5000" to "৳ ৫,০০০").forEach { (raw, label) ->
                        SuggestionChip(
                            onClick = {
                                amountText = raw
                                errorMessage = null
                            },
                            label = { Text(label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("বিবরণ / নোট") },
                    placeholder = { Text("পণ্য বা লেনদেনের বিবরণ লিখুন") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tx_description_input")
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tx_date_button")
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(BengaliFormatters.formatShortDate(timestamp))
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("tx_time_button")
                    ) {
                        Icon(Icons.Default.AccessTime, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(BengaliFormatters.formatTime(timestamp))
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cid = selectedCustomerId
                    val parsed = BengaliFormatters.parseAmountInput(amountText)
                    when {
                        cid == null -> errorMessage = "প্রথমে একজন গ্রাহক নির্বাচন করুন।"
                        parsed == null || parsed <= 0.0 -> errorMessage = "সঠিক টাকার পরিমাণ দিন (শূন্যের বেশি)।"
                        else -> onConfirm(cid, type, amountText, description, timestamp)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (type == TransactionType.GIVEN) tallyColors.payable else tallyColors.receivable
                ),
                modifier = Modifier.testTag("save_transaction_button")
            ) {
                Text(if (existingTransaction == null) "সংরক্ষণ করুন" else "সংশোধন করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        }
    )

    if (showDatePicker) {
        val localCal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                localCal.get(Calendar.YEAR),
                localCal.get(Calendar.MONTH),
                localCal.get(Calendar.DAY_OF_MONTH)
            )
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = utcCal.timeInMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedUtcMillis ->
                            val pickedUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = selectedUtcMillis
                            }
                            val updatedLocal = Calendar.getInstance().apply {
                                timeInMillis = timestamp
                                set(
                                    pickedUtc.get(Calendar.YEAR),
                                    pickedUtc.get(Calendar.MONTH),
                                    pickedUtc.get(Calendar.DAY_OF_MONTH)
                                )
                            }
                            timestamp = updatedLocal.timeInMillis
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("ঠিক আছে")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("বাতিল")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val timePickerState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("সময় নির্বাচন করুন") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val updated = Calendar.getInstance().apply {
                            timeInMillis = timestamp
                            set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                            set(Calendar.MINUTE, timePickerState.minute)
                        }
                        timestamp = updated.timeInMillis
                        showTimePicker = false
                    }
                ) {
                    Text("ঠিক আছে")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("বাতিল")
                }
            }
        )
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    confirmText: String = "মুছে ফেলুন",
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(text = message, style = MaterialTheme.typography.bodyMedium)
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        }
    )
}
