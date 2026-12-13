package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.ui.TallyUiState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyKhataBanner
import com.example.ui.components.TallyLogoMark
import com.example.ui.components.TransactionFormDialog
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.LocalTallyColors
import com.example.util.BengaliFormatters

@Composable
fun DashboardScreen(
    uiState: TallyUiState,
    onAddCustomerClick: () -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenCustomerLedger: (Long) -> Unit,
    onAddTransaction: (customerId: Long, type: TransactionType, amountRaw: String, description: String, timestamp: Long) -> Unit,
    onUpdateTransaction: (existing: TransactionEntity, type: TransactionType, amountRaw: String, description: String, timestamp: Long) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val tallyColors = LocalTallyColors.current
    var quickTxType by remember { mutableStateOf<TransactionType?>(null) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var deletingTx by remember { mutableStateOf<TransactionEntity?>(null) }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp)
        ) {
            // Top Hero Shop Header
            item {
                val gradient = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.tertiary
                    )
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(gradient)
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                TallyLogoMark(size = 46.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = uiState.settings.shopName,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "আমার টালি খাতা • ${BengaliFormatters.formatDate(System.currentTimeMillis())}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Surface(
                                color = Color.White.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.OfflinePin,
                                        contentDescription = "অফলাইন মোড",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "অফলাইন",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }

                        // Today's mini breakdown inside banner
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Column {
                                    Text(
                                        text = "আজ দিলাম (বাকি)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        text = BengaliFormatters.formatTakaPlain(uiState.metrics.todayGiven),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "আজ পেলাম (জমা)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        text = BengaliFormatters.formatTakaPlain(uiState.metrics.todayReceived),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4 KPI Cards (Responsive: 2x2 on mobile, 4-in-row on wide screen)
            item {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val isWide = maxWidth >= 640.dp
                    val cards = listOf(
                        KpiData(
                            title = "মোট গ্রাহক",
                            value = "${BengaliFormatters.toBengaliNumber(uiState.metrics.totalCustomers)} জন",
                            subtitle = "সকল তালিকাভুক্ত হিসাব",
                            icon = Icons.Default.People,
                            accent = MaterialTheme.colorScheme.primary,
                            container = MaterialTheme.colorScheme.primaryContainer,
                            tag = "kpi_total_customers",
                            onClick = onOpenCustomers
                        ),
                        KpiData(
                            title = "মোট পাওনা টাকা",
                            value = BengaliFormatters.formatTakaPlain(uiState.metrics.totalReceivable),
                            subtitle = "গ্রাহকদের কাছ থেকে পাবেন",
                            icon = Icons.Default.TrendingUp,
                            accent = tallyColors.receivable,
                            container = tallyColors.receivableContainer,
                            tag = "kpi_total_receivable",
                            onClick = onOpenCustomers
                        ),
                        KpiData(
                            title = "মোট দেনা টাকা",
                            value = BengaliFormatters.formatTakaPlain(uiState.metrics.totalPayable),
                            subtitle = "গ্রাহক/মহাজনকে দিবেন",
                            icon = Icons.Default.TrendingDown,
                            accent = tallyColors.payable,
                            container = tallyColors.payableContainer,
                            tag = "kpi_total_payable",
                            onClick = onOpenCustomers
                        ),
                        KpiData(
                            title = "আজকের মোট লেনদেন",
                            value = BengaliFormatters.formatTakaPlain(uiState.metrics.todayTotalTransactions),
                            subtitle = "মোট ${BengaliFormatters.toBengaliNumber(uiState.metrics.todayCount)} টি এন্ট্রি",
                            icon = Icons.Default.Today,
                            accent = MaterialTheme.colorScheme.secondary,
                            container = MaterialTheme.colorScheme.secondaryContainer,
                            tag = "kpi_today_transactions",
                            onClick = onOpenReports
                        )
                    )

                    if (isWide) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            cards.forEach { data ->
                                KpiSummaryCard(data = data, modifier = Modifier.weight(1f))
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                KpiSummaryCard(data = cards[0], modifier = Modifier.weight(1f))
                                KpiSummaryCard(data = cards[1], modifier = Modifier.weight(1f))
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                KpiSummaryCard(data = cards[2], modifier = Modifier.weight(1f))
                                KpiSummaryCard(data = cards[3], modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Quick Actions Row
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "দ্রুত কাজ",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        QuickActionButton(
                            label = "নতুন গ্রাহক",
                            icon = Icons.Default.PersonAdd,
                            onClick = onAddCustomerClick,
                            testTag = "quick_add_customer",
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionButton(
                            label = "টাকা দিলাম",
                            icon = Icons.AutoMirrored.Filled.CallMade,
                            onClick = {
                                if (uiState.customerSummaries.isEmpty()) {
                                    onAddCustomerClick()
                                } else {
                                    quickTxType = TransactionType.GIVEN
                                }
                            },
                            testTag = "quick_give_money",
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionButton(
                            label = "টাকা জমা",
                            icon = Icons.AutoMirrored.Filled.CallReceived,
                            onClick = {
                                if (uiState.customerSummaries.isEmpty()) {
                                    onAddCustomerClick()
                                } else {
                                    quickTxType = TransactionType.RECEIVED
                                }
                            },
                            testTag = "quick_receive_money",
                            modifier = Modifier.weight(1f)
                        )
                        QuickActionButton(
                            label = "রিপোর্ট",
                            icon = Icons.Default.PictureAsPdf,
                            onClick = onOpenReports,
                            testTag = "quick_open_reports",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Recent Transactions Header
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "সাম্প্রতিক লেনদেন",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (uiState.allTransactions.isNotEmpty()) {
                        TextButton(onClick = onOpenReports) {
                            Text("সব দেখুন")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (uiState.recentTransactions.isEmpty()) {
                item {
                    EmptyKhataBanner(
                        title = "আপনার ডিজিটাল টালি খাতা প্রস্তুত!",
                        subtitle = if (uiState.customerSummaries.isEmpty()) {
                            "শুরু করতে নিচের বাটন থেকে প্রথম গ্রাহক যুক্ত করুন এবং বাকি ও জমার হিসাব রাখুন।"
                        } else {
                            "এখনও কোনো লেনদেন হয়নি। 'টাকা দিলাম' বা 'টাকা জমা' বাটনে চাপ দিয়ে প্রথম হিসাব লিখুন।"
                        },
                        actionLabel = if (uiState.customerSummaries.isEmpty()) "প্রথম গ্রাহক যুক্ত করুন" else "লেনদেন যুক্ত করুন",
                        onAction = {
                            if (uiState.customerSummaries.isEmpty()) {
                                onAddCustomerClick()
                            } else {
                                quickTxType = TransactionType.GIVEN
                            }
                        }
                    )
                }
            } else {
                items(
                    items = uiState.recentTransactions,
                    key = { it.transaction.id }
                ) { item ->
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

    quickTxType?.let { initialType ->
        TransactionFormDialog(
            customers = uiState.customerSummaries,
            initialType = initialType,
            onDismiss = { quickTxType = null },
            onConfirm = { cid, type, amountRaw, desc, ts ->
                onAddTransaction(cid, type, amountRaw, desc, ts)
                quickTxType = null
            }
        )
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
                onUpdateTransaction(tx, type, amountRaw, desc, ts)
                editingTx = null
            }
        )
    }

    deletingTx?.let { tx ->
        ConfirmDeleteDialog(
            title = "লেনদেন মুছে ফেলবেন?",
            message = "এই ${BengaliFormatters.formatTakaPlain(tx.amount)} টাকার লেনদেনটি মুছে ফেললে গ্রাহকের ব্যালেন্স আপডেট হবে।",
            onDismiss = { deletingTx = null },
            onConfirm = {
                onDeleteTransaction(tx.id)
                deletingTx = null
            }
        )
    }
}

private data class KpiData(
    val title: String,
    val value: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val container: Color,
    val tag: String,
    val onClick: () -> Unit
)

@Composable
private fun KpiSummaryCard(
    data: KpiData,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = data.onClick)
            .testTag(data.tag)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = data.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(data.container)
                ) {
                    Icon(
                        imageVector = data.icon,
                        contentDescription = null,
                        tint = data.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = data.value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = data.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = data.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    FilledTonalButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .height(72.dp)
            .testTag(testTag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
