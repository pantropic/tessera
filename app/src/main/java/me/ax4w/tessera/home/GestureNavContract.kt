// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

import android.content.ComponentName
import android.content.Intent
import android.graphics.RectF
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.RemoteException
import android.os.UserHandle
import android.util.Log
import android.view.SurfaceControl
import androidx.core.os.BundleCompat

private const val TAG = "GestureNavContract"

/**
 * Hands the system's [GestureNavContract] from the home intent to whoever can answer it on the spot
 * (each start grid adds a [ClosingAppResponder] while it is shown). The answer can't wait for the UI's
 * next frame: the system picks where its animation goes moments after asking.
 *
 * On an unfolded screen two grids are shown, and either may hold the closing app: every responder
 * makes an offer and the one with the lowest [ClosingOffer.rank] lands it.
 */
class ClosingAppRelay {
    private val responders = mutableListOf<ClosingAppResponder>()

    /** Lets [responder] offer a place for closing apps until it is [remove]d. */
    fun add(responder: ClosingAppResponder) {
        responders += responder
    }

    /** Stops asking [responder]. */
    fun remove(responder: ClosingAppResponder) {
        responders -= responder
    }

    /** Lands [contract] with the best offer, if anyone has a place for the app. */
    fun answer(contract: GestureNavContract) {
        responders.mapNotNull { it.offer(contract) }.minByOrNull { it.rank }?.land?.invoke()
    }
}

/** A start grid that may have a place for a closing app. */
fun interface ClosingAppResponder {
    /** This grid's place for the app [contract] names, or null if it has none (or won't answer now). */
    fun offer(contract: GestureNavContract): ClosingOffer?
}

/**
 * A grid's place for a closing app.
 *
 * @property rank how good a place it is; lower wins (see `closeRank` in the start screen).
 * @property land sends the answer and starts the landing; run for the winning offer only.
 */
class ClosingOffer(val rank: Int, val land: () -> Unit)

/**
 * The system's question "where does this app go?", asked when the user swipes home from an app
 * ("Close apps into their tiles", experimental).
 *
 * Launcher3's recents (Pixel Launcher and AOSP's Quickstep, which also run gestures when another app is
 * the home app) puts a bundle into the home intent naming the closing app and a [Message] to answer.
 * Answering with a rectangle makes the window spring into it instead of into the middle of the screen.
 * The handshake (`GestureNavContract` in Launcher3) is not public API: other systems may never ask, and
 * a later Android may change it, so everything here fails quietly.
 *
 * Current recents no longer flies the window itself into that rectangle: the window slides away, and
 * what lands is the launcher's surface, which recents scales from the window's size down into the
 * rectangle. So the start screen answers with a surface showing the tile, as Launcher3 does with its
 * icon, and takes it away again once recents reports the animation finished.
 *
 * @property component the closing app's activity.
 * @property user the profile it runs in.
 */
class GestureNavContract private constructor(
    val component: ComponentName,
    val user: UserHandle,
    private val replyTemplate: Message,
) {

    /**
     * Tells the system where the closing app lands: [position] in screen pixels, and [surface], which it
     * moves and scales from the window's bounds into [position]. May be sent again (once the surface
     * exists); the latest answer counts. [onFinished] runs on the main thread when the system's animation
     * is over, at most once, unless a later answer replaced it.
     */
    fun sendEndPosition(position: RectF, surface: SurfaceControl?, onFinished: () -> Unit) {
        val reply = Message.obtain().apply {
            copyFrom(replyTemplate)
            data = Bundle().apply {
                putParcelable(EXTRA_ICON_POSITION, position)
                putParcelable(EXTRA_ICON_SURFACE, surface)
                putParcelable(EXTRA_ON_FINISH_CALLBACK, FinishReceiver.callback(onFinished))
            }
        }
        try {
            replyTemplate.replyTo.send(reply)
        } catch (e: RemoteException) {
            Log.w(TAG, "Could not send the tile position", e)
        }
    }

    /**
     * Receives "animation finished" from the system. One messenger for the whole process, as in Launcher3,
     * so a system that never answers can't pile up binders; only the latest [onFinished] is kept.
     */
    private object FinishReceiver : Handler.Callback {
        private val messenger = Messenger(Handler(Looper.getMainLooper(), this))
        private var onFinished: (() -> Unit)? = null

        /** A message for the system to send back when done, which runs [onFinished]. */
        fun callback(onFinished: () -> Unit): Message {
            this.onFinished = onFinished
            return Message.obtain().apply { replyTo = messenger }
        }

        override fun handleMessage(message: Message): Boolean {
            onFinished?.invoke()
            onFinished = null
            return true
        }
    }

    companion object {
        private const val EXTRA_GESTURE_CONTRACT = "gesture_nav_contract_v1"
        private const val EXTRA_ICON_POSITION = "gesture_nav_contract_icon_position"
        private const val EXTRA_ICON_SURFACE = "gesture_nav_contract_surface_control"
        private const val EXTRA_ON_FINISH_CALLBACK = "gesture_nav_contract_finish_callback"
        private const val EXTRA_REMOTE_CALLBACK = "android.intent.extra.REMOTE_CALLBACK"

        /**
         * The contract carried by the home [intent], or null if it has none or an incomplete one.
         * Removes it from the intent, as Launcher3 does, so it is answered only once.
         */
        fun fromIntent(intent: Intent): GestureNavContract? {
            val extras = intent.getBundleExtra(EXTRA_GESTURE_CONTRACT) ?: return null
            intent.removeExtra(EXTRA_GESTURE_CONTRACT)
            return runCatching {
                val component = BundleCompat.getParcelable(extras, Intent.EXTRA_COMPONENT_NAME, ComponentName::class.java)
                val user = BundleCompat.getParcelable(extras, Intent.EXTRA_USER, UserHandle::class.java)
                val callback = BundleCompat.getParcelable(extras, EXTRA_REMOTE_CALLBACK, Message::class.java)
                if (component != null && user != null && callback?.replyTo != null) {
                    GestureNavContract(component, user, callback)
                } else {
                    null
                }
            }.onFailure { Log.w(TAG, "Unreadable gesture contract", it) }.getOrNull()
        }
    }
}
