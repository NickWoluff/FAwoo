package com.nickwoluff.fawoo.data.network

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.webkit.CookieManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONArray
import org.json.JSONObject

@Singleton
class CookieStore @Inject constructor(
    @ApplicationContext context: Context,
) : CookieJar {
    private val preferences = context.getSharedPreferences("faw_secure_session", Context.MODE_PRIVATE)
    private val cookies = ConcurrentHashMap<String, Cookie>()
    private val lock = Any()

    init {
        loadCookies()
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val expired = cookies.values.filter { it.expiresAt < now }
        expired.forEach { cookies.remove(key(it)) }
        if (expired.isNotEmpty()) persist()
        val stored = cookies.values.filter { it.matches(url) }
        if (url.host != FA_ORIGIN.toHttpUrl().host || !url.isHttps) return stored
        val webManaged = preferences.getStringSet(KEY_NEWS_COOKIES, emptySet()).orEmpty()
        if (webManaged.isEmpty()) return stored
        // 由 WebView 按官网设置的域名、路径和有效期判断 Cookie 是否可用。
        val active = readWebCookies(CookieManager.getInstance(), url.toString())
        return stored.filterNot { it.name in webManaged } + webManaged.mapNotNull { name ->
            active[name]?.let { value -> Cookie.parse(url, "$name=$value; Secure") }
        }
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (!isFaHost(url.host)) return
        synchronized(lock) {
            val signedIn = hasSession()
            var changed = false
            cookies.forEach { cookie ->
                if (!signedIn && (cookie.name == "a" || cookie.name == "b")) return@forEach
                val existing = this.cookies.put(key(cookie), cookie)
                changed = changed || existing != cookie
            }
            if (changed) persist()
        }
    }

    fun replace(cookies: List<Cookie>) {
        synchronized(lock) {
            this.cookies.clear()
            cookies.filter { isFaHost(it.domain) }.forEach {
                this.cookies[key(it)] = it
            }
            persist()
        }
    }

    fun hasSession(): Boolean = synchronized(lock) {
        val now = System.currentTimeMillis()
        val valid = cookies.values.filter { it.value.isNotBlank() && it.expiresAt > now }
        valid.any { it.name == "a" } && valid.any { it.name == "b" }
    }

    fun currentUsername(): String? = preferences.getString(KEY_USERNAME, null)?.takeIf { it.isNotBlank() }

    fun currentAvatarUrl(): String = preferences.getString(KEY_AVATAR_URL, "").orEmpty()

    fun currentDisplayName(): String = preferences.getString(KEY_DISPLAY_NAME, "").orEmpty()

    fun currentHasFaPlus(): Boolean = preferences.getBoolean(KEY_FA_PLUS, false)

    fun setCurrentHasFaPlus(value: Boolean) {
        preferences.edit().putBoolean(KEY_FA_PLUS, value).apply()
    }

    fun setCurrentDisplayName(name: String) {
        preferences.edit().putString(KEY_DISPLAY_NAME, name).apply()
    }

    fun setCurrentAvatarUrl(url: String) {
        preferences.edit().putString(KEY_AVATAR_URL, url).apply()
    }

    fun webUserAgent(): String? = preferences.getString(KEY_WEB_USER_AGENT, null)

    fun setWebUserAgent(userAgent: String) {
        preferences.edit().putString(KEY_WEB_USER_AGENT, userAgent).apply()
    }

    fun setCurrentUsername(username: String?) {
        preferences.edit().apply {
            if (!username.equals(currentUsername(), ignoreCase = true)) {
                remove(KEY_AVATAR_URL)
                remove(KEY_DISPLAY_NAME)
                remove(KEY_FA_PLUS)
            }
            putString(KEY_USERNAME, username)
        }.apply()
    }

    fun clear() {
        synchronized(lock) {
            cookies.clear()
            preferences.edit().clear().commit()
        }
    }

    fun syncFromWebView(manager: CookieManager) {
        val header = manager.getCookie(FA_ORIGIN).orEmpty()
        if (header.isBlank()) return

        val synced = header.split(';').mapNotNull { part ->
            val trimmed = part.trim()
            val separator = trimmed.indexOf('=')
            if (separator <= 0) return@mapNotNull null
            val name = trimmed.substring(0, separator)
            val value = trimmed.substring(separator + 1)
            runCatching {
                Cookie.Builder()
                    .name(name)
                    .value(value)
                    .hostOnlyDomain("www.furaffinity.net")
                    .path("/")
                    .secure()
                    .build()
            }.getOrNull()
        }
        if (synced.isNotEmpty()) replace(synced)
    }

    fun applyToWebView(manager: CookieManager) {
        manager.setAcceptCookie(true)
        val webManaged = preferences.getStringSet(KEY_NEWS_COOKIES, emptySet()).orEmpty()
        cookies.values.filterNot { it.name in webManaged }.forEach { cookie ->
            manager.setCookie(FA_ORIGIN, "${cookie.name}=${cookie.value}; Path=/; Secure; SameSite=Lax")
        }
        manager.flush()
    }

    fun readWebCookies(manager: CookieManager, url: String): Map<String, String> =
        manager.getCookie(url).orEmpty().split(';').mapNotNull { part ->
            val trimmed = part.trim()
            trimmed.substringBefore('=').takeIf { it.isNotBlank() && '=' in trimmed }
                ?.let { it to trimmed.substringAfter('=') }
        }.toMap()

    fun syncNewsCookies(before: Map<String, String>, after: Map<String, String>) {
        val changed = (before.keys + after.keys).filter { name ->
            name !in setOf("a", "b") && !name.startsWith("cf_") && !name.startsWith("__") &&
                before[name] != after[name]
        }
        if (changed.isEmpty()) return
        synchronized(lock) {
            val previous = preferences.getStringSet(KEY_NEWS_COOKIES, emptySet()).orEmpty()
            preferences.edit().putStringSet(KEY_NEWS_COOKIES, previous + changed).apply()
        }
    }

    private fun isFaHost(host: String): Boolean =
        host == "furaffinity.net" || host.endsWith(".furaffinity.net")

    private fun key(cookie: Cookie): String = "${cookie.name}|${cookie.domain}|${cookie.path}"

    private fun persist() {
        synchronized(lock) {
            val json = JSONArray()
            cookies.values.forEach { cookie ->
                json.put(
                    JSONObject()
                        .put("name", cookie.name)
                        .put("value", cookie.value)
                        .put("domain", cookie.domain)
                        .put("path", cookie.path)
                        .put("expiresAt", cookie.expiresAt)
                        .put("secure", cookie.secure)
                        .put("httpOnly", cookie.httpOnly)
                        .put("hostOnly", cookie.hostOnly),
                )
            }
            val encrypted = encrypt(json.toString())
            preferences.edit().putString(KEY_COOKIES, encrypted).apply()
        }
    }

    private fun loadCookies() {
        val encrypted = preferences.getString(KEY_COOKIES, null) ?: return
        val payload = runCatching { decrypt(encrypted) }.getOrNull() ?: return
        val loaded = runCatching {
            val array = JSONArray(payload)
            for (index in 0 until array.length()) {
                val json = array.getJSONObject(index)
                val builder = Cookie.Builder()
                    .name(json.getString("name"))
                    .value(json.getString("value"))
                    .path(json.optString("path", "/"))
                    .expiresAt(json.optLong("expiresAt", Long.MAX_VALUE))
                val domain = json.getString("domain")
                if (json.optBoolean("hostOnly", true)) builder.hostOnlyDomain(domain) else builder.domain(domain)
                if (json.optBoolean("secure", true)) builder.secure()
                if (json.optBoolean("httpOnly", false)) builder.httpOnly()
                val cookie = builder.build()
                cookies[key(cookie)] = cookie
            }
        }
        if (loaded.isFailure) {
            cookies.clear()
            preferences.edit().remove(KEY_COOKIES).apply()
        }
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
    }

    private fun decrypt(payload: String): String {
        val (iv, encrypted) = payload.split(':', limit = 2)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            key(),
            GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)),
        )
        return cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP)).toString(Charsets.UTF_8)
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
            generateKey()
        }
    }

    private companion object {
        const val KEY_COOKIES = "cookies"
        const val KEY_DISPLAY_NAME = "display_name"
        const val KEY_FA_PLUS = "fa_plus"
        const val KEY_NEWS_COOKIES = "news_web_cookies"
        const val KEY_AVATAR_URL = "avatar_url"
        const val KEY_USERNAME = "username"
        const val KEY_WEB_USER_AGENT = "web_user_agent"
        const val KEY_ALIAS = "faw_cookie_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val FA_ORIGIN = "https://www.furaffinity.net"
    }
}
