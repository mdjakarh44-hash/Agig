package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TallyDao {

    @Query(
        """
        SELECT c.*,
               COALESCE(SUM(CASE WHEN t.type = 'GIVEN' THEN t.amount ELSE 0.0 END), 0.0) AS totalGiven,
               COALESCE(SUM(CASE WHEN t.type = 'RECEIVED' THEN t.amount ELSE 0.0 END), 0.0) AS totalReceived,
               COUNT(t.id) AS transactionCount,
               MAX(t.timestamp) AS lastTransactionAt
        FROM customers c
        LEFT JOIN transactions t ON c.id = t.customerId
        GROUP BY c.id
        ORDER BY COALESCE(MAX(t.timestamp), c.updatedAt) DESC
        """
    )
    fun observeCustomerSummaries(): Flow<List<CustomerSummary>>

    @Query(
        """
        SELECT c.*,
               COALESCE(SUM(CASE WHEN t.type = 'GIVEN' THEN t.amount ELSE 0.0 END), 0.0) AS totalGiven,
               COALESCE(SUM(CASE WHEN t.type = 'RECEIVED' THEN t.amount ELSE 0.0 END), 0.0) AS totalReceived,
               COUNT(t.id) AS transactionCount,
               MAX(t.timestamp) AS lastTransactionAt
        FROM customers c
        LEFT JOIN transactions t ON c.id = t.customerId
        WHERE c.id = :customerId
        GROUP BY c.id
        """
    )
    fun observeCustomerSummaryById(customerId: Long): Flow<CustomerSummary?>

    @Query("SELECT * FROM customers ORDER BY name ASC")
    suspend fun getAllCustomersOnce(): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE id = :customerId LIMIT 1")
    suspend fun getCustomerById(customerId: Long): CustomerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomer(customer: CustomerEntity): Long

    @Update
    suspend fun updateCustomer(customer: CustomerEntity)

    @Delete
    suspend fun deleteCustomer(customer: CustomerEntity)

    @Query("DELETE FROM customers WHERE id = :customerId")
    suspend fun deleteCustomerById(customerId: Long)

    @Query(
        """
        SELECT t.*, c.name AS customerName, c.phone AS customerPhone
        FROM transactions t
        INNER JOIN customers c ON t.customerId = c.id
        ORDER BY t.timestamp DESC, t.id DESC
        """
    )
    fun observeAllTransactionsWithCustomer(): Flow<List<TransactionWithCustomer>>

    @Query(
        """
        SELECT * FROM transactions
        WHERE customerId = :customerId
        ORDER BY timestamp ASC, id ASC
        """
    )
    fun observeTransactionsForCustomer(customerId: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp ASC, id ASC")
    suspend fun getAllTransactionsOnce(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :transactionId")
    suspend fun deleteTransactionById(transactionId: Long)

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()

    @Query("DELETE FROM customers")
    suspend fun deleteAllCustomers()

    @Transaction
    suspend fun replaceAllData(
        customers: List<CustomerEntity>,
        transactions: List<TransactionEntity>
    ) {
        deleteAllTransactions()
        deleteAllCustomers()
        val idMap = mutableMapOf<Long, Long>()
        for (customer in customers) {
            val oldId = customer.id
            val newId = insertCustomer(customer.copy(id = 0))
            idMap[oldId] = newId
        }
        for (tx in transactions) {
            val mappedCustomerId = idMap[tx.customerId] ?: continue
            insertTransaction(tx.copy(id = 0, customerId = mappedCustomerId))
        }
    }

    @Transaction
    suspend fun mergeBackupData(
        customers: List<CustomerEntity>,
        transactions: List<TransactionEntity>
    ) {
        val existing = getAllCustomersOnce()
        val idMap = mutableMapOf<Long, Long>()
        for (customer in customers) {
            val match = existing.firstOrNull {
                it.name.equals(customer.name, ignoreCase = true) &&
                    (customer.phone.isBlank() || it.phone == customer.phone)
            }
            val targetId = match?.id ?: insertCustomer(customer.copy(id = 0))
            idMap[customer.id] = targetId
        }
        val existingTxs = getAllTransactionsOnce()
        for (tx in transactions) {
            val mappedCustomerId = idMap[tx.customerId] ?: continue
            val duplicate = existingTxs.any {
                it.customerId == mappedCustomerId &&
                    it.type == tx.type &&
                    it.amount == tx.amount &&
                    it.timestamp == tx.timestamp &&
                    it.description == tx.description
            }
            if (!duplicate) {
                insertTransaction(tx.copy(id = 0, customerId = mappedCustomerId))
            }
        }
    }
}
