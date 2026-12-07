package ir.ananas.text

import java.text.BreakIterator
import java.util.Locale

/** Persian presentation helpers. Kept out of the deterministic engine. */
object Fa {
    private const val PERSIAN_ZERO = 0x06F0
    private const val THOUSANDS = '\u066C'
    private const val DECIMAL = '\u066B'
    private const val FSI = '\u2068'
    private const val PDI = '\u2069'

    private val months = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند",
    )
    private val verifiedTomanRows = emptyMap<Int, Long>() // Populate only from an approved, sourced wage table.

    fun digits(n: Long): String = localizeDigits(n.toString())

    private fun localizeDigits(value: String): String = value.map { char ->
        if (char in '0'..'9') (PERSIAN_ZERO + (char - '0')).toChar() else char
    }.joinToString("")

    fun groupedDigits(n: Long): String {
        val raw = n.toString()
        val negative = raw.startsWith('-')
        val numericText = if (negative) raw.drop(1) else raw
        val grouped = numericText.reversed().chunked(3).joinToString(THOUSANDS.toString()).reversed()
        return (if (negative) "−" else "") + localizeDigits(grouped)
    }

    /** centi-WA; without a verified conversion row the UI never invents a Toman amount. */
    fun money(centiWa: Long, year: Int? = null): String {
        val amount = wa(centiWa)
        val tomanRate = year?.let(verifiedTomanRows::get) ?: return "$amount واحد"
        val toman = (centiWa * tomanRate) / 100
        return "$amount واحد، ${magnitude(toman)} تومان"
    }

    fun wa(centiWa: Long): String {
        val negative = centiWa < 0
        val absolute = if (negative) -centiWa else centiWa
        val tenths = (absolute + 5) / 10
        val whole = tenths / 10
        val fraction = tenths % 10
        val number = if (fraction == 0L) groupedDigits(whole) else "${groupedDigits(whole)}$DECIMAL${digits(fraction)}"
        return (if (negative) "−" else "") + number
    }

    fun age(years: Int): String = "${digits(years.toLong())} سالگی"

    fun ageWords(years: Int): String = "${numberToWords(years.toLong())} سالگی"

    fun countWords(n: Long, unit: CountUnit): String {
        val word = numberToWords(n)
        val classifier = when (unit) {
            CountUnit.PEOPLE -> "نفر"
            CountUnit.CHILDREN -> "تا بچه"
            CountUnit.YEARS -> "سال"
            CountUnit.MONEY -> "تومان"
            CountUnit.ITEMS -> "تا"
        }
        return "$word $classifier"
    }

    fun jDate(year: Int, month: Int, day: Int, prose: Boolean = false): String {
        require(month in 1..12 && day in 1..31)
        return if (prose) "${digits(day.toLong())} ${months[month - 1]} ${digits(year.toLong())}"
        else "${digits(year.toLong())}/${digits(month.toLong()).padStart(2, '۰')}/${digits(day.toLong()).padStart(2, '۰')}"
    }

    fun isolate(latin: String): String = "$FSI$latin$PDI"

    /** Extended grapheme clusters, not UTF-16 units. */
    fun measure(text: String): Int {
        val iterator = BreakIterator.getCharacterInstance(Locale("fa"))
        iterator.setText(text)
        var count = 0
        var boundary = iterator.first()
        while (iterator.next().also { boundary = it } != BreakIterator.DONE) count++
        return count
    }

    fun normalize(text: String): String = text
        .replace('\u064A', '\u06CC') // Arabic yeh -> Persian yeh
        .replace('\u0643', '\u06A9') // Arabic kaf -> Persian kaf
        .map { ch -> if (ch in '\u0660'..'\u0669') (PERSIAN_ZERO + (ch - '\u0660')).toChar() else ch }
        .joinToString("")
        .replace(Regex("[ \\t]{2,}"), " ")
        .replace("می ", "می\u200C")
        .replace("نمی ", "نمی\u200C")
        .trim()

    fun hasPersianDigitsOnly(text: String): Boolean = text.none { it in '0'..'9' || it in '\u0660'..'\u0669' }

    private fun magnitude(value: Long): String {
        val abs = if (value < 0) -value else value
        return when {
            abs >= 1_000_000_000 -> "${wa((value / 10_000_000L))} میلیارد"
            abs >= 1_000_000 -> "${wa(value / 10_000L)} میلیون"
            abs >= 1_000 -> "${groupedDigits(value)}"
            else -> groupedDigits(value)
        }
    }

    private fun numberToWords(n: Long): String {
        if (n == 0L) return "صفر"
        if (n < 0) return "منفی ${numberToWords(-n)}"
        val units = arrayOf("", "یک", "دو", "سه", "چهار", "پنج", "شش", "هفت", "هشت", "نه")
        val teens = arrayOf("ده", "یازده", "دوازده", "سیزده", "چهارده", "پانزده", "شانزده", "هفده", "هجده", "نوزده")
        val tens = arrayOf("", "", "بیست", "سی", "چهل", "پنجاه", "شصت", "هفتاد", "هشتاد", "نود")
        val hundreds = arrayOf("", "یکصد", "دویست", "سیصد", "چهارصد", "پانصد", "ششصد", "هفتصد", "هشتصد", "نهصد")
        fun underThousand(value: Int): String {
            val parts = mutableListOf<String>()
            val h = value / 100
            val rest = value % 100
            if (h > 0) parts += hundreds[h]
            when {
                rest in 10..19 -> parts += teens[rest - 10]
                rest >= 20 -> {
                    parts += tens[rest / 10]
                    if (rest % 10 != 0) parts += units[rest % 10]
                }
                rest > 0 -> parts += units[rest]
            }
            return parts.joinToString(" و ")
        }
        val scales = listOf("", "هزار", "میلیون", "میلیارد", "هزار میلیارد")
        var value = n
        var group = 0
        val result = mutableListOf<String>()
        while (value > 0 && group < scales.size) {
            val part = (value % 1000).toInt()
            if (part != 0) result.add(0, listOf(underThousand(part), scales[group]).filter(String::isNotEmpty).joinToString(" "))
            value /= 1000
            group++
        }
        return result.joinToString(" و ")
    }
}

enum class CountUnit { PEOPLE, CHILDREN, YEARS, MONEY, ITEMS }
