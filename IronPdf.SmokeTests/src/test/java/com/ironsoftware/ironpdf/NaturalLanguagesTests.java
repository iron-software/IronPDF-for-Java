package com.ironsoftware.ironpdf;

import com.ironsoftware.ironpdf.internal.staticapi.LanguageTagValidator;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.stream.IntStream;

/**
 * PDF-2312 / PDF-1531: NaturalLanguages values and the BCP-47 language tag check. No IronPdfEngine needed.
 */
public class NaturalLanguagesTests {

    // The values are the wire contract shared with IronPdf (.NET) and IronPdfEngine; they must never move.
    @ParameterizedTest
    @CsvSource({
            "Norwegian,260", "NorwegianBokmal,261", "NorwegianNynorsk,262", "Polish,263", "Japanese,264",
            "Russian,265", "Vietnamese,266", "Burmese,267", "Thai,268", "Hebrew,269", "Ukrainian,270", "Hindi,271",
            "Norwegian_Norway,272", "NorwegianBokmal_Norway,273", "NorwegianNynorsk_Norway,274", "Polish_Poland,275",
            "Japanese_Japan,276", "Russian_Belarus,277", "Russian_Kazakhstan,278", "Russian_Kyrgyzstan,279",
            "Russian_Moldova,280", "Russian_Russia,281", "Russian_Ukraine,282", "Vietnamese_Vietnam,283",
            "Burmese_Myanmar,284", "Thai_Thailand,285", "Hebrew_Israel,286", "Ukrainian_Ukraine,287", "Hindi_India,288"
    })
    public final void NewNaturalLanguage_HasStableValue(String name, int value) {
        Assertions.assertEquals(value, NaturalLanguages.valueOf(name).getValue());
    }

    @Test
    public final void NaturalLanguages_ValuesRunOneTo288WithNoGaps() {
        int[] values = Arrays.stream(NaturalLanguages.values()).mapToInt(NaturalLanguages::getValue).sorted().toArray();
        Assertions.assertArrayEquals(IntStream.rangeClosed(1, 288).toArray(), values);
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "nb-NO", "NB-no", "pl", "fil", "zh-Hant-TW", "sr-Latn-RS", "es-419", "zh-yue-HK",
            "de-CH-1901", "sl-rozaj-biske", "en-US-u-ca-gregory", "en-x-custom", "x-whatever"})
    public final void LanguageTag_WellFormed_IsAccepted(String tag) {
        Assertions.assertTrue(LanguageTagValidator.isWellFormed(tag));
        Assertions.assertEquals(tag, LanguageTagValidator.validate(tag));
    }

    @Test
    public final void LanguageTag_SurroundingWhiteSpace_IsTrimmed() {
        Assertions.assertEquals("nb-NO", LanguageTagValidator.validate("  nb-NO \t"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "e", "toolonglanguage", "en_US", "en-", "-en", "en--US", "en-USA1", "nb NO",
            "en-US-x", "i-klingon", "fr)/Lang(en", "日本語",
            // Language names have 4+ letter primary subtags, which no registered language uses.
            "Polish", "English", "Thai", " thai ", "Japanese", "abcd"})
    public final void LanguageTag_Malformed_IsRejected(String tag) {
        Assertions.assertFalse(LanguageTagValidator.isWellFormed(tag));
        Assertions.assertThrows(IllegalArgumentException.class, () -> LanguageTagValidator.validate(tag));
    }
}
