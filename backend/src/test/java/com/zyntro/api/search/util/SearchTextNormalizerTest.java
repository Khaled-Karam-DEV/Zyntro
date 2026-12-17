package com.zyntro.api.search.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SearchTextNormalizerTest {

    @Test
    void normalizesArabicFormsDiacriticsTatweelAndEasternDigits() {
        String raw = "  أَبْل آيْفُون ١٦ بِــرُو إِصْدار ٢٠٢٦  ";
        String normalized = SearchTextNormalizer.normalizeDocumentText(raw);
        assertEquals("ابل ايفون 16 برو اصدار 2026", normalized);

        assertEquals("شاشه ذكيه", SearchTextNormalizer.normalizeDocumentText("شاشة ذكية"));
        assertEquals("مستشفي ال جي", SearchTextNormalizer.normalizeDocumentText("مستشفى إل جي"));
        assertEquals("0123456789", SearchTextNormalizer.normalizeDocumentText("۰۱۲۳۴۵۶۷۸۹"));
    }

    @Test
    void sanitizesAndCapsUserQueryAt100Characters() {
        String longInput = "a".repeat(140) + "\r\n\t";
        String sanitized = SearchTextNormalizer.sanitizeRawQuery(longInput);
        assertEquals(100, sanitized.length());
        assertEquals("a".repeat(100), sanitized);

        String normalizedQuery = SearchTextNormalizer.normalizeQueryForSearch("  آيفون\u0000 ١٦   برو  ");
        assertEquals("ايفون 16 برو", normalizedQuery);
    }

    @Test
    void escapesTypesenseFilterValuesAndStripsHtmlInPlainText() {
        assertEquals("`abc \\`def\\` \\\\ ghi`", SearchTextNormalizer.escapeFilterValue("abc `def` \\ ghi\n"));
        assertEquals("Apple iPhone 16 Pro", SearchTextNormalizer.toPlainText("<mark>Apple</mark> iPhone <b>16</b> Pro"));
    }

    @Test
    void synonymsCatalogCoversCoreBilingualElectronicsTerms() {
        var map = SearchSynonyms.asNormalizedMap();
        assertTrue(map.get("syn-iphone").contains("iphone"));
        assertTrue(map.get("syn-iphone").contains("ايفون"));
        assertTrue(map.get("syn-tv").contains("تلفزيون"));
        assertTrue(map.get("syn-tv").contains("شاشه"));
        assertTrue(map.get("syn-ps5").contains("بلايستيشن 5"));
        assertTrue(map.get("syn-fridge").contains("ثلاجه"));
        assertTrue(map.get("syn-earbuds").contains("سماعات"));
        assertFalse(SearchSynonyms.all().isEmpty());
    }
}
