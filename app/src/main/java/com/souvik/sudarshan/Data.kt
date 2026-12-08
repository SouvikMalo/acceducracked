package com.souvik.sudarshan

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

enum class Kind(val header: String, val short: String) {
    LECTURE("Lectures", "Lectures"),
    DPP("Practice sheets", "DPP"),
    NOTES("Class notes", "Notes"),
    OTHER("More", "More");

    companion object {
        fun from(s: String) = when (s.trim().lowercase()) {
            "lecture", "lectures", "video", "youtube" -> LECTURE
            "dpp", "practice", "sheet", "worksheet" -> DPP
            "notes", "note", "class notes", "pdf" -> NOTES
            else -> OTHER
        }
    }
}

data class Material(
    val title: String,
    val url: String,
    val kind: Kind,
    val note: String,
    val isNew: Boolean
)

data class Chapter(
    val id: String,
    val title: String,
    val subject: String,
    val thumbnail: String?,
    val items: List<Material>
) {
    val newCount: Int get() = items.count { it.isNew }
}

data class Library(
    val title: String,
    val tagline: String,
    val updated: String,
    val chapters: List<Chapter>
) {
    fun cleared(chapterId: String) = copy(chapters = chapters.map { c ->
        if (c.id == chapterId) c.copy(items = c.items.map { it.copy(isNew = false) }) else c
    })
}

object Repo {
    const val BASE = "https://souvikmalo.github.io/sudarshanxii/"
    private const val DATA = BASE + "data.json"
    private const val CACHE = "library.json"
    private const val PREFS = "sudarshan"
    private const val KEY_SEEN = "seen"
    private const val KEY_INIT = "init"

    private val ytRegex = Regex("""(?:youtu\.be/|v=|/embed/|/shorts/|/live/)([A-Za-z0-9_-]{11})""")

    fun youtubeId(url: String): String? = ytRegex.find(url)?.groupValues?.get(1)

    fun sourceLabel(url: String): String = when {
        "youtu" in url -> "YouTube"
        "drive.google" in url || "docs.google" in url -> "Google Drive"
        else -> runCatching { URL(url).host.removePrefix("www.") }.getOrDefault("Link")
    }

    private fun absolute(u: String): String? = when {
        u.isBlank() || u == "null" -> null
        u.startsWith("http") -> u
        else -> BASE + u.trimStart('/')
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun parse(ctx: Context, text: String): Library {
        val root = JSONObject(text)
        val p = prefs(ctx)
        val firstRun = !p.getBoolean(KEY_INIT, false)
        val seen = p.getStringSet(KEY_SEEN, emptySet())!!.toMutableSet()

        val arr = root.optJSONArray("chapters") ?: JSONArray()
        val chapters = (0 until arr.length()).map { i ->
            val c = arr.getJSONObject(i)
            val itemsArr = c.optJSONArray("items") ?: JSONArray()
            val items = (0 until itemsArr.length()).mapNotNull { j ->
                val m = itemsArr.getJSONObject(j)
                val url = m.optString("url").trim()
                if (url.isEmpty()) null else Material(
                    title = m.optString("title").ifBlank { "Untitled" },
                    url = url,
                    kind = Kind.from(m.optString("type")),
                    note = m.optString("note"),
                    isNew = !firstRun && url !in seen
                )
            }
            val title = c.optString("title").ifBlank { "Chapter" }
            Chapter(
                id = c.optString("id").ifBlank { title.lowercase().replace(Regex("[^a-z0-9]+"), "-") },
                title = title,
                subject = c.optString("subject"),
                thumbnail = absolute(c.optString("thumbnail"))
                    ?: items.firstNotNullOfOrNull { youtubeId(it.url) }
                        ?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" },
                items = items
            )
        }

        // On the very first sync nothing is "new" — everything is new to a fresh install
        if (firstRun) {
            seen += chapters.flatMap { c -> c.items.map { it.url } }
            p.edit().putBoolean(KEY_INIT, true).putStringSet(KEY_SEEN, HashSet(seen)).apply()
        }

        return Library(
            title = root.optString("title").ifBlank { "Sudarshan XII" },
            tagline = root.optString("tagline")
                .ifBlank { "Class XII lectures and practice sheets, sorted by chapter." },
            updated = root.optString("updated"),
            chapters = chapters
        )
    }

    fun markSeen(ctx: Context, urls: List<String>) {
        val p = prefs(ctx)
        val s = p.getStringSet(KEY_SEEN, emptySet())!!.toMutableSet()
        s += urls
        p.edit().putStringSet(KEY_SEEN, HashSet(s)).apply()
    }

    suspend fun loadCached(ctx: Context): Library? = withContext(Dispatchers.IO) {
        val f = File(ctx.filesDir, CACHE)
        if (!f.exists()) null else runCatching { parse(ctx, f.readText()) }.getOrNull()
    }

    suspend fun fetch(ctx: Context): Library = withContext(Dispatchers.IO) {
        // Timestamp skips GitHub Pages' cache so new links appear right away
        val conn = URL("$DATA?t=${System.currentTimeMillis()}").openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        conn.useCaches = false
        conn.setRequestProperty("Cache-Control", "no-cache")
        try {
            if (conn.responseCode != 200) error("HTTP ${conn.responseCode}")
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val lib = parse(ctx, text)            // validate before overwriting the cache
            File(ctx.filesDir, CACHE).writeText(text)
            lib
        } finally {
            conn.disconnect()
        }
    }
}
