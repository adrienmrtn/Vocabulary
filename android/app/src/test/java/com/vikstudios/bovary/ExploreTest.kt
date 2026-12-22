package com.vikstudios.bovary

import com.vikstudios.bovary.ui.explore.ExploreAuthor
import com.vikstudios.bovary.ui.explore.ExploreEra
import com.vikstudios.bovary.ui.explore.ExploreFilter
import com.vikstudios.bovary.ui.explore.SearchIndex
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class ExploreTest {
    @Test fun aSpeechGoesToTheEraOfItsYearInAnyScript() {
        mapOf(
            "Cicéron, 63 av. J.-C." to ExploreEra.ANTIQUITY,
            "을지문덕, 612년" to ExploreEra.MEDIEVAL,
            "Élisabeth Ire, 1588" to ExploreEra.MEDIEVAL,
            "ジョルジュ・ダントン、1792年" to ExploreEra.CLASSICAL,
            "Victor Hugo, 1849" to ExploreEra.NINETEENTH,
            "Martin Luther King, 1963" to ExploreEra.MODERN,
            "مارتن لوثر كينغ، ١٩٦٣" to ExploreEra.MODERN,
            // Before our era, although the year is over 500.
            "曹刿（《左传》），前684年" to ExploreEra.ANTIQUITY,
            "诸葛亮，227年" to ExploreEra.ANTIQUITY,
            "박제상, 5세기 초" to ExploreEra.UNDATED,
            "" to ExploreEra.UNDATED,
        ).forEach { (hand, era) -> assertEquals(hand, era, ExploreEra.of(hand)) }
    }

    @Test fun anAuthorIsTheBylineWithoutItsYear() {
        assertEquals("Voltaire", ExploreAuthor.of("Voltaire, 1759"))
        assertEquals("أبراهام لنكولن", ExploreAuthor.of("أبراهام لنكولن، 1863"))
        assertEquals("孔子", ExploreAuthor.of("孔子，《论语》"))
        assertEquals("Attribué à Louis XIV", ExploreAuthor.of("Attribué à Louis XIV"))
        assertEquals(", 1759", ExploreAuthor.of(", 1759"))
    }

    @Test fun authorsComeByNumberOfQuotationsThenByName() {
        assertEquals(listOf("Voltaire", "Hugo", "Sand"),
            ExploreAuthor.ranked(listOf("Sand, 1848", "Voltaire, 1759", "Hugo, 1862", "Voltaire, 1764")))
    }

    @Test fun aSearchForgetsCaseAndAccentsAndKeepsTheOrder() {
        val index = SearchIndex(listOf("Émotions", "Nature", "Démocratie"), Locale.FRENCH) { listOf(it) }
        assertEquals(listOf("Émotions", "Démocratie"), index.matching(" EMO"))
        assertEquals(index.items, index.matching("  "))
        assertEquals(emptyList<String>(), index.matching("xyz"))
    }

    @Test fun anUnknownSectionOpensTheWords() {
        assertEquals(ExploreFilter.QUOTES, ExploreFilter.of("quotes"))
        assertEquals(ExploreFilter.WORDS, ExploreFilter.of("curiosities"))
    }
}
