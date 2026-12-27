package com.reelblocker.app

import android.content.Context

/** Whether the user agreed to the Accessibility disclosure. The blocker must not look at any screen before that. */
class Consent(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    val given get() = prefs.getBoolean("accessibilityConsent", false)

    fun give() = prefs.edit().putBoolean("accessibilityConsent", true).apply()
}
