package com.godmoder360.fpomni.core

import com.godmoder360.fpomni.FakepixelOmni

object Bus {
    val instance = EventBus { owner, error -> FakepixelOmni.log.error("Handler in '$owner' failed", error) }

    fun post(event: Any) = instance.post(event)

    inline fun <reified E : Any> on(owner: String, noinline handler: (E) -> Unit) =
        instance.subscribe(E::class.java, owner, handler = handler)
}
