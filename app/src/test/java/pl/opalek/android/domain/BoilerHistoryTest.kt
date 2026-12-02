package pl.opalek.android.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoilerHistoryTest {
    @Test
    fun `save records added edited and cleared fields in the same revision`() {
        val previous = mapOf(
            BoilerField.BOILER to "Model demonstracyjny A",
            BoilerField.CONTROLLER to "Sterownik demonstracyjny",
            BoilerField.NOTES to "Stara uwaga",
        )
        val updated = mapOf(
            BoilerField.BOILER to "Model demonstracyjny B",
            BoilerField.CONTROLLER to "Sterownik demonstracyjny",
            BoilerField.FUEL to "Próbka testowa",
        )
        assertEquals(
            listOf(
                BoilerChange(BoilerField.BOILER, "Model demonstracyjny A", "Model demonstracyjny B"),
                BoilerChange(BoilerField.FUEL, null, "Próbka testowa"),
                BoilerChange(BoilerField.NOTES, "Stara uwaga", null),
            ),
            boilerChanges(previous, updated),
        )
    }

    @Test
    fun `whitespace alone is not a change and values can contain internal lines`() {
        val previous = mapOf(BoilerField.NOTES to "Pierwszy wiersz\nDrugi wiersz")
        val edited = mapOf(BoilerField.NOTES to " Pierwszy wiersz\nDrugi wiersz  ", BoilerField.FUEL to " ")
        val normalized = edited.normalizedBoilerFields()
        assertEquals(previous, normalized)
        assertTrue(boilerChanges(previous, normalized).isEmpty())
    }
}
