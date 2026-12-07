package com.nickwoluff.fawoo.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.provider.Settings
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SystemProxySelector @Inject constructor(
    @ApplicationContext private val context: Context,
) : ProxySelector() {
    override fun select(uri: URI): List<Proxy> {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val proxyInfo = manager.activeNetwork
            ?.let(manager::getLinkProperties)
            ?.httpProxy

        if (proxyInfo != null && proxyInfo.port > 0 && proxyInfo.host.isNotBlank()) {
            return proxy(proxyInfo.host, proxyInfo.port)
        }

        val globalProxy = Settings.Global.getString(
            context.contentResolver,
            Settings.Global.HTTP_PROXY,
        )
        parseHttpProxy(globalProxy)?.let { endpoint ->
            return proxy(endpoint.host, endpoint.port)
        }
        return listOf(Proxy.NO_PROXY)
    }

    override fun connectFailed(uri: URI, sa: SocketAddress, ioe: IOException) = Unit

    private fun proxy(host: String, port: Int): List<Proxy> {
        Log.d(LOG_TAG, "Using HTTP proxy $host:$port")
        return listOf(
            Proxy(
                Proxy.Type.HTTP,
                InetSocketAddress.createUnresolved(host, port),
            ),
        )
    }

    private companion object {
        const val LOG_TAG = "FawooProxy"
    }
}

internal data class ProxyEndpoint(val host: String, val port: Int)

internal fun parseHttpProxy(value: String?): ProxyEndpoint? {
    val normalized = value.orEmpty().trim()
        .removePrefix("http://")
        .removePrefix("https://")
    if (normalized.isEmpty() || normalized == ":0") return null

    val separator = normalized.lastIndexOf(':')
    if (separator <= 0) return null
    val host = normalized.substring(0, separator).trim('[', ']')
    val port = normalized.substring(separator + 1).toIntOrNull() ?: return null
    return if (host.isNotBlank() && port > 0) ProxyEndpoint(host, port) else null
}
