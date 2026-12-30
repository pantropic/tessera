// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.stats

import java.util.concurrent.TimeUnit

/** An app's screen coming to the front ([resumed]) or leaving it, at [time]. */
data class UsageEvent(val packageName: String, val screen: String, val resumed: Boolean, val time: Long)

/**
 * Minutes each app was in front between [from] and [now], by package, from its [events] in order. A
 * screen that leaves without having come was open since before [from]; one still in front counts up to [now].
 */
fun minutesInFront(events: List<UsageEvent>, from: Long, now: Long): Map<String, Long> {
    val open = HashMap<Pair<String, String>, Long>()
    val seen = HashSet<Pair<String, String>>()
    val total = HashMap<String, Long>()
    fun count(app: String, millis: Long) = total.merge(app, millis, Long::plus)
    for (event in events) {
        val screen = event.packageName to event.screen
        if (event.resumed) {
            open.putIfAbsent(screen, event.time)
        } else {
            val since = open.remove(screen) ?: from.takeIf { screen !in seen }
            since?.let { count(event.packageName, event.time - it) }
        }
        seen += screen
    }
    open.forEach { (screen, since) -> count(screen.first, now - since) }
    return total.mapValues { TimeUnit.MILLISECONDS.toMinutes(it.value) }
}
