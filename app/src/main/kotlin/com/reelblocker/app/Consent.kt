package com.reelblocker.app

import android.content.Context

// Raise the number whenever the disclosure changes in what is read or saved, so everyone is asked again.
private const val KEY = "accessibilityConsent2"

/** Whether the user agreed to the Accessibility disclosure. The blocker must not look at any screen before that. */
class Consent(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    val given get() = prefs.getBoolean(KEY, false)

    fun give() = prefs.edit().putBoolean(KEY, true).apply()
}
