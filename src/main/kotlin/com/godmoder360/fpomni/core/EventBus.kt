package com.godmoder360.fpomni.core

import java.util.concurrent.CopyOnWriteArrayList

/**
 * Small typed bus between Forge and the modules. A failing handler is reported and
 * skipped, so one broken feature cannot crash the game or starve the others.
 * Dispatch matches the exact event class.
 */
class EventBus(private val onError: (owner: String, error: Throwable) -> Unit) {
    private class Sub(val owner: String, val active: () -> Boolean, val handler: (Any) -> Unit) {
        var failures = 0
    }

    private val subs = HashMap<Class<*>, CopyOnWriteArrayList<Sub>>()

    @Suppress("UNCHECKED_CAST")
    fun <E : Any> subscribe(type: Class<E>, owner: String, active: () -> Boolean = { true }, handler: (E) -> Unit) {
        subs.getOrPut(type) { CopyOnWriteArrayList() }.add(Sub(owner, active, handler as (Any) -> Unit))
    }

    fun post(event: Any) {
        val list = subs[event.javaClass] ?: return
        for (sub in list) {
            if (sub.failures >= MAX_FAILURES || !sub.active()) continue
            try {
                sub.handler(event)
            } catch (t: Throwable) {
                sub.failures++
                onError(sub.owner, t)
            }
        }
    }

    companion object {
        /** After this many exceptions a handler is switched off until restart. */
        const val MAX_FAILURES = 5
    }
}
