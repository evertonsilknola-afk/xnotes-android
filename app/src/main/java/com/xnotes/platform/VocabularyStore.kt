package com.xnotes.platform

import android.content.Context
import android.util.AtomicFile
import com.xnotes.core.vocab.VocabEntry
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** The vocabulary list in the app's private storage, and whether to ask before adding to it. */
class VocabularyStore(context: Context) {
    private val app = context.applicationContext
    private val file = AtomicFile(File(app.filesDir, "vocabulary.json"))
    private val prefs = app.getSharedPreferences("vocabulary", Context.MODE_PRIVATE)

    var ask: Boolean
        get() = prefs.getBoolean("ask", true)
        set(value) = prefs.edit().putBoolean("ask", value).apply()

    /** The saved words, newest first. Throws on a damaged file, so it is never written over. */
    fun load(): List<VocabEntry> {
        val text = try {
            file.readFully().decodeToString()
        } catch (_: java.io.FileNotFoundException) {
            return emptyList()
        }
        val array = JSONArray(text)
        return List(array.length()) { i ->
            val o = array.getJSONObject(i)
            VocabEntry(o.getString("word"), o.optString("meaning"), o.optLong("added"), o.optBoolean("known"))
        }
    }

    fun save(list: List<VocabEntry>) {
        val array = JSONArray()
        for (e in list) {
            array.put(JSONObject().put("word", e.word).put("meaning", e.meaning).put("added", e.added).put("known", e.known))
        }
        val out = file.startWrite()
        try {
            out.write(array.toString().toByteArray())
            file.finishWrite(out)
        } catch (e: java.io.IOException) {
            file.failWrite(out)
            throw e
        }
    }
}
