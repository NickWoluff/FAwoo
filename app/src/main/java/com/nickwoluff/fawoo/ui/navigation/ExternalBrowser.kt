package com.nickwoluff.fawoo.ui.navigation

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

internal fun Context.openInBrowser(url: String) {
    val uri = Uri.parse(url)
    if (uri.scheme != "https" && uri.scheme != "http") return

    val browser = Intent(Intent.ACTION_VIEW, uri).apply {
        selector = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER)
    }
    try {
        startActivity(browser)
    } catch (_: ActivityNotFoundException) {
        // 部分设备未安装可处理网页的浏览器，保留当前页面。
    }
}
