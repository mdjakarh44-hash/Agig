package com.example.data.repository

import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerSummary
import com.example.data.local.TallyDao
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.local.TransactionWithCustomer
import kotlinx.coroutines.flow.Flow

class TallyRepository(private val dao: TallyDao) {

    val customerSummaries: Flow<List<CustomerSummary>> = dao.observeCustomerSummaries()

    val allTransactions: Flow<List<TransactionWithCustomer>> =
        dao.observeAllTransactionsWithCustomer()

    fun observeCustomerSummary(customerId: Long): Flow<CustomerSummary?> =
        dao.observeCustomerSummaryById(customerId)

    fun observeCustomerTransactions(customerId: Long): Flow<List<TransactionEntity>> =
        dao.observeTransactionsForCustomer(customerId)

    suspend fun addCustomer(name: String, phone: String, address: String): Long {
        val now = System.currentTimeMillis()
        return dao.insertCustomer(
            CustomerEntity(
                name = name.trim(),
                phone = phone.trim(),
                address = address.trim(),
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateCustomer(customer: CustomerEntity, name: String, phone: String, address: String) {
        dao.updateCustomer(
            customer.copy(
                name = name.trim(),
                phone = phone.trim(),
                address = address.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteCustomer(customerId: Long) {
        dao.deleteCustomerById(customerId)
    }

    suspend fun addTransaction(
        customerId: Long,
        type: TransactionType,
        amount: Double,
        description: String,
        timestamp: Long
    ): Long {
        val id = dao.insertTransaction(
            TransactionEntity(
                customerId = customerId,
                type = type,
                amount = amount,
                description = description.trim(),
                timestamp = timestamp,
                createdAt = System.currentTimeMillis()
            )
        )
        dao.getCustomerById(customerId)?.let { customer ->
            dao.updateCustomer(customer.copy(updatedAt = System.currentTimeMillis()))
        }
        return id
    }

    suspend fun updateTransaction(
        existing: TransactionEntity,
        type: TransactionType,
        amount: Double,
        description: String,
        timestamp: Long
    ) {
        dao.updateTransaction(
            existing.copy(
                type = type,
                amount = amount,
                description = description.trim(),
                timestamp = timestamp
            )
        )
        dao.getCustomerById(existing.customerId)?.let { customer ->
            dao.updateCustomer(customer.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun deleteTransaction(transactionId: Long) {
        dao.deleteTransactionById(transactionId)
    }

    suspend fun getAllCustomersOnce(): List<CustomerEntity> = dao.getAllCustomersOnce()

    suspend fun getAllTransactionsOnce(): List<TransactionEntity> = dao.getAllTransactionsOnce()

    suspend fun replaceAllData(customers: List<CustomerEntity>, transactions: List<TransactionEntity>) {
        dao.replaceAllData(customers, transactions)
    }

    suspend fun mergeBackupData(customers: List<CustomerEntity>, transactions: List<TransactionEntity>) {
        dao.mergeBackupData(customers, transactions)
    }
}
