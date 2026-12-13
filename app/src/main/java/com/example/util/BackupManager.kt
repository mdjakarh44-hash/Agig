package com.example.util

import com.example.data.local.CustomerEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.preferences.BusinessSettings
import org.json.JSONArray
import org.json.JSONObject

data class ParsedBackup(
    val exportedAt: Long,
    val shopName: String?,
    val ownerName: String?,
    val shopPhone: String?,
    val shopAddress: String?,
    val customers: List<CustomerEntity>,
    val transactions: List<TransactionEntity>
)

object BackupManager {

    private const val BACKUP_FORMAT_TAG = "AmarTallyKhataBackup"
    private const val BACKUP_VERSION = 1

    fun serializeToJson(
        settings: BusinessSettings,
        customers: List<CustomerEntity>,
        transactions: List<TransactionEntity>
    ): String {
        val root = JSONObject().apply {
            put("app", BACKUP_FORMAT_TAG)
            put("version", BACKUP_VERSION)
            put("exportedAt", System.currentTimeMillis())

            put(
                "businessProfile",
                JSONObject().apply {
                    put("shopName", settings.shopName)
                    put("ownerName", settings.ownerName)
                    put("shopPhone", settings.shopPhone)
                    put("shopAddress", settings.shopAddress)
                }
            )

            val customerArray = JSONArray()
            for (c in customers) {
                customerArray.put(
                    JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("phone", c.phone)
                        put("address", c.address)
                        put("createdAt", c.createdAt)
                        put("updatedAt", c.updatedAt)
                    }
                )
            }
            put("customers", customerArray)

            val txArray = JSONArray()
            for (t in transactions) {
                txArray.put(
                    JSONObject().apply {
                        put("id", t.id)
                        put("customerId", t.customerId)
                        put("type", t.type.name)
                        put("amount", t.amount)
                        put("description", t.description)
                        put("timestamp", t.timestamp)
                        put("createdAt", t.createdAt)
                    }
                )
            }
            put("transactions", txArray)
        }
        return root.toString(2)
    }

    fun parseFromJson(jsonText: String): Result<ParsedBackup> {
        return runCatching {
            val root = JSONObject(jsonText)
            val appTag = root.optString("app", "")
            if (appTag != BACKUP_FORMAT_TAG) {
                throw IllegalArgumentException("এই ফাইলটি 'আমার টালি খাতা'-এর সঠিক ব্যাকআপ ফাইল নয়।")
            }

            val exportedAt = root.optLong("exportedAt", System.currentTimeMillis())
            val profile = root.optJSONObject("businessProfile")
            val shopName = profile?.optString("shopName")?.takeIf { it.isNotBlank() }
            val ownerName = profile?.optString("ownerName")
            val shopPhone = profile?.optString("shopPhone")
            val shopAddress = profile?.optString("shopAddress")

            val customerArray = root.optJSONArray("customers") ?: JSONArray()
            val customers = mutableListOf<CustomerEntity>()
            val validCustomerIds = mutableSetOf<Long>()

            for (i in 0 until customerArray.length()) {
                val obj = customerArray.getJSONObject(i)
                val id = obj.optLong("id", 0L)
                val name = obj.optString("name", "").trim()
                if (id <= 0L || name.isBlank()) continue
                validCustomerIds.add(id)
                customers.add(
                    CustomerEntity(
                        id = id,
                        name = name,
                        phone = obj.optString("phone", "").trim(),
                        address = obj.optString("address", "").trim(),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }

            val txArray = root.optJSONArray("transactions") ?: JSONArray()
            val transactions = mutableListOf<TransactionEntity>()
            for (i in 0 until txArray.length()) {
                val obj = txArray.getJSONObject(i)
                val customerId = obj.optLong("customerId", 0L)
                val amount = obj.optDouble("amount", 0.0)
                if (customerId !in validCustomerIds || amount <= 0.0 || amount.isNaN()) continue
                val typeStr = obj.optString("type", TransactionType.GIVEN.name)
                val type = runCatching { TransactionType.valueOf(typeStr) }
                    .getOrDefault(TransactionType.GIVEN)
                transactions.add(
                    TransactionEntity(
                        id = obj.optLong("id", 0L),
                        customerId = customerId,
                        type = type,
                        amount = amount,
                        description = obj.optString("description", "").trim(),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }

            ParsedBackup(
                exportedAt = exportedAt,
                shopName = shopName,
                ownerName = ownerName,
                shopPhone = shopPhone,
                shopAddress = shopAddress,
                customers = customers,
                transactions = transactions
            )
        }
    }
}
