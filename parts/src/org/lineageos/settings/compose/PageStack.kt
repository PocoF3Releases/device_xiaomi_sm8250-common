/* SPDX-License-Identifier: Apache-2.0 */
package org.lineageos.settings.compose

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/**
 * A page with one page of details above it. Details slide in over the list and follow the back
 * gesture; the list keeps its scroll position. [detail] is null while the list is shown.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T : Any> PageStack(
    detail: T?,
    back: () -> Unit,
    detailPage: @Composable (T) -> Unit,
    listPage: @Composable () -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val scope = rememberCoroutineScope()
    val pages = rememberSaveableStateHolder()
    val state = remember { SeekableTransitionState(detail) }
    val current by rememberUpdatedState(detail)
    var gesture by remember { mutableStateOf(false) }
    LaunchedEffect(detail) {
        state.animateTo(detail)
        gesture = false
    }
    PredictiveBackHandler(detail != null) { progress ->
        gesture = true
        try {
            progress.collect { state.seekTo(it.progress, null) }
            back()
        } catch (cancelled: CancellationException) {
            // Runs outside this gesture, which is already cancelled.
            scope.launch {
                state.animateTo(current)
                gesture = false
            }
            throw cancelled
        }
    }
    rememberTransition(state, "page").AnimatedContent(
        // Both pages are see-through halfway, and the window has another colour.
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        transitionSpec = {
            val towards = if (targetState != null) SlideDirection.Start else SlideDirection.End
            if (gesture) {
                // A spring covers most of its way at once. Under a finger the pages move evenly,
                // and one is gone before the other appears.
                val place = tween<IntOffset>(300, easing = LinearEasing)
                (slideIntoContainer(towards, place) { it / 4 } +
                    fadeIn(tween(200, 100, LinearEasing))) togetherWith
                    (slideOutOfContainer(towards, place) { it / 4 } +
                        fadeOut(tween(100, easing = LinearEasing)))
            } else {
                val place = motion.defaultSpatialSpec<IntOffset>()
                (slideIntoContainer(towards, place) { it / 4 } +
                    fadeIn(motion.defaultEffectsSpec())) togetherWith
                    (slideOutOfContainer(towards, place) { it / 4 } +
                        fadeOut(motion.fastEffectsSpec()))
            }
        },
    ) { page ->
        pages.SaveableStateProvider(page ?: "list") {
            if (page != null) detailPage(page) else listPage()
        }
    }
}
