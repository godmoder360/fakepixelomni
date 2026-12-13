package com.godmoder360.fpomni.core

/** Events raised by the mod itself. */
class SecondEvent
class ProfileChangedEvent(val ign: String, val profile: String)
class ChatLineEvent(val plain: String, val formatted: String, val actionBar: Boolean)
