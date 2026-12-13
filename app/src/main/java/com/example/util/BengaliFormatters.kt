package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

object BengaliFormatters {

    private val bengaliDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    private val bengaliMonths = arrayOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )

    private val bengaliShortMonths = arrayOf(
        "জানু", "ফেব্রু", "মার্চ", "এপ্রি", "মে", "জুন",
        "জুলা", "আগ", "সেপ্টে", "অক্টো", "নভে", "ডিসে"
    )

    private val bengaliWeekdays = arrayOf(
        "রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার"
    )

    fun toBengaliDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(bengaliDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toBengaliNumber(value: Int): String = toBengaliDigits(value.toString())

    fun toBengaliNumber(value: Long): String = toBengaliDigits(value.toString())

    /**
     * Converts any Bengali numerals in user input to ASCII digits before parsing Double.
     */
    fun parseAmountInput(raw: String): Double? {
        val normalized = buildString {
            for (ch in raw.trim()) {
                when (ch) {
                    in '০'..'৯' -> append(('0' + (ch - '০')))
                    in '0'..'9', '.' -> append(ch)
                    ',', ' ' -> Unit
                    else -> return null
                }
            }
        }
        if (normalized.isBlank()) return null
        return normalized.toDoubleOrNull()
    }

    /**
     * Normalizes Bengali digits in phone inputs to ASCII digits if desired or preserves clean formatting.
     */
    fun isValidPhone(phone: String): Boolean {
        val trimmed = phone.trim()
        if (trimmed.isEmpty()) return true
        val digitsOnly = buildString {
            for (ch in trimmed) {
                when (ch) {
                    in '০'..'৯' -> append(('0' + (ch - '০')))
                    in '0'..'9' -> append(ch)
                }
            }
        }
        return digitsOnly.length in 6..15
    }

    fun formatTaka(amount: Double, showDecimalsIfWhole: Boolean = false): String {
        val absVal = abs(amount)
        val formattedNumber = formatIndianGrouping(absVal, showDecimalsIfWhole)
        val prefix = if (amount < -0.005) "-৳ " else "৳ "
        return prefix + toBengaliDigits(formattedNumber)
    }

    fun formatTakaPlain(amount: Double): String {
        val formattedNumber = formatIndianGrouping(abs(amount), false)
        return "৳ " + toBengaliDigits(formattedNumber)
    }

    private fun formatIndianGrouping(value: Double, showDecimalsIfWhole: Boolean): String {
        val rounded = Math.round(value * 100.0) / 100.0
        val whole = rounded.toLong()
        val frac = Math.round((rounded - whole) * 100.0).toInt()

        val wholeStr = whole.toString()
        val groupedWhole = if (wholeStr.length <= 3) {
            wholeStr
        } else {
            val lastThree = wholeStr.takeLast(3)
            val rest = wholeStr.dropLast(3)
            val sb = StringBuilder()
            var count = 0
            for (i in rest.length - 1 downTo 0) {
                sb.append(rest[i])
                count++
                if (count == 2 && i != 0) {
                    sb.append(',')
                    count = 0
                }
            }
            sb.reverse().append(',').append(lastThree).toString()
        }

        return if (frac == 0 && !showDecimalsIfWhole) {
            groupedWhole
        } else {
            val fracStr = frac.toString().padStart(2, '0')
            "$groupedWhole.$fracStr"
        }
    }

    fun formatDate(timestamp: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val day = toBengaliNumber(cal.get(Calendar.DAY_OF_MONTH))
        val month = bengaliMonths[cal.get(Calendar.MONTH)]
        val year = toBengaliNumber(cal.get(Calendar.YEAR))
        return "$day $month $year"
    }

    fun formatShortDate(timestamp: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val day = toBengaliNumber(cal.get(Calendar.DAY_OF_MONTH))
        val month = bengaliShortMonths[cal.get(Calendar.MONTH)]
        val year = toBengaliNumber(cal.get(Calendar.YEAR))
        return "$day $month $year"
    }

    fun formatDateWithWeekday(timestamp: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val weekday = bengaliWeekdays[cal.get(Calendar.DAY_OF_WEEK) - 1]
        return "$weekday, ${formatDate(timestamp)}"
    }

    fun formatMonthYear(year: Int, monthZeroBased: Int): String {
        val month = bengaliMonths[monthZeroBased.coerceIn(0, 11)]
        return "$month ${toBengaliNumber(year)}"
    }

    fun formatTime(timestamp: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val period = when (hour24) {
            in 4..11 -> "সকাল"
            in 12..15 -> "দুপুর"
            in 16..17 -> "বিকাল"
            in 18..19 -> "সন্ধ্যা"
            else -> "রাত"
        }
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val hStr = toBengaliDigits(hour12.toString())
        val mStr = toBengaliDigits(minute.toString().padStart(2, '0'))
        return "$period $hStr:$mStr"
    }

    fun formatDateTime(timestamp: Long): String {
        return "${formatShortDate(timestamp)} • ${formatTime(timestamp)}"
    }

    fun formatRelativeDateTime(timestamp: Long): String {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { timeInMillis = timestamp }
        val sameYear = now.get(Calendar.YEAR) == target.get(Calendar.YEAR)
        val dayDiff = now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR)
        return when {
            sameYear && dayDiff == 0 -> "আজ • ${formatTime(timestamp)}"
            sameYear && dayDiff == 1 -> "গতকাল • ${formatTime(timestamp)}"
            else -> formatDateTime(timestamp)
        }
    }

    fun dayRange(timestamp: Long): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val end = Calendar.getInstance().apply {
            timeInMillis = start
            add(Calendar.DAY_OF_MONTH, 1)
        }.timeInMillis - 1L
        return start to end
    }

    fun monthRange(year: Int, monthZeroBased: Int): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val end = Calendar.getInstance().apply {
            timeInMillis = start
            add(Calendar.MONTH, 1)
        }.timeInMillis - 1L
        return start to end
    }

    fun formatBackupFileName(): String {
        val cal = Calendar.getInstance()
        val y = cal.get(Calendar.YEAR)
        val m = (cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0')
        val d = cal.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
        val hh = cal.get(Calendar.HOUR_OF_DAY).toString().padStart(2, '0')
        val mm = cal.get(Calendar.MINUTE).toString().padStart(2, '0')
        return "amar_tally_khata_backup_${y}${m}${d}_${hh}${mm}.json"
    }

    fun formatPdfFileName(prefix: String): String {
        val cal = Calendar.getInstance()
        val y = cal.get(Calendar.YEAR)
        val m = (cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0')
        val d = cal.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
        val safePrefix = DecimalFormat("00", DecimalFormatSymbols(Locale.US)).let {
            prefix.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        }
        return "${safePrefix}_${y}_${m}_${d}.pdf"
    }
}
