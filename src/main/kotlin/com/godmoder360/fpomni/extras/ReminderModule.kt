package com.godmoder360.fpomni.extras

import com.godmoder360.fpomni.config.ProfileStore
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Notifications
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.core.Text
import com.google.gson.JsonPrimitive

object ReminderModule : Module("reminders", "Reminders", Category.GENERAL, "Your own timed reminders, kept across restarts") {
    private fun data() = ProfileStore.section("reminders")

    /** Due time in milliseconds to message, soonest first. */
    private fun all(): List<Pair<Long, String>> =
        data().entrySet().mapNotNull { e -> e.key.toLongOrNull()?.let { it to e.value.asString } }.sortedBy { it.first }

    private fun save() {
        ProfileStore.markDirty("reminders")
        ProfileStore.flush()
    }

    override fun register() {
        on<SecondEvent> {
            val now = System.currentTimeMillis()
            val due = all().filter { it.first <= now }
            if (due.isEmpty()) return@on
            due.forEach {
                Notifications.show("§bReminder: §f${it.second}", 10)
                data().remove(it.first.toString())
            }
            save()
        }
        Commands.register("remind", "/fpomni remind <10m|1h30m> <text> | list | clear") { args, reply ->
            val first = args.firstOrNull()?.lowercase()
            val now = System.currentTimeMillis()
            when (first) {
                null, "list" -> {
                    if (all().isEmpty()) reply("No reminders. Example: /fpomni remind 30m check forge")
                    all().forEach { reply("${Text.duration((it.first - now) / 1000)}: ${it.second}") }
                }
                "clear" -> {
                    all().forEach { data().remove(it.first.toString()) }
                    save()
                    reply("Cleared")
                }
                else -> {
                    val seconds = Parsers.seconds(first)
                    val text = args.drop(1).joinToString(" ")
                    if (seconds == null || text.isEmpty()) reply("Usage: /fpomni remind 30m check forge")
                    else {
                        var due = now + seconds * 1000
                        while (data().has(due.toString())) due++
                        data().add(due.toString(), JsonPrimitive(text))
                        save()
                        reply("I will remind you in ${Text.duration(seconds)}")
                    }
                }
            }
        }
    }
}
