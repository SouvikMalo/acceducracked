package com.souvik.sudarshan

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

enum class Kind {
    VIDEO, NOTES, DPP, LINK;

    companion object {
        fun from(type: String, url: String) = when (type.trim().lowercase()) {
            "video", "lecture", "youtube" -> VIDEO
            "notes", "note", "class notes", "pdf" -> NOTES
            "dpp", "practice", "sheet", "worksheet" -> DPP
            else -> if ("youtu" in url) VIDEO else LINK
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

data class Folder(val title: String, val items: List<Material>) {
    val newCount: Int get() = items.count { it.isNew }
}

data class Chapter(
    val id: String,
    val title: String,
    val subject: String,
    val thumbnail: String?,
    val folders: List<Folder>
) {
    val items: List<Material> get() = folders.flatMap { it.items }
    val newCount: Int get() = items.count { it.isNew }
}

/** A group of chapters that share the same "subject" in data.json. */
data class Subject(val name: String, val chapters: List<Chapter>) {
    val newCount: Int get() = chapters.sumOf { it.newCount }
    val fileCount: Int get() = chapters.sumOf { it.items.size }
}

data class Library(
    val title: String,
    val tagline: String,
    val updated: String,
    val chapters: List<Chapter>
) {
    val hasSubjects: Boolean get() = chapters.any { it.subject.isNotBlank() }

    /** Subjects in the order they first appear in data.json ("physics" and "Physics" are the same subject). */
    fun subjects(): List<Subject> {
        val groups = LinkedHashMap<String, Pair<String, MutableList<Chapter>>>()
        for (c in chapters) {
            val raw = c.subject.trim()
            groups.getOrPut(raw.lowercase()) { Pair(raw.ifEmpty { "Other" }, mutableListOf()) }.second += c
        }
        return groups.values.map { Subject(it.first, it.second) }.sortedBy { it.name == "Other" }
    }

    fun cleared(chapterId: String) = copy(chapters = chapters.map { c ->
        if (c.id != chapterId) c
        else c.copy(folders = c.folders.map { f -> f.copy(items = f.items.map { it.copy(isNew = false) }) })
    })
}

object Repo {
    const val BASE = "https://souvikmalo.github.io/sudarshanxii/"
    private const val DATA = BASE + "data.json"
    private const val CACHE = "library.json"
    private const val PREFS = "sudarshan"
    private const val KEY_SEEN = "seen"
    private const val KEY_INIT = "init"
    private const val KEY_DARK = "dark"

    // Keys that describe a chapter itself, never its contents
    private val CHAPTER_INFO = setOf("id", "title", "name", "label", "thumbnail", "image", "thumb", "cover", "subject")

    private val ytRegex = Regex("""(?:youtu\.be/|v=|/embed/|/shorts/|/live/)([A-Za-z0-9_-]{11})""")

    fun youtubeId(url: String): String? = ytRegex.find(url)?.groupValues?.get(1)
    fun isDrive(url: String) = "drive.google" in url || "docs.google" in url
    fun host(url: String): String = runCatching { URL(url).host.removePrefix("www.") }.getOrDefault("Link")

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isDark(ctx: Context) = prefs(ctx).getBoolean(KEY_DARK, true)
    fun setDark(ctx: Context, dark: Boolean) = prefs(ctx).edit().putBoolean(KEY_DARK, dark).apply()

    /** First non-empty text among the given keys. */
    private fun text(o: JSONObject, vararg keys: String): String =
        keys.firstNotNullOfOrNull { k -> o.optString(k).trim().takeIf { it.isNotEmpty() && it != "null" } } ?: ""

    private fun absolute(u: String): String? = when {
        u.isBlank() -> null
        u.startsWith("http") -> u
        else -> BASE + u.trimStart('/')
    }

    private class Seen(val firstRun: Boolean, val urls: Set<String>)

    /** An object with a url/link is a file. */
    private fun toItem(o: JSONObject, s: Seen): Material? {
        val url = text(o, "url", "link", "href")
        if (url.isEmpty()) return null
        return Material(
            title = text(o, "title", "name", "label").ifBlank { "Untitled" },
            url = url,
            kind = Kind.from(text(o, "type", "kind"), url),
            note = text(o, "note", "subtitle", "description"),
            isNew = !s.firstRun && url !in s.urls
        )
    }

    /** Every file anywhere inside a value, in the order written. */
    private fun collectItems(v: Any?, s: Seen): List<Material> = when (v) {
        is JSONArray -> (0 until v.length()).flatMap { collectItems(v.opt(it), s) }
        is JSONObject -> toItem(v, s)?.let { listOf(it) }
            ?: v.keys().asSequence().toList().flatMap { k -> collectItems(v.opt(k), s) }
        else -> emptyList()
    }

    /**
     * Builds a chapter's folders exactly as written in data.json. Accepted shapes:
     *  "folders": [ { "title": "Lecture 1", "items": [ ... ] } ]     (also "lectures", "sections", any name)
     *  "folders": { "Lecture 1": [ ... ], "Lecture 2": [ ... ] }
     *  "items":   [ { "folder": "Lecture 1", "title": ..., "url": ... } ]
     * Files with no folder go into "Files".
     */
    private fun chapterFolders(ch: JSONObject, s: Seen): List<Folder> {
        val order = LinkedHashMap<String, MutableList<Material>>()
        fun add(name: String, items: List<Material>) { order.getOrPut(name) { mutableListOf() } += items }

        for (key in ch.keys().asSequence().toList()) {
            if (key in CHAPTER_INFO) continue
            when (val v = ch.opt(key)) {
                is JSONArray -> for (i in 0 until v.length()) {
                    when (val e = v.opt(i)) {
                        is JSONObject -> {
                            val item = toItem(e, s)
                            if (item != null) {
                                add(text(e, "folder", "lecture", "group", "section").ifBlank { "Files" }, listOf(item))
                            } else {
                                add(text(e, "title", "name", "label").ifBlank { "Folder ${order.size + 1}" }, collectItems(e, s))
                            }
                        }
                        is JSONArray -> add("Folder ${order.size + 1}", collectItems(e, s))
                    }
                }
                is JSONObject -> {
                    val item = toItem(v, s)
                    if (item != null) add("Files", listOf(item))
                    else for (name in v.keys().asSequence().toList()) {
                        val inner = v.opt(name)
                        if (inner is JSONArray || inner is JSONObject) add(name, collectItems(inner, s))
                    }
                }
            }
        }
        return order.map { (name, items) -> Folder(name, items) }
    }

    private fun parse(ctx: Context, text: String): Library {
        val root = JSONObject(text)
        val p = prefs(ctx)
        val s = Seen(
            firstRun = !p.getBoolean(KEY_INIT, false),
            urls = p.getStringSet(KEY_SEEN, emptySet())!!.toSet()
        )

        val arr = root.optJSONArray("chapters") ?: JSONArray()
        val chapters = (0 until arr.length()).mapNotNull { i ->
            val c = arr.optJSONObject(i) ?: return@mapNotNull null
            val folders = chapterFolders(c, s)
            val title = text(c, "title", "name", "label").ifBlank { "Chapter ${i + 1}" }
            Chapter(
                id = text(c, "id").ifBlank { title.lowercase().replace(Regex("[^a-z0-9]+"), "-") },
                title = title,
                subject = text(c, "subject"),
                thumbnail = absolute(text(c, "thumbnail", "image", "thumb", "cover"))
                    ?: folders.flatMap { it.items }.firstNotNullOfOrNull { youtubeId(it.url) }
                        ?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" },
                folders = folders
            )
        }

        // On the very first sync nothing is marked new
        if (s.firstRun) {
            val all = HashSet(s.urls)
            all += chapters.flatMap { c -> c.items.map { it.url } }
            p.edit().putBoolean(KEY_INIT, true).putStringSet(KEY_SEEN, all).apply()
        }

        return Library(
            title = text(root, "title").ifBlank { "Sudarshan XII" },
            tagline = text(root, "tagline").ifBlank { "Class XII lectures and practice sheets, sorted by chapter." },
            updated = text(root, "updated"),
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
            val lib = parse(ctx, text)          // validate before overwriting the cache
            File(ctx.filesDir, CACHE).writeText(text)
            lib
        } finally {
            conn.disconnect()
        }
    }
}
