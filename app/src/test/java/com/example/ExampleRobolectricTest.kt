package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CustomerEntity
import com.example.data.local.TallyDatabase
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.preferences.BusinessSettings
import com.example.util.BackupManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: TallyDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, TallyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `app name matches আমার টালি খাতা`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("আমার টালি খাতা", appName)
    }

    @Test
    fun `room calculates customer receivable and payable balances accurately`() = runTest {
        val dao = db.tallyDao()
        val cid1 = dao.insertCustomer(CustomerEntity(name = "রহিম স্টোর", phone = "01711111111"))
        val cid2 = dao.insertCustomer(CustomerEntity(name = "করিম ট্রেডার্স", phone = "01822222222"))

        dao.insertTransaction(TransactionEntity(customerId = cid1, type = TransactionType.GIVEN, amount = 1500.0))
        dao.insertTransaction(TransactionEntity(customerId = cid1, type = TransactionType.RECEIVED, amount = 500.0))
        dao.insertTransaction(TransactionEntity(customerId = cid2, type = TransactionType.RECEIVED, amount = 800.0))

        val summaries = dao.observeCustomerSummaries().first()
        val rahim = summaries.first { it.customer.id == cid1 }
        val karim = summaries.first { it.customer.id == cid2 }

        assertEquals(1000.0, rahim.netBalance, 0.001) // পাওনা ১০০০
        assertEquals(-800.0, karim.netBalance, 0.001) // দেনা ৮০০
    }

    @Test
    fun `backup export and restore replace preserves full ledger`() = runTest {
        val dao = db.tallyDao()
        val cid = dao.insertCustomer(CustomerEntity(name = "সালমা এন্টারপ্রাইজ", phone = "01912345678", address = "ঢাকা"))
        dao.insertTransaction(TransactionEntity(customerId = cid, type = TransactionType.GIVEN, amount = 2500.0, description = "পণ্য বাকি"))

        val json = BackupManager.serializeToJson(
            settings = BusinessSettings(shopName = "মা স্টোর"),
            customers = dao.getAllCustomersOnce(),
            transactions = dao.getAllTransactionsOnce()
        )
        val parsed = BackupManager.parseFromJson(json).getOrThrow()

        assertEquals("মা স্টোর", parsed.shopName)
        assertEquals(1, parsed.customers.size)
        assertEquals(1, parsed.transactions.size)

        dao.replaceAllData(parsed.customers, parsed.transactions)
        val restored = dao.observeCustomerSummaries().first()
        assertEquals(1, restored.size)
        assertEquals(2500.0, restored.first().netBalance, 0.001)
        assertTrue(parsed.transactions.first().amount == 2500.0)
    }
}
