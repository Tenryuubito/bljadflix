package com.shadow.firetv.core.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import kotlinx.coroutines.withTimeoutOrNull

private const val COMPACT_WIDTH_DP = 600

@Composable
fun isTouchUi(): Boolean = LocalConfiguration.current.touchscreen != Configuration.TOUCHSCREEN_NOTOUCH

@Composable
fun isCompactWidth(): Boolean = LocalConfiguration.current.screenWidthDp < COMPACT_WIDTH_DP

fun Modifier.touchClick(enabled: Boolean = true, onLongClick: (() -> Unit)? = null, onClick: () -> Unit): Modifier = composed {
    val currentClick by rememberUpdatedState(onClick)
    val currentLongClick by rememberUpdatedState(onLongClick)
    val currentEnabled by rememberUpdatedState(enabled)
    pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var cancelled = false
            val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                var outcome: Boolean? = null
                while (outcome == null) {
                    val change = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id }
                    outcome = when {
                        change == null -> false
                        !change.pressed -> true
                        (change.position - down.position).getDistance() > viewConfiguration.touchSlop ||
                            (change.isConsumed && change.previousPressed) -> {
                            cancelled = true
                            false
                        }
                        else -> null
                    }
                }
                outcome == true
            }
            if (cancelled || !currentEnabled) return@awaitEachGesture
            when (released) {
                true -> currentClick()
                null -> currentLongClick?.invoke()
                false -> Unit
            }
        }
    }
}
