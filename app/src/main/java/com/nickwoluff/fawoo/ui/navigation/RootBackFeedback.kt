package com.nickwoluff.fawoo.ui.navigation

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.animate
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.nickwoluff.fawoo.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val ExitConfirmationMillis = 2_000L

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun rootBackFeedback(
    rootEntryId: String?,
    showGestureMotion: Boolean,
    snackbar: SnackbarHostState,
): Modifier {
    var allowExit by remember(rootEntryId) { mutableStateOf(false) }
    var dragging by remember(rootEntryId) { mutableStateOf(false) }
    var pull by remember(rootEntryId) { mutableFloatStateOf(0f) }
    val message = stringResource(R.string.back_again_to_exit)
    val rebound = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val shape = MaterialTheme.shapes.extraLarge

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { allowExit = false }
    LaunchedEffect(allowExit, rootEntryId) {
        if (allowExit && rootEntryId != null) {
            val prompt = launch { snackbar.showSnackbar(message, duration = SnackbarDuration.Indefinite) }
            delay(ExitConfirmationMillis)
            prompt.cancel()
            allowExit = false
        }
    }
    LaunchedEffect(dragging, rootEntryId) {
        if (!dragging && pull != 0f) {
            animate(pull, 0f, animationSpec = rebound) { value, _ -> pull = value }
        }
    }
    PredictiveBackHandler(enabled = rootEntryId != null && !allowExit) { events ->
        dragging = showGestureMotion
        try {
            events.collect { event ->
                if (showGestureMotion) {
                    val direction = if (event.swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
                    val progress = event.progress.coerceIn(0f, 1f)
                    pull = direction * progress * progress
                }
            }
        } finally {
            dragging = false
        }
        // 手势取消时，进度流会抛出 CancellationException，因此只在提交后放行。
        allowExit = true
    }

    return Modifier.graphicsLayer {
        val distance = kotlin.math.abs(pull).coerceIn(0f, 1f)
        scaleX = 1f - 0.025f * distance
        scaleY = scaleX
        translationX = 10.dp.toPx() * pull.coerceIn(-1f, 1f)
        this.shape = shape
        clip = distance > 0.001f
    }
}
