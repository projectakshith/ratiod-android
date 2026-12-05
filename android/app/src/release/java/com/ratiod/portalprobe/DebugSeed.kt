package com.ratiod.portalprobe

import android.content.Context
import android.content.Intent

/** Release builds ignore seeding intents. */
object DebugSeed {
    @Suppress("UNUSED_PARAMETER")
    fun apply(context: Context, intent: Intent?) = Unit
}
