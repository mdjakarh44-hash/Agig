package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TransactionType {
    GIVEN,    // টাকা দেওয়া / বাকি (পাওনা বাড়বে)
    RECEIVED  // টাকা জমা / পেলাম (পাওনা কমবে)
}

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val address: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = CustomerEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["customerId"]), Index(value = ["timestamp"])]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerId: Long,
    val type: TransactionType,
    val amount: Double,
    val description: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

data class CustomerSummary(
    @Embedded val customer: CustomerEntity,
    val totalGiven: Double,
    val totalReceived: Double,
    val transactionCount: Int,
    val lastTransactionAt: Long?
) {
    /**
     * Positive => পাওনা (Customer owes shopkeeper)
     * Negative => দেনা (Shopkeeper owes customer)
     * Zero => সমান
     */
    val netBalance: Double
        get() = totalGiven - totalReceived
}

data class TransactionWithCustomer(
    @Embedded val transaction: TransactionEntity,
    val customerName: String,
    val customerPhone: String
)
