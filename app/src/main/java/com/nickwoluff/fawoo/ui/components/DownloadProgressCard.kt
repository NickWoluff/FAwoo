package com.nickwoluff.fawoo.ui.components

import android.text.format.Formatter
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.nickwoluff.fawoo.R
import com.nickwoluff.fawoo.ui.DownloadStatus

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DownloadProgressCard(status: DownloadStatus?, modifier: Modifier = Modifier) {
    val motion = MaterialTheme.motionScheme
    val effects = motion.fastEffectsSpec<Float>()
    val spatial = motion.fastSpatialSpec<Float>()
    var lastVisible by remember { mutableStateOf(status) }
    SideEffect { if (status != null) lastVisible = status }
    AnimatedVisibility(
        visible = status != null,
        modifier = modifier,
        enter = fadeIn(effects) + scaleIn(spatial, initialScale = 0.8f),
        exit = fadeOut(effects) + scaleOut(spatial, targetScale = 0.8f),
    ) {
        val shown = status ?: lastVisible ?: return@AnimatedVisibility
        val failed = shown.title == R.string.download_failed
        val containerColor by animateColorAsState(
            if (failed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            motion.fastEffectsSpec(),
            label = "下载提示背景",
        )
        val contentColor by animateColorAsState(
            if (failed) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
            motion.fastEffectsSpec(),
            label = "下载提示内容颜色",
        )
        Card(
            modifier = Modifier.widthIn(max = 440.dp),
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(
                containerColor = containerColor,
                contentColor = contentColor,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        ) {
            AnimatedContent(
                targetState = shown,
                contentKey = { it.title },
                contentAlignment = Alignment.BottomCenter,
                transitionSpec = {
                    (fadeIn(effects) togetherWith fadeOut(effects)).using(
                        SizeTransform { _, _ -> motion.fastSpatialSpec<IntSize>() },
                    )
                },
                label = "下载提示状态切换",
            ) { current ->
                DownloadMessage(current)
            }
        }
    }
}

private val DownloadStatus.title: Int
    get() = when (this) {
        is DownloadStatus.InProgress -> R.string.download_in_progress
        is DownloadStatus.Finished -> if (saved) R.string.download_complete else R.string.download_failed
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DownloadMessage(status: DownloadStatus) {
    Column(
        modifier = if (status is DownloadStatus.InProgress) {
            Modifier.fillMaxWidth().padding(16.dp)
        } else Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(status.title),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleSmall,
            textAlign = if (status is DownloadStatus.Finished && status.saved) TextAlign.Center else TextAlign.Start,
        )
        if (status is DownloadStatus.InProgress) {
            val context = LocalContext.current
            val received = Formatter.formatShortFileSize(context, status.bytes)
            val total = status.total?.takeIf { it > 0 }
            if (total != null) {
                LinearWavyProgressIndicator(
                    progress = { (status.bytes.toDouble() / total).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.download_progress, received, Formatter.formatShortFileSize(context, total)),
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    if (status.bytes == 0L) stringResource(R.string.download_preparing)
                    else stringResource(R.string.download_bytes, received),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
