package com.ptkdrake.valime.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MenuLanguageTest {
    @Test
    fun `explicit menu language wins over system locale`() {
        assertEquals("es", MenuLanguage.SPANISH.effectiveCode("en"))
        assertEquals("en", MenuLanguage.ENGLISH.effectiveCode("es"))
        assertEquals("vi", MenuLanguage.VIETNAMESE.effectiveCode("en"))
    }

    @Test
    fun `system menu language follows a translated system locale and falls back to English`() {
        assertEquals("es", MenuLanguage.SYSTEM.effectiveCode("es"))
        assertEquals("vi", MenuLanguage.SYSTEM.effectiveCode("vi"))
        assertEquals("en", MenuLanguage.SYSTEM.effectiveCode("de"))
    }

    @Test
    fun `only an explicit choice overrides the locale Android picks`() {
        assertNull(MenuLanguage.SYSTEM.localeTag)
        assertEquals("vi", MenuLanguage.VIETNAMESE.localeTag)
    }

    @Test
    fun `every stored choice reads back`() {
        MenuLanguage.entries.forEach { assertEquals(it, MenuLanguage.fromStored(it.storedValue)) }
    }
}
