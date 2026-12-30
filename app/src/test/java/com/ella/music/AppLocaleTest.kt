package com.ella.music

import com.ella.music.data.SettingsManager
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLocaleTest {
    @Test
    fun systemLanguageUsesFirstSupportedLocaleFromOrderedPreferences() {
        val locale = resolveHalcyonLocale(
            SettingsManager.APP_LANGUAGE_SYSTEM,
            listOf(Locale.forLanguageTag("es-MX"), Locale.forLanguageTag("en-GB"))
        )

        assertEquals("en", locale.language)
    }

    @Test
    fun unsupportedSystemLanguageFallsBackToEnglishInsteadOfBaseChinese() {
        val locale = resolveHalcyonLocale(
            SettingsManager.APP_LANGUAGE_SYSTEM,
            listOf(Locale.forLanguageTag("es-MX"), Locale.forLanguageTag("th-TH"))
        )

        assertEquals(Locale.ENGLISH, locale)
    }

    @Test
    fun systemChineseVariantResolvesToSimplifiedChinese() {
        val locale = resolveHalcyonLocale(
            SettingsManager.APP_LANGUAGE_SYSTEM,
            listOf(Locale.forLanguageTag("zh-Hant-HK"))
        )

        assertEquals(Locale.SIMPLIFIED_CHINESE, locale)
    }

    @Test
    fun explicitInAppChoiceOverridesDeviceLanguages() {
        val english = resolveHalcyonLocale(
            SettingsManager.APP_LANGUAGE_EN,
            listOf(Locale.SIMPLIFIED_CHINESE, Locale.ENGLISH)
        )
        val chinese = resolveHalcyonLocale(
            SettingsManager.APP_LANGUAGE_ZH_CN,
            listOf(Locale.ENGLISH)
        )

        assertEquals(Locale.ENGLISH, english)
        assertEquals(Locale.SIMPLIFIED_CHINESE, chinese)
    }
}
