package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.CustomerSummary
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.ui.HistoryFilter
import com.example.ui.ReportTab
import com.example.ui.TallyUiState
import com.example.ui.TallyViewModel
import com.example.ui.components.BalanceBadge
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.CustomerAvatar
import com.example.ui.components.EmptyKhataBanner
import com.example.ui.components.TransactionFormDialog
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.LocalTallyColors
import com.example.util.BengaliFormatters
import com.example.util.PdfReportData
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    uiState: TallyUiState,
    viewModel: TallyViewModel,
    onOpenCustomerLedger: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tallyColors = LocalTallyColors.current

    var selectedTab by remember { mutableStateOf(ReportTab.DAILY) }
    var selectedDayMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }

    val (defaultYear, defaultMonth) = remember { viewModel.getMonthCalendarDefaults() }
    var selectedYear by remember { mutableIntStateOf(defaultYear) }
    var selectedMonth by remember { mutableIntStateOf(defaultMonth) }

    var historyFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    var historyQuery by remember { mutableStateOf("") }

    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var deletingTx by remember { mutableStateOf<TransactionEntity?>(null) }

    var pendingPdfData by remember { mutableStateOf<PdfReportData?>(null) }
    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val data = pendingPdfData
        if (uri != null && data != null) {
            viewModel.exportPdfToUri(context, uri, data)
        }
        pendingPdfData = null
    }

    fun currentReportPdf(): PdfReportData {
        return when (selectedTab) {
            ReportTab.DAILY -> viewModel.buildDailyReportPdf(selectedDayMillis)
            ReportTab.MONTHLY -> viewModel.buildMonthlyReportPdf(selectedYear, selectedMonth)
            ReportTab.SUMMARY, ReportTab.HISTORY -> viewModel.buildReceivablePayableReportPdf()
        }
    }

    fun currentPdfPrefix(): String {
        return when (selectedTab) {
            ReportTab.DAILY -> "daily_report"
            ReportTab.MONTHLY -> "monthly_report"
            ReportTab.SUMMARY -> "payable_receivable_report"
            ReportTab.HISTORY -> "tally_history_report"
        }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "হিসাব ও রিপোর্ট",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    ReportTab.entries.forEach { tab ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("report_tab_${tab.name}")
                        )
                    }
                }

                // PDF Print / Save / Share Action Strip
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            viewModel.printPdf(context, currentPdfPrefix(), currentReportPdf())
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("report_print_pdf_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("প্রিন্ট", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = {
                            pendingPdfData = currentReportPdf()
                            savePdfLauncher.launch(BengaliFormatters.formatPdfFileName(currentPdfPrefix()))
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("report_save_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("PDF সেভ", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.sharePdf(
                                context,
                                BengaliFormatters.formatPdfFileName(currentPdfPrefix()),
                                currentReportPdf()
                            )
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("report_share_pdf_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("শেয়ার", maxLines = 1)
                    }
                }
            }

            when (selectedTab) {
                ReportTab.DAILY -> {
                    val (start, end) = BengaliFormatters.dayRange(selectedDayMillis)
                    val dayTxs = uiState.allTransactions.filter { it.transaction.timestamp in start..end }
                    val given = dayTxs.filter { it.transaction.type == TransactionType.GIVEN }.sumOf { it.transaction.amount }
                    val received = dayTxs.filter { it.transaction.type == TransactionType.RECEIVED }.sumOf { it.transaction.amount }

                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        IconButton(
                                            onClick = {
                                                selectedDayMillis = Calendar.getInstance().apply {
                                                    timeInMillis = selectedDayMillis
                                                    add(Calendar.DAY_OF_MONTH, -1)
                                                }.timeInMillis
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "আগের দিন")
                                        }
                                        TextButton(
                                            onClick = { showDatePicker = true },
                                            modifier = Modifier.testTag("daily_pick_date_button")
                                        ) {
                                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = BengaliFormatters.formatDateWithWeekday(selectedDayMillis),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                selectedDayMillis = Calendar.getInstance().apply {
                                                    timeInMillis = selectedDayMillis
                                                    add(Calendar.DAY_OF_MONTH, 1)
                                                }.timeInMillis
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "পরের দিন")
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        ReportStatTile(
                                            label = "মোট দেওয়া",
                                            value = BengaliFormatters.formatTakaPlain(given),
                                            color = tallyColors.payable,
                                            modifier = Modifier.weight(1f)
                                        )
                                        ReportStatTile(
                                            label = "মোট জমা",
                                            value = BengaliFormatters.formatTakaPlain(received),
                                            color = tallyColors.receivable,
                                            modifier = Modifier.weight(1f)
                                        )
                                        ReportStatTile(
                                            label = "লেনদেন",
                                            value = "${BengaliFormatters.toBengaliNumber(dayTxs.size)} টি",
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        if (dayTxs.isEmpty()) {
                            item {
                                EmptyKhataBanner(
                                    title = "এই দিনে কোনো লেনদেন নেই",
                                    subtitle = "অন্য তারিখ নির্বাচন করে দৈনিক হিসাব দেখতে পারেন।",
                                    showIllustration = false
                                )
                            }
                        } else {
                            items(dayTxs, key = { it.transaction.id }) { item ->
                                TransactionRowCard(
                                    transaction = item.transaction,
                                    customerName = item.customerName,
                                    onClick = { onOpenCustomerLedger(item.transaction.customerId) },
                                    onEdit = { editingTx = item.transaction },
                                    onDelete = { deletingTx = item.transaction }
                                )
                            }
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }

                ReportTab.MONTHLY -> {
                    val (start, end) = BengaliFormatters.monthRange(selectedYear, selectedMonth)
                    val monthTxs = uiState.allTransactions.filter { it.transaction.timestamp in start..end }
                    val given = monthTxs.filter { it.transaction.type == TransactionType.GIVEN }.sumOf { it.transaction.amount }
                    val received = monthTxs.filter { it.transaction.type == TransactionType.RECEIVED }.sumOf { it.transaction.amount }

                    // Build daily totals for mini bar chart
                    val dailyBuckets = remember(monthTxs, selectedYear, selectedMonth) {
                        val cal = Calendar.getInstance().apply {
                            clear()
                            set(Calendar.YEAR, selectedYear)
                            set(Calendar.MONTH, selectedMonth)
                            set(Calendar.DAY_OF_MONTH, 1)
                        }
                        val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                        val arr = Array(maxDays) { 0.0 to 0.0 }
                        monthTxs.forEach { tx ->
                            val c = Calendar.getInstance().apply { timeInMillis = tx.transaction.timestamp }
                            val dayIdx = (c.get(Calendar.DAY_OF_MONTH) - 1).coerceIn(0, maxDays - 1)
                            val prev = arr[dayIdx]
                            arr[dayIdx] = if (tx.transaction.type == TransactionType.GIVEN) {
                                (prev.first + tx.transaction.amount) to prev.second
                            } else {
                                prev.first to (prev.second + tx.transaction.amount)
                            }
                        }
                        arr.toList()
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        IconButton(
                                            onClick = {
                                                if (selectedMonth == 0) {
                                                    selectedMonth = 11
                                                    selectedYear--
                                                } else {
                                                    selectedMonth--
                                                }
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "আগের মাস")
                                        }
                                        Text(
                                            text = BengaliFormatters.formatMonthYear(selectedYear, selectedMonth),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        IconButton(
                                            onClick = {
                                                if (selectedMonth == 11) {
                                                    selectedMonth = 0
                                                    selectedYear++
                                                } else {
                                                    selectedMonth++
                                                }
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "পরের মাস")
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        ReportStatTile(
                                            label = "মাসের দেওয়া",
                                            value = BengaliFormatters.formatTakaPlain(given),
                                            color = tallyColors.payable,
                                            modifier = Modifier.weight(1f)
                                        )
                                        ReportStatTile(
                                            label = "মাসের জমা",
                                            value = BengaliFormatters.formatTakaPlain(received),
                                            color = tallyColors.receivable,
                                            modifier = Modifier.weight(1f)
                                        )
                                        ReportStatTile(
                                            label = "মোট এন্ট্রি",
                                            value = "${BengaliFormatters.toBengaliNumber(monthTxs.size)} টি",
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    // Native Compose Canvas Daily Bar Chart
                                    val maxVal = dailyBuckets.maxOfOrNull { maxOf(it.first, it.second) } ?: 0.0
                                    if (maxVal > 0.0) {
                                        Text(
                                            text = "দৈনিক দেওয়া (লাল) ও জমা (সবুজ) গ্রাফ",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        val givenColor = tallyColors.payable
                                        val receivedColor = tallyColors.receivable
                                        Canvas(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(110.dp)
                                        ) {
                                            val count = dailyBuckets.size.coerceAtLeast(1)
                                            val slotW = size.width / count
                                            val barW = (slotW * 0.36f).coerceAtLeast(2f)
                                            dailyBuckets.forEachIndexed { idx, (g, r) ->
                                                val baseX = idx * slotW + slotW * 0.14f
                                                val gH = ((g / maxVal) * size.height).toFloat()
                                                val rH = ((r / maxVal) * size.height).toFloat()
                                                if (gH > 0f) {
                                                    drawRoundRect(
                                                        color = givenColor,
                                                        topLeft = Offset(baseX, size.height - gH),
                                                        size = Size(barW, gH),
                                                        cornerRadius = CornerRadius(3f, 3f)
                                                    )
                                                }
                                                if (rH > 0f) {
                                                    drawRoundRect(
                                                        color = receivedColor,
                                                        topLeft = Offset(baseX + barW + 1f, size.height - rH),
                                                        size = Size(barW, rH),
                                                        cornerRadius = CornerRadius(3f, 3f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (monthTxs.isEmpty()) {
                            item {
                                EmptyKhataBanner(
                                    title = "এই মাসে কোনো লেনদেন নেই",
                                    subtitle = "অন্য মাস নির্বাচন করে মাসিক রিপোর্ট দেখুন।",
                                    showIllustration = false
                                )
                            }
                        } else {
                            items(monthTxs, key = { it.transaction.id }) { item ->
                                TransactionRowCard(
                                    transaction = item.transaction,
                                    customerName = item.customerName,
                                    onClick = { onOpenCustomerLedger(item.transaction.customerId) },
                                    onEdit = { editingTx = item.transaction },
                                    onDelete = { deletingTx = item.transaction }
                                )
                            }
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }

                ReportTab.SUMMARY -> {
                    val receivables = uiState.customerSummaries.filter { it.netBalance > 0.005 }
                        .sortedByDescending { it.netBalance }
                    val payables = uiState.customerSummaries.filter { it.netBalance < -0.005 }
                        .sortedBy { it.netBalance }

                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp)
                                ) {
                                    ReportStatTile(
                                        label = "সর্বমোট পাওনা (${BengaliFormatters.toBengaliNumber(receivables.size)} জন)",
                                        value = BengaliFormatters.formatTakaPlain(uiState.metrics.totalReceivable),
                                        color = tallyColors.receivable,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ReportStatTile(
                                        label = "সর্বমোট দেনা (${BengaliFormatters.toBengaliNumber(payables.size)} জন)",
                                        value = BengaliFormatters.formatTakaPlain(uiState.metrics.totalPayable),
                                        color = tallyColors.payable,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        if (receivables.isNotEmpty()) {
                            item {
                                Text(
                                    text = "পাওনা তালিকা (পাবেন)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = tallyColors.receivable
                                )
                            }
                            items(receivables, key = { "rec_${it.customer.id}" }) { summary ->
                                SummaryCustomerRow(summary = summary, onClick = { onOpenCustomerLedger(summary.customer.id) })
                            }
                        }

                        if (payables.isNotEmpty()) {
                            item {
                                Text(
                                    text = "দেনা তালিকা (দিবেন)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = tallyColors.payable
                                )
                            }
                            items(payables, key = { "pay_${it.customer.id}" }) { summary ->
                                SummaryCustomerRow(summary = summary, onClick = { onOpenCustomerLedger(summary.customer.id) })
                            }
                        }

                        if (receivables.isEmpty() && payables.isEmpty()) {
                            item {
                                EmptyKhataBanner(
                                    title = "কোনো বকেয়া পাওনা বা দেনা নেই",
                                    subtitle = "সকল গ্রাহকের হিসাব বর্তমানে সমান অবস্থায় রয়েছে।",
                                    showIllustration = false
                                )
                            }
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }

                ReportTab.HISTORY -> {
                    val filteredHistory = uiState.allTransactions.filter { item ->
                        val matchesType = when (historyFilter) {
                            HistoryFilter.ALL -> true
                            HistoryFilter.GIVEN -> item.transaction.type == TransactionType.GIVEN
                            HistoryFilter.RECEIVED -> item.transaction.type == TransactionType.RECEIVED
                        }
                        val q = historyQuery.trim()
                        val matchesQuery = q.isEmpty() ||
                            item.customerName.contains(q, ignoreCase = true) ||
                            item.transaction.description.contains(q, ignoreCase = true)
                        matchesType && matchesQuery
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = historyQuery,
                                    onValueChange = { historyQuery = it },
                                    placeholder = { Text("গ্রাহক বা বিবরণ দিয়ে খুঁজুন...") },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    trailingIcon = {
                                        if (historyQuery.isNotEmpty()) {
                                            IconButton(
                                                onClick = { historyQuery = "" },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(Icons.Default.Clear, contentDescription = "মুছুন")
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    HistoryFilter.entries.forEach { f ->
                                        FilterChip(
                                            selected = historyFilter == f,
                                            onClick = { historyFilter = f },
                                            label = { Text(f.label) }
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredHistory.isEmpty()) {
                            item {
                                EmptyKhataBanner(
                                    title = "কোনো লেনদেনের ইতিহাস নেই",
                                    subtitle = "লেনদেন যুক্ত হলে এখানে সম্পূর্ণ ইতিহাস দেখা যাবে।",
                                    showIllustration = false
                                )
                            }
                        } else {
                            items(filteredHistory, key = { it.transaction.id }) { item ->
                                TransactionRowCard(
                                    transaction = item.transaction,
                                    customerName = item.customerName,
                                    onClick = { onOpenCustomerLedger(item.transaction.customerId) },
                                    onEdit = { editingTx = item.transaction },
                                    onDelete = { deletingTx = item.transaction }
                                )
                            }
                        }
                        item { Spacer(modifier = Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val localCal = Calendar.getInstance().apply { timeInMillis = selectedDayMillis }
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(localCal.get(Calendar.YEAR), localCal.get(Calendar.MONTH), localCal.get(Calendar.DAY_OF_MONTH))
        }
        val state = rememberDatePickerState(initialSelectedDateMillis = utcCal.timeInMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { utc ->
                            val picked = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utc }
                            val local = Calendar.getInstance().apply {
                                set(picked.get(Calendar.YEAR), picked.get(Calendar.MONTH), picked.get(Calendar.DAY_OF_MONTH))
                            }
                            selectedDayMillis = local.timeInMillis
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("ঠিক আছে")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("বাতিল") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    editingTx?.let { tx ->
        val customerName = uiState.customerSummaries
            .firstOrNull { it.customer.id == tx.customerId }?.customer?.name ?: "গ্রাহক"
        TransactionFormDialog(
            fixedCustomerId = tx.customerId,
            fixedCustomerName = customerName,
            existingTransaction = tx,
            onDismiss = { editingTx = null },
            onConfirm = { _, type, amountRaw, desc, ts ->
                viewModel.updateTransaction(tx, type, amountRaw, desc, ts)
                editingTx = null
            }
        )
    }

    deletingTx?.let { tx ->
        ConfirmDeleteDialog(
            title = "লেনদেন মুছে ফেলবেন?",
            message = "এই ${BengaliFormatters.formatTakaPlain(tx.amount)} টাকার লেনদেনটি মুছে ফেলবেন?",
            onDismiss = { deletingTx = null },
            onConfirm = {
                viewModel.deleteTransaction(tx.id)
                deletingTx = null
            }
        )
    }
}

@Composable
private fun ReportStatTile(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun SummaryCustomerRow(
    summary: CustomerSummary,
    onClick: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            CustomerAvatar(name = summary.customer.name, size = 40.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.customer.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (summary.customer.phone.isNotBlank()) {
                    Text(
                        text = BengaliFormatters.toBengaliDigits(summary.customer.phone),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            BalanceBadge(netBalance = summary.netBalance)
        }
    }
}
