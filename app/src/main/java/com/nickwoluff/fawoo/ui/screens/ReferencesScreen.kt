package com.nickwoluff.fawoo.ui.screens

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.ui.navigation.openInBrowser

private data class Reference(
    val name: String,
    val authorAndLicense: String,
    val url: String,
    val includesUpstreamNotice: Boolean = false,
)

private val components = listOf(
    Reference("Jetpack Compose", "Google · Apache-2.0", "https://developer.android.com/jetpack/compose"),
    Reference("Material 3 Expressive", "Google · Apache-2.0", "https://github.com/androidx/androidx/tree/androidx-main/compose/material3"),
    Reference("Material Symbols Outlined (Pets)", "Google · Apache-2.0", "https://github.com/google/material-design-icons"),
    Reference("AndroidX", "Google · Apache-2.0", "https://github.com/androidx/androidx"),
    Reference("Kotlin / kotlinx", "JetBrains · Apache-2.0", "https://github.com/JetBrains/kotlin"),
    Reference("Hilt / Dagger", "Google · Apache-2.0", "https://github.com/google/dagger"),
    Reference("OkHttp / Okio", "Square · Apache-2.0", "https://square.github.io/okhttp/"),
    Reference("Coil", "Coil Contributors · Apache-2.0", "https://github.com/coil-kt/coil"),
    Reference("jsoup", "Jonathan Hedley · MIT", "https://jsoup.org/license"),
    Reference("MaterialKolor Material Color Utilities", "Jordon de Hoog · MIT", "https://github.com/jordond/MaterialKolor", includesUpstreamNotice = true),
)

@Composable
internal fun ReferencesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    SettingsPage(R.string.about_references, onBack) {
        SettingsTextBlock { Text(stringResource(R.string.references_intro)) }
        SettingsSection(stringResource(R.string.references_components)) {
            components.forEach { component ->
                SettingsActionRow(
                    title = component.name,
                    subtitle = if (component.includesUpstreamNotice) {
                        "${component.authorAndLicense} · ${stringResource(R.string.references_upstream_apache)}"
                    } else component.authorAndLicense,
                    onClick = { context.openInBrowser(component.url) },
                )
            }
        }
    }
}
