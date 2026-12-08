package com.nickwoluff.fawoo

import com.google.common.truth.Truth.assertThat
import com.nickwoluff.fawoo.data.network.FaRateLimit
import com.nickwoluff.fawoo.data.network.FaRateLimitedException
import java.net.InetAddress
import java.net.Proxy
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertThrows
import org.junit.Test

class FaRateLimitTest {
    private var elapsed = 0L
    private var wall = 1_767_225_600_000L
    private val stored = mutableMapOf<String, Long>()

    private fun gate() = FaRateLimit({ elapsed }, { wall }, { stored[it] ?: 0 }, { key, deadline -> stored[key] = deadline })

    private fun advance(millis: Long) {
        elapsed += millis
        wall += millis
    }

    @Test
    fun statusEndpointHasAnIndependentCooldown() {
        val gate = gate()
        gate.recordTooManyRequests("www.furaffinity.net", "75")
        assertThat(gate.remainingMillis("status.furaffinity.net")).isEqualTo(0)
        advance(1_000)
        gate.recordTooManyRequests("status.furaffinity.net", "90")
        assertThat(gate().remainingMillis("www.furaffinity.net")).isEqualTo(74_000)
        assertThat(gate().remainingMillis("status.furaffinity.net")).isEqualTo(90_000)
    }

    @Test
    fun rateLimitPausesSiteAndMediaAcrossClientsAndSurvivesRestart() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After", "75"))
            server.enqueue(MockResponse().setBody("OK"))
            val gate = gate()
            val client = OkHttpClient.Builder()
                .proxy(Proxy.NO_PROXY)
                .dns(object : Dns {
                    override fun lookup(hostname: String): List<InetAddress> = listOf(InetAddress.getLoopbackAddress())
                })
                .addNetworkInterceptor(gate::interceptExchange)
                .build()
            fun get(host: String) = client.newCall(
                Request.Builder().url(server.url("/test").newBuilder().host(host).build()).build(),
            ).execute()

            assertThrows(FaRateLimitedException::class.java) { get("www.furaffinity.net").close() }
            assertThrows(FaRateLimitedException::class.java) { get("t.furaffinity.net").close() }
            assertThat(server.requestCount).isEqualTo(1)
            assertThat(gate().remainingMillis("a.furaffinity.net")).isEqualTo(75_000)
            assertThat(gate.remainingMillis("example.org")).isEqualTo(0)
            advance(75_000)
            get("t.furaffinity.net").use { assertThat(it.code).isEqualTo(200) }
            gate.recordTooManyRequests("www.furaffinity.net", null)
            assertThat(gate.remainingMillis("www.furaffinity.net")).isEqualTo(30_000)
        }
    }

    @Test
    fun simultaneous429sDoNotMultiplyDelayButConsecutiveAttemptsBackOff() {
        val gate = gate()
        gate.recordTooManyRequests("t.furaffinity.net", null)
        advance(1_000)
        gate.recordTooManyRequests("a.furaffinity.net", null)
        assertThat(gate.remainingMillis("www.furaffinity.net")).isEqualTo(29_000)
        advance(29_000)
        gate.recordTooManyRequests("www.furaffinity.net", "invalid")
        assertThat(gate.remainingMillis("www.furaffinity.net")).isEqualTo(60_000)
    }

    @Test
    fun honorsHttpDateAndIgnoresNonFaDomains() {
        val gate = gate()
        gate.recordTooManyRequests("notfuraffinity.net", "120")
        assertThat(gate.remainingMillis("furaffinity.net")).isEqualTo(0)
        gate.recordTooManyRequests("furaffinity.net", "Thu, 1 Jan 2026 00:02:00 GMT")
        assertThat(gate.remainingMillis("t.furaffinity.net")).isEqualTo(120_000)
    }
}
