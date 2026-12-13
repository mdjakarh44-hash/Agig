package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.CustomerEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.ui.TallyViewModel
import com.example.ui.components.BalanceBadge
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.CustomerAvatar
import com.example.ui.components.CustomerFormDialog
import com.example.ui.components.EmptyKhataBanner
import com.example.ui.components.TransactionFormDialog
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.LocalTallyColors
import com.example.util.BengaliFormatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerLedgerScreen(
    customerId: Long,
    viewModel: TallyViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tallyColors = LocalTallyColors.current
    val summary by viewModel.observeCustomerSummary(customerId).collectAsStateWithLifecycle(initialValue = null)
    val entries by viewModel.observeCustomerLedger(customerId).collectAsStateWithLifecycle(initialValue = emptyList())

    var txDialogType by remember { mutableStateOf<TransactionType?>(null) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var deletingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var showDeleteCustomerDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val currentSummary = summary ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val pdfData = viewModel.buildCustomerLedgerPdf(currentSummary, entries)
            viewModel.exportPdfToUri(context, uri, pdfData)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = summary?.customer?.name ?: "গ্রাহকের খাতা",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ledger_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "ফিরে যান")
                    }
                },
                actions = {
                    val phone = summary?.customer?.phone.orEmpty()
                    if (phone.isNotBlank()) {
                        IconButton(
                            onClick = {
                                val dialUri = Uri.parse("tel:$phone")
                                context.startActivity(Intent(Intent.ACTION_DIAL, dialUri))
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("ledger_call_button")
                        ) {
                            Icon(Icons.Default.Call, contentDescription = "কল করুন")
                        }
                    }

                    Box {
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("ledger_more_menu")
                        ) {
                            Icon(Icons.Default.MoreVert, contentDescription = "আরও অপশন")
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("প্রিন্ট করুন") },
                                leadingIcon = { Icon(Icons.Default.Print, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    summary?.let { s ->
                                        viewModel.printPdf(
                                            context,
                                            "ledger_${s.customer.id}",
                                            viewModel.buildCustomerLedgerPdf(s, entries)
                                        )
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("PDF সেভ করুন") },
                                leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    savePdfLauncher.launch(BengaliFormatters.formatPdfFileName("khata_${customerId}"))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("PDF শেয়ার করুন") },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    summary?.let { s ->
                                        viewModel.sharePdf(
                                            context,
                                            BengaliFormatters.formatPdfFileName("khata_${s.customer.id}"),
                                            viewModel.buildCustomerLedgerPdf(s, entries)
                                        )
                                    }
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("গ্রাহক সম্পাদনা") },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    editingCustomer = summary?.customer
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("গ্রাহক মুছে ফেলুন") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    showDeleteCustomerDialog = true
                                }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (summary != null) {
                Surface(
                    tonalElevation = 3.dp,
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.widthIn(max = 720.dp)
                        ) {
                            Button(
                                onClick = { txDialogType = TransactionType.GIVEN },
                                colors = ButtonDefaults.buttonColors(containerColor = tallyColors.payable),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("ledger_give_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.CallMade, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("টাকা দিলাম")
                            }
                            Button(
                                onClick = { txDialogType = TransactionType.RECEIVED },
                                colors = ButtonDefaults.buttonColors(containerColor = tallyColors.receivable),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("ledger_receive_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.CallReceived, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("টাকা জমা")
                            }
                        }
                    }
                }
            }
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        val currentSummary = summary
        if (currentSummary == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Text("গ্রাহকের তথ্য লোড হচ্ছে...")
            }
        } else {
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 960.dp)
                ) {
                    // Customer Summary Card
                    item {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    CustomerAvatar(name = currentSummary.customer.name, size = 50.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = currentSummary.customer.name,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (currentSummary.customer.phone.isNotBlank()) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.Phone,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = BengaliFormatters.toBengaliDigits(currentSummary.customer.phone),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (currentSummary.customer.address.isNotBlank()) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.LocationOn,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = currentSummary.customer.address,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    BalanceBadge(netBalance = currentSummary.netBalance)
                                }

                                HorizontalDivider()

                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column {
                                        Text(
                                            text = "মোট দেওয়া (বাকি)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = BengaliFormatters.formatTakaPlain(currentSummary.totalGiven),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = tallyColors.payable
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "মোট জমা (আদায়)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = BengaliFormatters.formatTakaPlain(currentSummary.totalReceived),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = tallyColors.receivable
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "লেনদেনের বিবরণী (${BengaliFormatters.toBengaliNumber(entries.size)} টি)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (entries.isEmpty()) {
                        item {
                            EmptyKhataBanner(
                                title = "এই গ্রাহকের কোনো লেনদেন নেই",
                                subtitle = "নিচের 'টাকা দিলাম' অথবা 'টাকা জমা' বাটন ব্যবহার করে হিসাব শুরু করুন।",
                                showIllustration = false
                            )
                        }
                    } else {
                        items(
                            items = entries,
                            key = { it.transaction.id }
                        ) { entry ->
                            TransactionRowCard(
                                transaction = entry.transaction,
                                runningBalanceAfter = entry.runningBalanceAfter,
                                onEdit = { editingTx = entry.transaction },
                                onDelete = { deletingTx = entry.transaction }
                            )
                        }
                    }

                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }
        }
    }

    txDialogType?.let { initialType ->
        summary?.let { s ->
            TransactionFormDialog(
                fixedCustomerId = s.customer.id,
                fixedCustomerName = s.customer.name,
                initialType = initialType,
                onDismiss = { txDialogType = null },
                onConfirm = { cid, type, amountRaw, desc, ts ->
                    viewModel.addTransaction(cid, type, amountRaw, desc, ts)
                    txDialogType = null
                }
            )
        }
    }

    editingTx?.let { tx ->
        summary?.let { s ->
            TransactionFormDialog(
                fixedCustomerId = s.customer.id,
                fixedCustomerName = s.customer.name,
                existingTransaction = tx,
                onDismiss = { editingTx = null },
                onConfirm = { _, type, amountRaw, desc, ts ->
                    viewModel.updateTransaction(tx, type, amountRaw, desc, ts)
                    editingTx = null
                }
            )
        }
    }

    deletingTx?.let { tx ->
        ConfirmDeleteDialog(
            title = "লেনদেন মুছে ফেলবেন?",
            message = "এই ${BengaliFormatters.formatTakaPlain(tx.amount)} টাকার লেনদেনটি স্থায়ীভাবে মুছে যাবে।",
            onDismiss = { deletingTx = null },
            onConfirm = {
                viewModel.deleteTransaction(tx.id)
                deletingTx = null
            }
        )
    }

    editingCustomer?.let { customer ->
        CustomerFormDialog(
            initialCustomer = customer,
            onDismiss = { editingCustomer = null },
            onConfirm = { name, phone, address ->
                viewModel.updateCustomer(customer, name, phone, address)
                editingCustomer = null
            }
        )
    }

    if (showDeleteCustomerDialog && summary != null) {
        ConfirmDeleteDialog(
            title = "গ্রাহক মুছে ফেলবেন?",
            message = "'${summary!!.customer.name}' এবং তাঁর সকল লেনদেন মুছে যাবে। আপনি কি নিশ্চিত?",
            onDismiss = { showDeleteCustomerDialog = false },
            onConfirm = {
                val c = summary!!.customer
                showDeleteCustomerDialog = false
                viewModel.deleteCustomer(c.id, c.name)
                onBack()
            }
        )
    }
}
