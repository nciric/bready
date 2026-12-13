package org.kaziprst.bready.data.backup

import android.content.Context

class SharePreferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getSenderName(): String = prefs.getString(KEY_SENDER_NAME, "").orEmpty()

    fun setSenderName(name: String) {
        val trimmed = name.trim()
        prefs.edit().apply {
            if (trimmed.isEmpty()) {
                remove(KEY_SENDER_NAME)
            } else {
                putString(KEY_SENDER_NAME, trimmed)
            }
        }.apply()
    }

    companion object {
        private const val PREFS_NAME = "bready_share_prefs"
        private const val KEY_SENDER_NAME = "sender_name"
    }
}
