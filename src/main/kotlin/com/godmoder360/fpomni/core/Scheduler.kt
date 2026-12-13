package com.godmoder360.fpomni.core

import net.minecraftforge.fml.common.gameevent.TickEvent

/** Runs work on the client thread after a tick delay and raises [SecondEvent]. */
object Scheduler {
    private class Task(var ticks: Int, val action: () -> Unit)

    private val tasks = ArrayList<Task>()
    private var counter = 0

    fun later(ticks: Int = 1, action: () -> Unit) {
        synchronized(tasks) { tasks.add(Task(ticks, action)) }
    }

    fun register() {
        Bus.on<TickEvent.ClientTickEvent>("scheduler") { _ ->
            val due = ArrayList<Task>()
            synchronized(tasks) {
                val it = tasks.iterator()
                while (it.hasNext()) {
                    val t = it.next()
                    if (--t.ticks <= 0) {
                        due.add(t)
                        it.remove()
                    }
                }
            }
            due.forEach { it.action() }
            if (++counter >= 20) {
                counter = 0
                Bus.post(SecondEvent())
            }
        }
    }
}
