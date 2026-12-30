package com.vikstudios.bovary

import androidx.compose.ui.text.LinkAnnotation
import com.vikstudios.bovary.data.AppLanguage
import com.vikstudios.bovary.data.Atlas
import com.vikstudios.bovary.data.Catalog
import com.vikstudios.bovary.data.Glossary
import com.vikstudios.bovary.data.GlossaryEntry
import com.vikstudios.bovary.data.GlossaryMatcher
import com.vikstudios.bovary.data.PlaceProjection
import com.vikstudios.bovary.data.Translations
import com.vikstudios.bovary.ui.components.LessonText
import com.vikstudios.bovary.ui.components.link
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GlossaryTest {
    private fun entry(vararg terms: String) = GlossaryEntry(terms.toList(), terms.first(), "…")

    /** The passages found, in the order of the text. */
    private fun found(text: String, code: String, vararg entries: GlossaryEntry) =
        GlossaryMatcher(entries.toList(), code).matches(text).map { text.substring(it.start, it.end) }

    @After fun reset() = Translations.use(AppLanguage.ENGLISH, emptyMap())

    @Test fun theLongestTermWinsAndAnEntryIsLinkedOnce() {
        val game = entry("quilles", "jeu de quilles")
        assertEquals(listOf("jeu de quilles"), found("Au jeu de quilles, neuf quilles.", "fr", game))
        assertEquals(listOf("jeu de quilles", "quilles"), found("Au jeu de quilles, neuf quilles.", "fr", entry("quilles"), entry("jeu de quilles")))
        assertEquals(listOf("quilles"), found("Neuf quilles.", "fr", game))
    }

    @Test fun aTermIsNeverAPieceOfAWord() {
        val region = entry("Berry")
        assertEquals(emptyList<String>(), found("Les Berrychons, le Haut-xBerry et Berry2", "fr", region))
        assertEquals(listOf("Berry"), found("Berrychon, à la façon du Berry.", "fr", region))
        assertEquals(listOf("Berry"), found("l’accent « Berry »", "fr", region))
        // The case tells the region from the fruit.
        assertEquals(emptyList<String>(), found("a berry", "en", region))
    }

    @Test fun scriptsWithoutSpacesNeedNoneAndKoreanKeepsItsParticles() {
        assertEquals(listOf("江戸時代"), found("これは江戸時代の遊びです", "ja", entry("江戸", "江戸時代")))
        assertEquals(listOf("长安"), found("他住在长安城里", "zh-Hans", entry("长安")))
        assertEquals(listOf("長安"), found("他住在長安城裡", "zh-Hant", entry("長安")))
        assertEquals(listOf("한양"), found("그는 한양에서 살았다", "ko", entry("한양")))
        assertEquals(emptyList<String>(), found("북한양식", "ko", entry("한양")))
    }

    @Test fun linksAreLaidOverTheStyledText() {
        Glossary.use("en", listOf(entry("Berry"), entry("nine pins")))
        val text = Glossary.link(LessonText.styled("In **Berry**, they play nine pins."))
        assertEquals("In Berry, they play nine pins.", text.text)
        val links = text.getLinkAnnotations(0, text.length)
        assertEquals(listOf("bovary-note:0" to "Berry", "bovary-note:1" to "nine pins"),
            links.map { (it.item as LinkAnnotation.Url).url to text.text.substring(it.start, it.end) })
        assertTrue(text.spanStyles.isNotEmpty())
        assertFalse(Glossary.hasTerm("Nothing here"))
    }

    @Test fun aLanguageWithoutAFileUnderlinesNothing() {
        Translations.use(AppLanguage.DANISH, emptyMap())
        assertEquals("Berry", Glossary.link("Berry").text)
        assertFalse(Glossary.hasTerm("Berry"))
    }

    @Test fun aPlaceIsReadWithItsMap() {
        val place = Catalog.json.decodeFromString<List<GlossaryEntry>>("""[{"terms":["Berry"],"title":"Le Berry","text":"…",
            "map":{"lat":46.95,"lon":2.05,"radius_km":70,"span_km":950,"label":"Berry"}}]""").single().map!!
        assertEquals(70.0, place.radiusKm, 0.0)
        val view = PlaceProjection(place.lat, place.lon, place.spanKm, 950f, 700f)
        assertEquals(1f, view.pixelsPerKm, 0.001f)
        assertEquals(475f, view.x(2.05f), 0.01f)
        assertEquals(350f, view.y(46.95f), 0.01f)
        // North is up, and Paris is about 210 km from there.
        assertEquals(140f, view.y(48.85f), 5f)
    }

    @Test fun theAtlasKnowsTheCountryOfAPlace() {
        val atlas = File("src/main/assets/atlas.bin").inputStream().use(Atlas::read)
        assertEquals("FR", atlas.countryAt(46.95, 2.05))
        assertEquals("JP", atlas.countryAt(35.0, 135.75))
        assertEquals("LS", atlas.countryAt(-29.4, 27.8))
        // On both sides of the date line.
        assertEquals("RU", atlas.countryAt(67.5, 178.0))
        assertEquals("RU", atlas.countryAt(66.0, -173.0))
        assertNull(atlas.countryAt(45.0, -30.0))
        assertEquals("France", Atlas.countryName("FR", java.util.Locale.FRENCH))
    }
}
