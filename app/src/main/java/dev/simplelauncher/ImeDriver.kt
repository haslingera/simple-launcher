package dev.simplelauncher

import android.graphics.Insets
import android.os.Build
import android.os.CancellationSignal
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsAnimationControlListener
import android.view.WindowInsetsAnimationController
import android.view.animation.LinearInterpolator
import androidx.annotation.RequiresApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/**
 * Takes over the keyboard's slide (Android 11+), so the launcher moves the keyboard itself,
 * frame by frame, on the same spring as everything else. Opening, closing and interrupting
 * either can then never drift apart from the keyboard: there is only one motion.
 *
 * The system can refuse or take control back at any time (e.g. a back swipe handled by the
 * keyboard). Then [controlling] is false and the caller falls back to following the keyboard.
 */
@RequiresApi(Build.VERSION_CODES.R)
class ImeDriver(private val view: View) {
    private var controller: WindowInsetsAnimationController? = null
    private var pending: CompletableDeferred<Boolean>? = null
    private var pendingSignal: CancellationSignal? = null

    /** The keyboard's full height in px, once known (from the system, exact). */
    var shownHeight = 0
        private set
    private var hiddenHeight = 0

    val controlling: Boolean
        get() = controller?.let { !it.isFinished && !it.isCancelled } == true

    /**
     * Gets control of the keyboard. With the keyboard hidden, the field must be focused: the
     * keyboard is then shown under our control. Returns whether control was granted in time.
     */
    suspend fun acquire(timeoutMs: Long = 250): Boolean {
        if (controlling) return true
        val waiting = pending ?: run {
            val deferred = CompletableDeferred<Boolean>()
            val signal = CancellationSignal()
            val listener = object : WindowInsetsAnimationControlListener {
                override fun onReady(c: WindowInsetsAnimationController, types: Int) {
                    controller = c
                    shownHeight = c.shownStateInsets.bottom
                    hiddenHeight = c.hiddenStateInsets.bottom
                    pending = null
                    deferred.complete(true)
                }

                override fun onFinished(c: WindowInsetsAnimationController) {
                    if (controller === c) controller = null
                }

                override fun onCancelled(c: WindowInsetsAnimationController?) {
                    if (c == null || controller === c) controller = null
                    pending = null
                    deferred.complete(false)
                }
            }
            val insetsController = view.windowInsetsController ?: return false
            pending = deferred
            pendingSignal = signal
            insetsController.controlWindowInsetsAnimation(
                WindowInsets.Type.ime(), -1L, LinearInterpolator(), signal, listener,
            )
            deferred
        }
        val granted = withTimeoutOrNull(timeoutMs) { waiting.await() } ?: false
        if (!granted && !controlling) {
            // Too late to be useful: withdraw the request, so control never arrives unasked.
            pendingSignal?.cancel()
            pending = null
        }
        return controlling
    }

    /** Puts the keyboard at [fraction] of the way up (0 = hidden, 1 = shown). */
    fun set(fraction: Float) {
        val c = controller ?: return
        if (c.isFinished || c.isCancelled) {
            controller = null
            return
        }
        val f = fraction.coerceIn(0f, 1f)
        val bottom = (hiddenHeight + (shownHeight - hiddenHeight) * f).roundToInt()
        c.setInsetsAndAlpha(Insets.of(0, 0, 0, bottom), 1f, f)
    }

    /** Hands the keyboard back to the system, shown or hidden. */
    fun finish(shown: Boolean) {
        pendingSignal?.cancel()
        pending = null
        val c = controller ?: return
        controller = null
        if (!c.isFinished && !c.isCancelled) c.finish(shown)
    }
}
