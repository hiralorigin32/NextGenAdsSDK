package com.ogmediaapps.nextgen.ads

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Keeps the latest analytics events (ad events and screen events) in memory,
 * so an app can show them in a debug panel. Nothing is saved to disk.
 */
object EventLogStore {

    const val MAX_EVENTS = 500

    data class Event(val timeMs: Long, val name: String, val params: String)

    private val lock = Any()
    private val events = ArrayDeque<Event>()
    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    private val mainHandler = Handler(Looper.getMainLooper())

    internal fun add(name: String, params: Bundle) {
        val event = Event(System.currentTimeMillis(), name, params.describe())
        synchronized(lock) {
            events.addLast(event)
            while (events.size > MAX_EVENTS) events.removeFirst()
        }
        notifyChanged()
    }

    /** The stored events, oldest first. */
    @JvmStatic
    fun snapshot(): List<Event> = synchronized(lock) { events.toList() }

    @JvmStatic
    fun clear() {
        synchronized(lock) { events.clear() }
        notifyChanged()
    }

    /** [listener] runs on the main thread each time an event is added or the log is cleared. */
    @JvmStatic
    fun addListener(listener: () -> Unit) {
        listeners.add(listener)
    }

    @JvmStatic
    fun removeListener(listener: () -> Unit) {
        listeners.remove(listener)
    }

    private fun notifyChanged() {
        mainHandler.post { listeners.forEach { it() } }
    }

    @Suppress("DEPRECATION")
    private fun Bundle.describe(): String =
        keySet().sorted().joinToString(", ") { key -> "$key=${get(key)}" }
}
