package com.example.resqplug.view.helpers

import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.lifecycle.LifecycleCoroutineScope
import com.example.resqplug.view.widgets.StarfieldView
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Pure visual animations for the splash/link screen. No business logic —
 * extracted from MainActivity in Phase 6.1 to keep the Activity thin.
 */
class SplashAnimator(
    private val scope: LifecycleCoroutineScope,
    private val frameDurationMs: Long = 125L,
    private val loadingDelayMs: Long = 2000L
) {

    fun startSteppedSearching(statusView: TextView, isBusy: () -> Boolean) {
        scope.launch {
            val dotPatterns = arrayOf(
                "[ SEARCHING FOR RESQPLUG DEVICE     ]",
                "[ SEARCHING FOR RESQPLUG DEVICE .   ]",
                "[ SEARCHING FOR RESQPLUG DEVICE . . ]",
                "[ SEARCHING FOR RESQPLUG DEVICE . . . ]"
            )
            var step = 0
            while (isActive) {
                if (!isBusy()) {
                    delay(frameDurationMs * 2) // Step dots every 250ms (2 ticks at 8 FPS)
                    statusView.text = dotPatterns[step % dotPatterns.size]
                    step++
                } else {
                    delay(frameDurationMs)
                }
            }
        }
    }

    fun startEmoticonBlink(emoticon: TextView) {
        scope.launch {
            var isOn = true
            while (isActive) {
                delay(frameDurationMs * 4) // Blink every 500ms (4 ticks at 8 FPS)
                isOn = !isOn
                emoticon.alpha = if (isOn) 1.0f else 0.2f
            }
        }
    }

    fun startStarfieldTwinkle(starfield: StarfieldView) {
        scope.launch {
            while (isActive) {
                delay(frameDurationMs) // Tick every 125ms (8 FPS)
                starfield.tick()
            }
        }
    }

    fun runLinking(
        statusView: TextView,
        initialStatus: String,
        initialColor: Int,
        dotFrames: Array<String>,
        onLinked: () -> Unit
    ) {
        scope.launch {
            statusView.text = initialStatus
            statusView.setTextColor(initialColor)

            var step = 0
            val totalTicks = (loadingDelayMs / frameDurationMs).toInt()
            for (tick in 0 until totalTicks) {
                delay(frameDurationMs * 2)
                statusView.text = dotFrames[step % dotFrames.size]
                step++
            }

            onLinked()
        }
    }

    fun fadeToBlack(container: ViewGroup, onDone: () -> Unit) {
        val fadeOverlay = View(container.context)
        fadeOverlay.setBackgroundColor(Color.BLACK)
        fadeOverlay.alpha = 0f
        container.addView(fadeOverlay)

        scope.launch {
            // 8 ticks x 125ms = 1000ms fade to black
            for (tick in 0 until 8) {
                delay(frameDurationMs)
                val alpha = (tick + 1) * 0.125f
                fadeOverlay.alpha = alpha.coerceAtMost(1f)
            }
            fadeOverlay.alpha = 1f
            onDone()
        }
    }

    fun afterDelay(ms: Long, block: () -> Unit) {
        scope.launch {
            delay(ms)
            block()
        }
    }
}
