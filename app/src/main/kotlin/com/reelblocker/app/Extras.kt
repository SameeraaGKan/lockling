package com.reelblocker.app

import android.content.Context
import java.security.MessageDigest
import java.util.UUID

/** The small choices that are not about time: side quests, the note, the question and the buddy PIN. */
class Extras(private val context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var quests: List<String>
        get() = prefs.getString("quests", null)?.lines()?.filter { it.isNotBlank() }
            ?: context.resources.getStringArray(R.array.quests).toList()
        set(value) = prefs.edit().putString("quests", value.joinToString("\n")).apply()

    var note: String
        get() = prefs.getString("note", "")!!
        set(value) = prefs.edit().putString("note", value).apply()

    /** Whether to ask "What are you here for?" before reels. */
    var ask: Boolean
        get() = prefs.getBoolean("ask", false)
        set(value) = prefs.edit().putBoolean("ask", value).apply()

    val hasPin get() = prefs.contains("pin")

    fun setPin(pin: String) {
        val salt = UUID.randomUUID().toString()
        prefs.edit().putString("pin", "$salt:${hash(salt, pin)}").apply()
    }

    fun removePin() = prefs.edit().remove("pin").apply()

    fun isPin(pin: String): Boolean {
        val (salt, hash) = prefs.getString("pin", null)?.split(":") ?: return false
        return hash(salt, pin) == hash
    }

    private fun hash(salt: String, pin: String) = MessageDigest.getInstance("SHA-256")
        .digest((salt + pin).toByteArray()).joinToString("") { "%02x".format(it) }
}
