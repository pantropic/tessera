// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.widgets

import android.app.Activity
import android.content.Intent
import me.ax4w.tessera.tiles.WidgetProvider

/** A step of the binding flow that only the UI can perform: it needs an activity. */
sealed interface WidgetRequest {

    /** Show the system dialog [intent] that asks whether Tessera may create this widget. */
    data class AskBind(val intent: Intent) : WidgetRequest

    /** Open the configuration screen of the widget [appWidgetId]. */
    data class Configure(val appWidgetId: Int) : WidgetRequest
}

/** Where the binding flow goes next. */
sealed interface BindStep {

    /** The UI must perform [request]; its outcome is reported back to the [WidgetBinder]. */
    data class Needs(val request: WidgetRequest) : BindStep

    /** The widget is bound and configured: it can fill the slot tile [tileId]. */
    data class Done(val tileId: String, val appWidgetId: Int, val provider: WidgetProvider) : BindStep

    /** The flow ended without a widget; its id has been freed. */
    data object Cancelled : BindStep
}

/**
 * The state machine that turns a picked provider into a bound, configured widget id:
 * allocate an id, bind it (asking the user the first time), run the widget's configuration screen
 * if it has one. It performs no UI itself; it returns the next [BindStep] and the caller carries
 * it out, which keeps the flow free of activities and easy to follow.
 *
 * Cancelling or failing any step frees the id, so a half-made widget never lingers. Only one
 * binding runs at a time; starting another cancels the first.
 *
 * @param host the widget host that allocates, binds and frees ids.
 */
class WidgetBinder(private val host: WidgetHost) {

    /** The binding in progress. */
    private class Pending(val tileId: String, val appWidgetId: Int, val provider: WidgetProvider)

    private var pending: Pending? = null

    /** The id being bound right now, which must not be mistaken for a leaked one. */
    val pendingId: Int? get() = pending?.appWidgetId

    /** Starts binding [entry]'s widget for the slot tile [tileId]. */
    fun begin(tileId: String, entry: WidgetProviderEntry): BindStep {
        cancel()
        val appWidgetId = host.allocateId()
        pending = Pending(tileId, appWidgetId, entry.provider)
        return if (host.bindIfAllowed(appWidgetId, entry.provider)) {
            afterBind()
        } else {
            BindStep.Needs(WidgetRequest.AskBind(host.bindPermissionIntent(appWidgetId, entry.provider)))
        }
    }

    /** The user answered the bind dialog: [allowed] is whether they agreed. */
    fun onBindResult(allowed: Boolean): BindStep = when {
        pending == null -> BindStep.Cancelled
        allowed -> afterBind()
        else -> cancel()
    }

    /**
     * The configuration screen finished with [resultCode] (an [Activity] result code). A cancelled
     * screen discards the widget unless it works without configuration.
     */
    fun onConfigureResult(resultCode: Int): BindStep {
        val current = pending ?: return BindStep.Cancelled
        return if (resultCode == Activity.RESULT_OK || host.configurationIsOptional(current.appWidgetId)) {
            finish(current)
        } else {
            cancel()
        }
    }

    /** Abandons the binding in progress, if any, and frees its id. */
    fun cancel(): BindStep {
        pending?.let { host.deleteId(it.appWidgetId) }
        pending = null
        return BindStep.Cancelled
    }

    /** Continues after the id is bound: configuration if the widget has a screen for it, else done. */
    private fun afterBind(): BindStep {
        val current = pending ?: return BindStep.Cancelled
        return if (host.needsConfiguration(current.appWidgetId)) {
            BindStep.Needs(WidgetRequest.Configure(current.appWidgetId))
        } else {
            finish(current)
        }
    }

    private fun finish(current: Pending): BindStep {
        pending = null
        return BindStep.Done(current.tileId, current.appWidgetId, current.provider)
    }
}
