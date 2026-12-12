package dev.kalle.training

import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

class LanguageTest {
    private val original = Locale.getDefault()

    @After fun reset() {
        Locale.setDefault(original)
        AppLanguage.restore(null)
    }

    @Test fun englishIsDefaultEvenOnSwedishDevicesAndSwitchingPreservesData() {
        Locale.setDefault(Locale.forLanguageTag("sv-SE"))
        AppLanguage.restore(null)
        assertEquals(Locale.UK, AppLanguage.locale)

        val book = Book()
        val bench = book.exercises.first()
        val before = Codec.encode(book)
        assertEquals("Bench press", bench.displayName)
        AppLanguage.restore("sv")
        assertEquals("Bänkpress", bench.displayName)
        assertEquals("My press", bench.copy(name = "My press").displayName)
        assertEquals("Bench press", bench.copy(id = "custom").displayName)
        assertEquals("Rygg", categoryLabel("Back"))
        assertEquals("Övningar", tabLabel("Exercises"))
        assertEquals("17,5", "17.5".decimalLabel())
        assertEquals(before, Codec.encode(book))
        AppLanguage.restore("en")
        assertEquals("Bench press", bench.displayName)
    }
}
