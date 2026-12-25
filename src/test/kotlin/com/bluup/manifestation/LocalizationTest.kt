package com.bluup.manifestation

import com.google.gson.JsonParser
import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class LocalizationTest {
    @Test
    fun bookPagesUseTranslationKeys() {
        val translations = translations("en_us")
        val entries = File("src/main/resources/assets/hexcasting/patchouli_books/thehexbook/en_us/entries/manifestation")
            .walkTopDown().filter { it.extension == "json" }.toList()
        assertTrue(entries.isNotEmpty(), "Missing Patchouli entries")
        for (file in entries) {
            val entry = JsonParser.parseString(file.readText()).asJsonObject
            val pages = entry.getAsJsonArray("pages").map { it.asJsonObject }
            for (section in pages + entry) {
                for (field in listOf("name", "title", "text")) {
                    val key = section.get(field)?.asString ?: continue
                    assertTrue(key in translations, "${file.name}: $field = $key")
                }
            }
        }
    }

    private fun translations(locale: String): Map<String, String> {
        val path = "/assets/manifestation/lang/$locale.json"
        return requireNotNull(javaClass.getResourceAsStream(path)) { path }.bufferedReader().use { reader ->
            JsonParser.parseReader(reader).asJsonObject.entrySet().associate { it.key to it.value.asString }
        }
    }

    @Test
    fun russianPreservesKeysAndFormatArguments() {
        val english = translations("en_us")
        val russian = translations("ru_ru")
        assertEquals(english.keys, russian.keys)
        val placeholder = Regex("%(?:%|(?:[0-9]+\\$)?[sd])")
        fun arguments(text: String) = placeholder.findAll(text).map { it.value }.sorted().toList()
        for ((key, original) in english) {
            val translated = russian.getValue(key)
            assertTrue(translated.isNotBlank(), key)
            assertEquals(arguments(original), arguments(translated), key)
        }
    }
}
