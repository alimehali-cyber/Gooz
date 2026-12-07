package ir.ananas.text

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FaTest {
    @Test fun formatsPersianDigitsAndGrouping() {
        assertEquals("۱۴۰۵", Fa.digits(1405))
        assertEquals("۱٬۲۳۴٬۵۶۷", Fa.groupedDigits(1_234_567))
        assertEquals("−۱٬۲۳۴٬۵۶۷", Fa.groupedDigits(-1_234_567))
        assertEquals("۱۴۰۵/۰۹/۱۶", Fa.jDate(1405, 9, 16))
    }

    @Test fun formatsCentWaWithoutInventingToman() {
        assertEquals("۰٫۵", Fa.wa(49))
        assertEquals("۳۲ واحد", Fa.money(3_200, 1405))
    }

    @Test fun normalizesArabicLettersAndDigits() {
        assertEquals("می\u200Cروم، کتاب فارسی", Fa.normalize("می روم، كتاب فارسي"))
        assertTrue(Fa.hasPersianDigitsOnly("سال ۱۴۰۵"))
        assertFalse(Fa.hasPersianDigitsOnly("year 1405"))
    }

    @Test fun numberWordsContainNoDigits() {
        assertEquals("هفت سالگی", Fa.ageWords(7))
        val words = Fa.countWords(1_245, CountUnit.PEOPLE)
        assertTrue(words.contains("نفر"))
        assertTrue(words.none { it in '0'..'9' || it in '\u06F0'..'\u06F9' })
    }
}
