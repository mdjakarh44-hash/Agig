package com.example

import com.example.util.BengaliFormatters
import com.example.util.PinSecurityHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun bengaliCurrencyFormattingWorksWithIndianGrouping() {
        assertEquals("৳ ১,২৫,০০০", BengaliFormatters.formatTakaPlain(125000.0))
        assertEquals("৳ ৫০০.৫০", BengaliFormatters.formatTakaPlain(500.5))
        assertEquals("৳ ০", BengaliFormatters.formatTakaPlain(0.0))
    }

    @Test
    fun parseAmountSupportsEnglishAndBengaliDigits() {
        assertEquals(1250.0, BengaliFormatters.parseAmountInput("১২৫০") ?: 0.0, 0.001)
        assertEquals(500.75, BengaliFormatters.parseAmountInput("500.75") ?: 0.0, 0.001)
        assertNull(BengaliFormatters.parseAmountInput("abc"))
        assertNull(BengaliFormatters.parseAmountInput(""))
    }

    @Test
    fun phoneValidationHandlesValidAndInvalidInputs() {
        assertTrue(BengaliFormatters.isValidPhone(""))
        assertTrue(BengaliFormatters.isValidPhone("01712345678"))
        assertTrue(BengaliFormatters.isValidPhone("০১৭১২৩৪৫৬৭৮"))
        assertFalse(BengaliFormatters.isValidPhone("123"))
    }

    @Test
    fun pinHashingAndVerificationWorksAcrossBengaliAndEnglishDigits() {
        assertTrue(PinSecurityHelper.isValidPin("1234"))
        assertTrue(PinSecurityHelper.isValidPin("১২৩৪"))
        assertFalse(PinSecurityHelper.isValidPin("123"))
        assertFalse(PinSecurityHelper.isValidPin("12345"))

        val salt1 = PinSecurityHelper.generateSaltBase64()
        val salt2 = PinSecurityHelper.generateSaltBase64()
        val hash1 = PinSecurityHelper.hashPinBase64("2580", salt1)
        val hash2 = PinSecurityHelper.hashPinBase64("2580", salt2)

        assertNotEquals(hash1, hash2)
        assertTrue(PinSecurityHelper.verifyPin("2580", hash1, salt1))
        assertTrue(PinSecurityHelper.verifyPin("২৫৮০", hash1, salt1))
        assertFalse(PinSecurityHelper.verifyPin("0000", hash1, salt1))
    }
}
