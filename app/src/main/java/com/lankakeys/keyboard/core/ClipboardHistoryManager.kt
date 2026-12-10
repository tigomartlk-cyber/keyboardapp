package com.lankakeys.keyboard.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject

class ClipboardHistoryManager(context: Context) {
    data class Item(val id: String, val text: String, val pinned: Boolean, val copiedAt: Long)

    private val appContext = context.applicationContext
    private val systemClipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    private val preferences = context.getSharedPreferences("clipboard_history", Context.MODE_PRIVATE)
    private val listener = ClipboardManager.OnPrimaryClipChangedListener { captureCurrentClip() }
    private var observing = false

    fun startWatching() {
        if (!observing) {
            systemClipboard.addPrimaryClipChangedListener(listener)
            observing = true
        }
        captureCurrentClip()
    }

    fun stopWatching() {
        if (observing) systemClipboard.removePrimaryClipChangedListener(listener)
        observing = false
    }

    fun items(): List<Item> = load()

    fun pin(id: String, pinned: Boolean) {
        save(load().map { if (it.id == id) it.copy(pinned = pinned) else it }
            .sortedWith(compareByDescending<Item> { it.pinned }.thenByDescending { it.copiedAt }))
    }

    fun delete(id: String) = save(load().filterNot { it.id == id })

    fun clearUnpinned() = save(load().filter { it.pinned })

    fun paste(id: String): Boolean {
        val item = load().firstOrNull { it.id == id } ?: return false
        systemClipboard.setPrimaryClip(ClipData.newPlainText("LankaKeys", item.text))
        return true
    }

    private fun captureCurrentClip() {
        if (Build.VERSION.SDK_INT >= 33 && !observing) return
        val clip = runCatching { systemClipboard.primaryClip }.getOrNull() ?: return
        val text = runCatching { clip.getItemAt(0).coerceToText(appContext).toString() }
            .getOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return
        val current = load()
        if (current.firstOrNull()?.text == text) return
        val item = Item(java.util.UUID.randomUUID().toString(), text.take(MAX_LENGTH), false, System.currentTimeMillis())
        val pinned = current.filter { it.pinned }
        val recent = (listOf(item) + current.filterNot { it.pinned || it.text == item.text }).take(MAX_ITEMS - pinned.size)
        save((pinned + recent).take(MAX_ITEMS))
    }

    private fun load(): List<Item> = runCatching {
        val json = JSONArray(preferences.getString(KEY_ITEMS, "[]"))
        (0 until json.length()).mapNotNull { index ->
            val row = json.optJSONObject(index) ?: return@mapNotNull null
            Item(row.optString("id"), row.optString("text"), row.optBoolean("pinned"), row.optLong("time"))
        }.sortedWith(compareByDescending<Item> { it.pinned }.thenByDescending { it.copiedAt })
    }.getOrDefault(emptyList())

    private fun save(items: List<Item>) {
        val json = JSONArray()
        items.forEach { item ->
            json.put(JSONObject().put("id", item.id).put("text", item.text)
                .put("pinned", item.pinned).put("time", item.copiedAt))
        }
        preferences.edit().putString(KEY_ITEMS, json.toString()).apply()
    }

    companion object {
        private const val KEY_ITEMS = "items"
        private const val MAX_ITEMS = 30
        private const val MAX_LENGTH = 2_000
    }
}