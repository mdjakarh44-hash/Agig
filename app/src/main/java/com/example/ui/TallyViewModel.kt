package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerSummary
import com.example.data.local.TallyDatabase
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.local.TransactionWithCustomer
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.BusinessSettings
import com.example.data.preferences.PinSecuritySettings
import com.example.data.preferences.ThemeMode
import com.example.data.repository.TallyRepository
import com.example.util.BackupManager
import com.example.util.BengaliFormatters
import com.example.util.ParsedBackup
import com.example.util.PdfReportData
import com.example.util.PdfReportGenerator
import com.example.util.PdfRowItem
import com.example.util.PdfSummaryBox
import com.example.util.PinSecurityHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

enum class CustomerFilter(val label: String) {
    ALL("সবাই"),
    RECEIVABLE("পাওনা আছে"),
    PAYABLE("দেনা আছে"),
    SETTLED("হিসাব সমান")
}

enum class ReportTab(val label: String) {
    DAILY("দৈনিক হিসাব"),
    MONTHLY("মাসিক হিসাব"),
    SUMMARY("পাওনা ও দেনা"),
    HISTORY("লেনদেন ইতিহাস")
}

enum class HistoryFilter(val label: String) {
    ALL("সব"),
    GIVEN("দেওয়া"),
    RECEIVED("জমা")
}

data class DashboardMetrics(
    val totalCustomers: Int = 0,
    val totalReceivable: Double = 0.0,
    val totalPayable: Double = 0.0,
    val todayTotalTransactions: Double = 0.0,
    val todayGiven: Double = 0.0,
    val todayReceived: Double = 0.0,
    val todayCount: Int = 0
)

data class TallyUiState(
    val customerSummaries: List<CustomerSummary> = emptyList(),
    val filteredCustomers: List<CustomerSummary> = emptyList(),
    val allTransactions: List<TransactionWithCustomer> = emptyList(),
    val recentTransactions: List<TransactionWithCustomer> = emptyList(),
    val metrics: DashboardMetrics = DashboardMetrics(),
    val settings: BusinessSettings = BusinessSettings(),
    val searchQuery: String = "",
    val customerFilter: CustomerFilter = CustomerFilter.ALL,
    val isLoading: Boolean = true
)

data class LedgerEntryUi(
    val transaction: TransactionEntity,
    val runningBalanceAfter: Double
)

data class PinGateState(
    val isLoaded: Boolean = false,
    val isPinEnabled: Boolean = false,
    val needsInitialSetup: Boolean = false,
    val isUnlocked: Boolean = false,
    val lockOnBackground: Boolean = true,
    val failedAttempts: Int = 0,
    val lockoutUntilMillis: Long = 0L
)

sealed interface PinVerifyResult {
    data object Success : PinVerifyResult
    data class Invalid(val remainingBeforeCooldown: Int) : PinVerifyResult
    data class LockedOut(val remainingSeconds: Long) : PinVerifyResult
}

class TallyViewModel(application: Application) : AndroidViewModel(application) {

    private val database = TallyDatabase.getInstance(application)
    private val repository = TallyRepository(database.tallyDao())
    private val preferences = AppPreferences(application)

    private val searchQueryFlow = MutableStateFlow("")
    private val customerFilterFlow = MutableStateFlow(CustomerFilter.ALL)
    private val isSessionUnlocked = MutableStateFlow(false)

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _pendingRestore = MutableStateFlow<ParsedBackup?>(null)
    val pendingRestore: StateFlow<ParsedBackup?> = _pendingRestore.asStateFlow()

    val pinSecuritySettings: StateFlow<PinSecuritySettings> = preferences.pinSecurityFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = PinSecuritySettings()
        )

    val pinGateState: StateFlow<PinGateState> = combine(
        preferences.pinSecurityFlow,
        isSessionUnlocked
    ) { sec, unlocked ->
        val needsSetup = !sec.hasCompletedPinPrompt && !sec.isPinEnabled
        val effectivelyUnlocked = when {
            needsSetup -> false
            !sec.isPinEnabled -> true
            else -> unlocked
        }
        PinGateState(
            isLoaded = true,
            isPinEnabled = sec.isPinEnabled,
            needsInitialSetup = needsSetup,
            isUnlocked = effectivelyUnlocked,
            lockOnBackground = sec.lockOnBackground,
            failedAttempts = sec.failedAttempts,
            lockoutUntilMillis = sec.lockoutUntilMillis
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = PinGateState(isLoaded = false)
    )

    val uiState: StateFlow<TallyUiState> = combine(
        repository.customerSummaries,
        repository.allTransactions,
        preferences.settingsFlow,
        searchQueryFlow,
        customerFilterFlow
    ) { customers, transactions, settings, query, filter ->
        val totalReceivable = customers.filter { it.netBalance > 0.005 }.sumOf { it.netBalance }
        val totalPayable = customers.filter { it.netBalance < -0.005 }.sumOf { -it.netBalance }

        val (todayStart, todayEnd) = BengaliFormatters.dayRange(System.currentTimeMillis())
        val todayTxs = transactions.filter { it.transaction.timestamp in todayStart..todayEnd }
        val todayGiven = todayTxs.filter { it.transaction.type == TransactionType.GIVEN }
            .sumOf { it.transaction.amount }
        val todayReceived = todayTxs.filter { it.transaction.type == TransactionType.RECEIVED }
            .sumOf { it.transaction.amount }

        val trimmedQuery = query.trim()
        val filtered = customers.filter { summary ->
            val matchesQuery = trimmedQuery.isEmpty() ||
                summary.customer.name.contains(trimmedQuery, ignoreCase = true) ||
                summary.customer.phone.contains(trimmedQuery, ignoreCase = true) ||
                summary.customer.address.contains(trimmedQuery, ignoreCase = true)

            val matchesFilter = when (filter) {
                CustomerFilter.ALL -> true
                CustomerFilter.RECEIVABLE -> summary.netBalance > 0.005
                CustomerFilter.PAYABLE -> summary.netBalance < -0.005
                CustomerFilter.SETTLED -> summary.netBalance in -0.005..0.005
            }
            matchesQuery && matchesFilter
        }

        TallyUiState(
            customerSummaries = customers,
            filteredCustomers = filtered,
            allTransactions = transactions,
            recentTransactions = transactions.take(8),
            metrics = DashboardMetrics(
                totalCustomers = customers.size,
                totalReceivable = totalReceivable,
                totalPayable = totalPayable,
                todayTotalTransactions = todayGiven + todayReceived,
                todayGiven = todayGiven,
                todayReceived = todayReceived,
                todayCount = todayTxs.size
            ),
            settings = settings,
            searchQuery = query,
            customerFilter = filter,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TallyUiState()
    )

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun updateCustomerFilter(filter: CustomerFilter) {
        customerFilterFlow.value = filter
    }

    fun observeCustomerSummary(customerId: Long): Flow<CustomerSummary?> =
        repository.observeCustomerSummary(customerId)

    fun observeCustomerLedger(customerId: Long): Flow<List<LedgerEntryUi>> =
        combine(repository.observeCustomerTransactions(customerId), MutableStateFlow(Unit)) { txs, _ ->
            var balance = 0.0
            val chronological = txs.map { tx ->
                balance += if (tx.type == TransactionType.GIVEN) tx.amount else -tx.amount
                LedgerEntryUi(transaction = tx, runningBalanceAfter = balance)
            }
            chronological.reversed()
        }

    fun addCustomer(
        name: String,
        phone: String,
        address: String,
        onCreated: ((Long) -> Unit)? = null
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            emitMessage("অনুগ্রহ করে গ্রাহকের নাম লিখুন।")
            return
        }
        if (!BengaliFormatters.isValidPhone(phone)) {
            emitMessage("সঠিক মোবাইল নম্বর দিন (৬ থেকে ১৫ সংখ্যা)।")
            return
        }
        viewModelScope.launch {
            val newId = repository.addCustomer(cleanName, phone, address)
            emitMessage("নতুন গ্রাহক '$cleanName' যুক্ত হয়েছে।")
            onCreated?.invoke(newId)
        }
    }

    fun updateCustomer(customer: CustomerEntity, name: String, phone: String, address: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            emitMessage("গ্রাহকের নাম খালি রাখা যাবে না।")
            return
        }
        if (!BengaliFormatters.isValidPhone(phone)) {
            emitMessage("সঠিক মোবাইল নম্বর দিন (৬ থেকে ১৫ সংখ্যা)।")
            return
        }
        viewModelScope.launch {
            repository.updateCustomer(customer, cleanName, phone, address)
            emitMessage("গ্রাহকের তথ্য আপডেট করা হয়েছে।")
        }
    }

    fun deleteCustomer(customerId: Long, customerName: String) {
        viewModelScope.launch {
            repository.deleteCustomer(customerId)
            emitMessage("'$customerName' এবং তাঁর হিসাব মুছে ফেলা হয়েছে।")
        }
    }

    fun addTransaction(
        customerId: Long,
        type: TransactionType,
        amountRaw: String,
        description: String,
        timestamp: Long
    ) {
        val amount = BengaliFormatters.parseAmountInput(amountRaw)
        if (amount == null || amount <= 0.0) {
            emitMessage("সঠিক টাকার পরিমাণ লিখুন (শূন্যের বেশি)।")
            return
        }
        viewModelScope.launch {
            repository.addTransaction(customerId, type, amount, description, timestamp)
            val label = if (type == TransactionType.GIVEN) "টাকা দেওয়া" else "টাকা জমা"
            emitMessage("$label (${BengaliFormatters.formatTakaPlain(amount)}) সংরক্ষণ হয়েছে।")
        }
    }

    fun updateTransaction(
        existing: TransactionEntity,
        type: TransactionType,
        amountRaw: String,
        description: String,
        timestamp: Long
    ) {
        val amount = BengaliFormatters.parseAmountInput(amountRaw)
        if (amount == null || amount <= 0.0) {
            emitMessage("সঠিক টাকার পরিমাণ লিখুন (শূন্যের বেশি)।")
            return
        }
        viewModelScope.launch {
            repository.updateTransaction(existing, type, amount, description, timestamp)
            emitMessage("লেনদেনটি সংশোধন করা হয়েছে।")
        }
    }

    fun deleteTransaction(transactionId: Long) {
        viewModelScope.launch {
            repository.deleteTransaction(transactionId)
            emitMessage("লেনদেনটি মুছে ফেলা হয়েছে।")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun updateBusinessProfile(
        shopName: String,
        ownerName: String,
        shopPhone: String,
        shopAddress: String
    ) {
        if (!BengaliFormatters.isValidPhone(shopPhone)) {
            emitMessage("দোকানের মোবাইল নম্বরটি সঠিক নয়।")
            return
        }
        viewModelScope.launch {
            preferences.updateBusinessProfile(shopName, ownerName, shopPhone, shopAddress)
            emitMessage("প্রতিষ্ঠানের তথ্য সংরক্ষণ করা হয়েছে।")
        }
    }

    fun exportBackupToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val customers = repository.getAllCustomersOnce()
                    val transactions = repository.getAllTransactionsOnce()
                    val json = BackupManager.serializeToJson(
                        settings = uiState.value.settings,
                        customers = customers,
                        transactions = transactions
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("ব্যাকআপ ফাইল তৈরি করা যায়নি।")
                }
            }
            if (result.isSuccess) {
                preferences.setLastBackupAt(System.currentTimeMillis())
                emitMessage("সম্পূর্ণ ডেটা ব্যাকআপ সফলভাবে সংরক্ষিত হয়েছে।")
            } else {
                emitMessage("ব্যাকআপ ব্যর্থ হয়েছে: ${result.exceptionOrNull()?.localizedMessage ?: "অজানা ত্রুটি"}")
            }
        }
    }

    fun readBackupFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: throw IllegalStateException("ফাইলটি পড়া যায়নি।")
                    BackupManager.parseFromJson(text).getOrThrow()
                }
            }
            if (parsed.isSuccess) {
                _pendingRestore.value = parsed.getOrNull()
            } else {
                emitMessage(parsed.exceptionOrNull()?.localizedMessage ?: "সঠিক ব্যাকআপ ফাইল নির্বাচন করুন।")
            }
        }
    }

    fun dismissPendingRestore() {
        _pendingRestore.value = null
    }

    fun confirmRestore(replaceExisting: Boolean) {
        val backup = _pendingRestore.value ?: return
        _pendingRestore.value = null
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                if (replaceExisting) {
                    repository.replaceAllData(backup.customers, backup.transactions)
                } else {
                    repository.mergeBackupData(backup.customers, backup.transactions)
                }
            }
            if (replaceExisting && !backup.shopName.isNullOrBlank()) {
                preferences.updateBusinessProfile(
                    shopName = backup.shopName,
                    ownerName = backup.ownerName ?: "",
                    shopPhone = backup.shopPhone ?: "",
                    shopAddress = backup.shopAddress ?: ""
                )
            }
            val msg = if (replaceExisting) {
                "ব্যাকআপ থেকে সব ডেটা পুনরুদ্ধার (Replace) সম্পন্ন হয়েছে।"
            } else {
                "ব্যাকআপ থেকে নতুন ডেটা যুক্ত (Merge) সম্পন্ন হয়েছে।"
            }
            emitMessage(msg)
        }
    }

    fun buildDailyReportPdf(dayMillis: Long): PdfReportData {
        val state = uiState.value
        val (start, end) = BengaliFormatters.dayRange(dayMillis)
        val txs = state.allTransactions.filter { it.transaction.timestamp in start..end }
        val given = txs.filter { it.transaction.type == TransactionType.GIVEN }.sumOf { it.transaction.amount }
        val received = txs.filter { it.transaction.type == TransactionType.RECEIVED }.sumOf { it.transaction.amount }

        return PdfReportData(
            title = "দৈনিক লেনদেন রিপোর্ট",
            subtitle = "তারিখ: ${BengaliFormatters.formatDateWithWeekday(dayMillis)}",
            generatedInfo = "তৈরির সময়: ${BengaliFormatters.formatDateTime(System.currentTimeMillis())}",
            businessSettings = state.settings,
            summaryBoxes = listOf(
                PdfSummaryBox("মোট দেওয়া (বাকি)", BengaliFormatters.formatTakaPlain(given), AndroidColor.parseColor("#C6362B")),
                PdfSummaryBox("মোট জমা (আদায়)", BengaliFormatters.formatTakaPlain(received), AndroidColor.parseColor("#0A6E4E")),
                PdfSummaryBox("মোট লেনদেন", "${BengaliFormatters.toBengaliNumber(txs.size)} টি", AndroidColor.parseColor("#0A5C45"))
            ),
            headers = listOf("সময়", "গ্রাহক", "বিবরণ", "পরিমাণ"),
            rows = txs.map { item ->
                val isGiven = item.transaction.type == TransactionType.GIVEN
                val prefix = if (isGiven) "দিলাম " else "জমা "
                PdfRowItem(
                    col1 = BengaliFormatters.formatTime(item.transaction.timestamp),
                    col2 = item.customerName,
                    col3 = item.transaction.description.ifBlank { if (isGiven) "বাকি / টাকা দেওয়া" else "নগদ জমা" },
                    col4 = "$prefix${BengaliFormatters.formatTakaPlain(item.transaction.amount)}",
                    col4Color = if (isGiven) AndroidColor.parseColor("#C6362B") else AndroidColor.parseColor("#0A6E4E")
                )
            }
        )
    }

    fun buildMonthlyReportPdf(year: Int, monthZeroBased: Int): PdfReportData {
        val state = uiState.value
        val (start, end) = BengaliFormatters.monthRange(year, monthZeroBased)
        val txs = state.allTransactions.filter { it.transaction.timestamp in start..end }
        val given = txs.filter { it.transaction.type == TransactionType.GIVEN }.sumOf { it.transaction.amount }
        val received = txs.filter { it.transaction.type == TransactionType.RECEIVED }.sumOf { it.transaction.amount }

        return PdfReportData(
            title = "মাসিক হিসাব রিপোর্ট",
            subtitle = "মাস: ${BengaliFormatters.formatMonthYear(year, monthZeroBased)}",
            generatedInfo = "তৈরির সময়: ${BengaliFormatters.formatDateTime(System.currentTimeMillis())}",
            businessSettings = state.settings,
            summaryBoxes = listOf(
                PdfSummaryBox("মাসের মোট দেওয়া", BengaliFormatters.formatTakaPlain(given), AndroidColor.parseColor("#C6362B")),
                PdfSummaryBox("মাসের মোট জমা", BengaliFormatters.formatTakaPlain(received), AndroidColor.parseColor("#0A6E4E")),
                PdfSummaryBox("মোট লেনদেন", "${BengaliFormatters.toBengaliNumber(txs.size)} টি", AndroidColor.parseColor("#0A5C45"))
            ),
            headers = listOf("তারিখ", "গ্রাহক", "বিবরণ", "পরিমাণ"),
            rows = txs.map { item ->
                val isGiven = item.transaction.type == TransactionType.GIVEN
                val prefix = if (isGiven) "দিলাম " else "জমা "
                PdfRowItem(
                    col1 = BengaliFormatters.formatShortDate(item.transaction.timestamp),
                    col2 = item.customerName,
                    col3 = item.transaction.description.ifBlank { if (isGiven) "টাকা দেওয়া" else "টাকা জমা" },
                    col4 = "$prefix${BengaliFormatters.formatTakaPlain(item.transaction.amount)}",
                    col4Color = if (isGiven) AndroidColor.parseColor("#C6362B") else AndroidColor.parseColor("#0A6E4E")
                )
            }
        )
    }

    fun buildReceivablePayableReportPdf(): PdfReportData {
        val state = uiState.value
        return PdfReportData(
            title = "সকল গ্রাহকের পাওনা ও দেনা রিপোর্ট",
            subtitle = "মোট গ্রাহক: ${BengaliFormatters.toBengaliNumber(state.metrics.totalCustomers)} জন",
            generatedInfo = "তৈরির সময়: ${BengaliFormatters.formatDateTime(System.currentTimeMillis())}",
            businessSettings = state.settings,
            summaryBoxes = listOf(
                PdfSummaryBox("মোট পাওনা", BengaliFormatters.formatTakaPlain(state.metrics.totalReceivable), AndroidColor.parseColor("#0A6E4E")),
                PdfSummaryBox("মোট দেনা", BengaliFormatters.formatTakaPlain(state.metrics.totalPayable), AndroidColor.parseColor("#C6362B")),
                PdfSummaryBox("মোট গ্রাহক", "${BengaliFormatters.toBengaliNumber(state.metrics.totalCustomers)} জন", AndroidColor.parseColor("#0A5C45"))
            ),
            headers = listOf("গ্রাহকের নাম", "মোবাইল", "মোট দেওয়া / জমা", "নিট ব্যালেন্স"),
            rows = state.customerSummaries.map { summary ->
                val net = summary.netBalance
                val statusLabel = when {
                    net > 0.005 -> "পাওনা ${BengaliFormatters.formatTakaPlain(net)}"
                    net < -0.005 -> "দেনা ${BengaliFormatters.formatTakaPlain(-net)}"
                    else -> "সমান ৳ ০"
                }
                val color = when {
                    net > 0.005 -> AndroidColor.parseColor("#0A6E4E")
                    net < -0.005 -> AndroidColor.parseColor("#C6362B")
                    else -> AndroidColor.parseColor("#53635C")
                }
                PdfRowItem(
                    col1 = summary.customer.name,
                    col2 = summary.customer.phone.ifBlank { "-" }.let { BengaliFormatters.toBengaliDigits(it) },
                    col3 = "দি: ${BengaliFormatters.formatTakaPlain(summary.totalGiven)} | জ: ${BengaliFormatters.formatTakaPlain(summary.totalReceived)}",
                    col4 = statusLabel,
                    col4Color = color
                )
            }
        )
    }

    fun buildCustomerLedgerPdf(summary: CustomerSummary, entries: List<LedgerEntryUi>): PdfReportData {
        val state = uiState.value
        val net = summary.netBalance
        val balanceLabel = when {
            net > 0.005 -> "পাওনা ${BengaliFormatters.formatTakaPlain(net)}"
            net < -0.005 -> "দেনা ${BengaliFormatters.formatTakaPlain(-net)}"
            else -> "হিসাব সমান"
        }
        val balanceColor = when {
            net > 0.005 -> AndroidColor.parseColor("#0A6E4E")
            net < -0.005 -> AndroidColor.parseColor("#C6362B")
            else -> AndroidColor.parseColor("#0A5C45")
        }
        return PdfReportData(
            title = "গ্রাহকের ব্যক্তিগত খাতা: ${summary.customer.name}",
            subtitle = buildString {
                if (summary.customer.phone.isNotBlank()) {
                    append("মোবাইল: ${BengaliFormatters.toBengaliDigits(summary.customer.phone)}")
                }
                if (summary.customer.address.isNotBlank()) {
                    if (isNotEmpty()) append("  •  ")
                    append("ঠিকানা: ${summary.customer.address}")
                }
            },
            generatedInfo = "তৈরির সময়: ${BengaliFormatters.formatDateTime(System.currentTimeMillis())}",
            businessSettings = state.settings,
            summaryBoxes = listOf(
                PdfSummaryBox("মোট দেওয়া", BengaliFormatters.formatTakaPlain(summary.totalGiven), AndroidColor.parseColor("#C6362B")),
                PdfSummaryBox("মোট জমা", BengaliFormatters.formatTakaPlain(summary.totalReceived), AndroidColor.parseColor("#0A6E4E")),
                PdfSummaryBox("বর্তমান ব্যালেন্স", balanceLabel, balanceColor)
            ),
            headers = listOf("তারিখ ও সময়", "ধরন", "বিবরণ", "পরিমাণ ও ব্যালেন্স"),
            rows = entries.map { entry ->
                val tx = entry.transaction
                val isGiven = tx.type == TransactionType.GIVEN
                val balText = when {
                    entry.runningBalanceAfter > 0.005 -> "পাওনা ${BengaliFormatters.formatTakaPlain(entry.runningBalanceAfter)}"
                    entry.runningBalanceAfter < -0.005 -> "দেনা ${BengaliFormatters.formatTakaPlain(-entry.runningBalanceAfter)}"
                    else -> "সমান ৳ ০"
                }
                PdfRowItem(
                    col1 = BengaliFormatters.formatDateTime(tx.timestamp),
                    col2 = if (isGiven) "টাকা দেওয়া" else "টাকা জমা",
                    col3 = tx.description.ifBlank { "-" },
                    col4 = "${BengaliFormatters.formatTakaPlain(tx.amount)}\n($balText)",
                    col4Color = if (isGiven) AndroidColor.parseColor("#C6362B") else AndroidColor.parseColor("#0A6E4E")
                )
            }
        )
    }

    fun exportPdfToUri(context: Context, uri: Uri, data: PdfReportData) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                PdfReportGenerator.writePdfToUri(context, uri, data)
            }
            if (result.isSuccess) {
                emitMessage("PDF রিপোর্ট সফলভাবে সেভ হয়েছে।")
            } else {
                emitMessage("PDF সেভ করতে সমস্যা হয়েছে।")
            }
        }
    }

    fun sharePdf(context: Context, fileName: String, data: PdfReportData) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                PdfReportGenerator.sharePdf(context, fileName, data)
            }
            if (result.isFailure) {
                emitMessage("PDF শেয়ার করা যায়নি।")
            }
        }
    }

    fun printPdf(context: Context, jobName: String, data: PdfReportData) {
        PdfReportGenerator.printPdf(context, jobName, data)
    }

    fun getMonthCalendarDefaults(): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    suspend fun verifyAndUnlock(pinInput: String): PinVerifyResult {
        val sec = pinSecuritySettings.value
        val now = System.currentTimeMillis()
        if (sec.lockoutUntilMillis > now) {
            val remainingSec = ((sec.lockoutUntilMillis - now) / 1000L) + 1L
            return PinVerifyResult.LockedOut(remainingSec)
        }
        val isMatch = withContext(Dispatchers.Default) {
            PinSecurityHelper.verifyPin(pinInput, sec.pinHash, sec.pinSalt)
        }
        return if (isMatch) {
            preferences.resetFailedPinAttempts()
            isSessionUnlocked.value = true
            PinVerifyResult.Success
        } else {
            val newAttempts = sec.failedAttempts + 1
            if (newAttempts >= 5) {
                val lockoutUntil = System.currentTimeMillis() + 30_000L
                preferences.recordFailedPinAttempt(0, lockoutUntil)
                PinVerifyResult.LockedOut(30L)
            } else {
                preferences.recordFailedPinAttempt(newAttempts, 0L)
                PinVerifyResult.Invalid(5 - newAttempts)
            }
        }
    }

    fun setupNewPin(pinInput: String) {
        if (!PinSecurityHelper.isValidPin(pinInput)) {
            emitMessage("অনুগ্রহ করে সঠিক ৪ সংখ্যার পিন দিন।")
            return
        }
        viewModelScope.launch {
            val (hash, salt) = withContext(Dispatchers.Default) {
                val s = PinSecurityHelper.generateSaltBase64()
                val h = PinSecurityHelper.hashPinBase64(pinInput, s)
                h to s
            }
            preferences.savePin(hash, salt)
            isSessionUnlocked.value = true
            emitMessage("৪ সংখ্যার পিন লক সফলভাবে সেট হয়েছে।")
        }
    }

    fun skipInitialPinSetup() {
        viewModelScope.launch {
            preferences.skipInitialPinSetup()
            isSessionUnlocked.value = true
        }
    }

    suspend fun verifyCurrentPin(currentPin: String): Boolean {
        val sec = pinSecuritySettings.value
        if (!sec.isPinEnabled) return true
        return withContext(Dispatchers.Default) {
            PinSecurityHelper.verifyPin(currentPin, sec.pinHash, sec.pinSalt)
        }
    }

    suspend fun changePin(currentPin: String, newPin: String): Boolean {
        if (!verifyCurrentPin(currentPin)) {
            emitMessage("বর্তমান পিনটি সঠিক নয়।")
            return false
        }
        if (!PinSecurityHelper.isValidPin(newPin)) {
            emitMessage("নতুন পিন অবশ্যই ৪ সংখ্যার হতে হবে।")
            return false
        }
        val (hash, salt) = withContext(Dispatchers.Default) {
            val s = PinSecurityHelper.generateSaltBase64()
            val h = PinSecurityHelper.hashPinBase64(newPin, s)
            h to s
        }
        preferences.savePin(hash, salt)
        isSessionUnlocked.value = true
        emitMessage("পিন সফলভাবে পরিবর্তন করা হয়েছে।")
        return true
    }

    suspend fun disablePin(currentPin: String): Boolean {
        if (!verifyCurrentPin(currentPin)) {
            emitMessage("বর্তমান পিনটি সঠিক নয়।")
            return false
        }
        preferences.disablePin()
        isSessionUnlocked.value = true
        emitMessage("অ্যাপ পিন লক বন্ধ করা হয়েছে।")
        return true
    }

    fun setLockOnBackground(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setLockOnBackground(enabled)
        }
    }

    fun lockAppNow() {
        if (pinGateState.value.isPinEnabled) {
            isSessionUnlocked.value = false
        }
    }

    fun onAppMovedToBackground() {
        val gate = pinGateState.value
        if (gate.isPinEnabled && gate.lockOnBackground) {
            isSessionUnlocked.value = false
        }
    }

    private fun emitMessage(message: String) {
        viewModelScope.launch {
            _toastMessage.emit(message)
        }
    }
}
