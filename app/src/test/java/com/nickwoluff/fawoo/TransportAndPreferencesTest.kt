package com.nickwoluff.fawoo

import com.google.common.truth.Truth.assertThat
import com.nickwoluff.fawoo.data.network.FaHttpResponse
import com.nickwoluff.fawoo.data.network.parseHttpProxy
import com.nickwoluff.fawoo.data.preferences.ThemePreferences
import com.nickwoluff.fawoo.data.preferences.ThemeMode
import com.nickwoluff.fawoo.data.preferences.AccentColor
import com.nickwoluff.fawoo.ui.theme.classicColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Test

class TransportAndPreferencesTest {
    @Test
    fun `dynamic color is disabled by default`() {
        assertThat(ThemePreferences().dynamicColor).isFalse()
    }

    @Test
    fun classicPaletteUsesRequestedAccentOnUntintedBackgrounds() {
        val preferences = ThemePreferences()
        assertThat(preferences.themeMode).isEqualTo(ThemeMode.DARK)
        assertThat(preferences.accent).isEqualTo(AccentColor.CLASSIC)
        val dark = classicColorScheme(dark = true)
        val light = classicColorScheme(dark = false)
        assertThat(dark.surface).isEqualTo(Color(0xFF141414))
        assertThat(dark.background).isEqualTo(Color(0xFF141414))
        assertThat(light.surface).isEqualTo(Color.White)
        assertThat(light.background).isEqualTo(Color.White)
        assertThat(dark.onSurface).isEqualTo(Color.White)
        assertThat(light.onSurface).isEqualTo(Color.Black)
        assertThat(dark.primary).isEqualTo(Color(0xFFFFA428))
        assertThat(light.primary).isEqualTo(dark.primary)
        assertThat(light.surfaceTint).isEqualTo(Color.Transparent)
    }

    @Test
    fun `cloudflare challenge requires a challenge header or interstitial`() {
        val forbidden = response(statusCode = 403, body = "blocked")
        val rateLimited = response(statusCode = 429, body = "too many requests")
        val challenged = forbidden.copy(cfMitigated = "challenge")
        val interstitial = response(
            statusCode = 200,
            body = "<title>Just a moment...</title><div id=\"cf-chl-widget\"></div>",
        )
        val normal = response(statusCode = 200, body = "<title>Fur Affinity</title>")

        assertThat(forbidden.isCloudflareChallenge).isFalse()
        assertThat(rateLimited.isCloudflareChallenge).isFalse()
        assertThat(challenged.isCloudflareChallenge).isTrue()
        assertThat(interstitial.isCloudflareChallenge).isTrue()
        assertThat(normal.isCloudflareChallenge).isFalse()
    }

    @Test
    fun `parses Android global proxy values`() {
        assertThat(parseHttpProxy("10.0.2.2:7898")).isEqualTo(
            com.nickwoluff.fawoo.data.network.ProxyEndpoint("10.0.2.2", 7898),
        )
        assertThat(parseHttpProxy("http://127.0.0.1:8080")?.port).isEqualTo(8080)
        assertThat(parseHttpProxy(":0")).isNull()
        assertThat(parseHttpProxy(null)).isNull()
    }

    private fun response(statusCode: Int, body: String) = FaHttpResponse(
        requestedUrl = "https://www.furaffinity.net/",
        finalUrl = "https://www.furaffinity.net/",
        statusCode = statusCode,
        body = body,
        contentType = "text/html",
    )
}
