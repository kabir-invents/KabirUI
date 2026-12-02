package com.kabirinvents.kabirlauncher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/** Catalog metadata and image downloads come from the same website as the landing page. */
internal object RemoteWallpapers {
    const val BASE_URL = "https://kabirui.kabirinvents.com"
    const val CATALOG_URL = "$BASE_URL/api/wallpapers"
    private val quality = listOf("720p", "1080p", "2k", "4k")
    data class Variant(val quality: String, val width: Int, val height: Int, val url: String, val bytes: Long)
    data class Entry(val id: Int, val slug: String, val name: String, val category: String,
        val subtitle: String, val preview: String, val variants: List<Variant>) {
        val bytes get() = variants.map { it.bytes }.toLongArray()
    }
    @Volatile var entries: List<Entry> = emptyList()
        private set
    @Volatile private var bundled: List<Entry>? = null

    private data class BundledSpec(val id: Int, val slug: String, val name: String, val subtitle: String)
    private val bundledSpecs = listOf(
        BundledSpec(83, "jade-orbit", "Jade Orbit", "An emerald ringed moon above a dark ocean of stars."),
        BundledSpec(84, "lavender-ridge", "Lavender Ridge", "A violet gas giant rises over a quiet crystalline mountain ridge."),
        BundledSpec(85, "glacial-mirror", "Glacial Mirror", "A blue ice moon reflects a distant nebula across a black sea."),
        BundledSpec(86, "ember-eclipse", "Ember Eclipse", "A warm amber corona glows above a rust-colored lunar horizon."),
        BundledSpec(87, "icebound-orbit", "Icebound Orbit", "A crystalline blue planet turns beneath fine silver orbital lines."),
        BundledSpec(88, "violet-veil", "Violet Veil", "A ringed world drifts through a deep violet nebula."),
        BundledSpec(89, "cosmic-lotus", "Cosmic Lotus", "A jade and gold nebula flower opens above a distant moon."),
        BundledSpec(90, "aurora-eclipse", "Aurora Eclipse", "A dark moon sits beneath a vivid teal aurora."),
        BundledSpec(91, "coral-nebula", "Coral Nebula", "A small planet hangs in a cloud of coral and amber stardust."),
        BundledSpec(92, "ringlit-sea", "Ringlit Sea", "A pale gold ringed planet watches a midnight ocean.")
    )
    private val dimensions = listOf("720p" to (720 to 1280), "1080p" to (1080 to 1920), "2k" to (1440 to 2560), "4k" to (2160 to 3840))

    /** The newest set is bundled so it remains visible and usable before the website catalog is reachable. */
    private fun bundledEntries(context: Context): List<Entry> = bundled ?: synchronized(this) {
        bundled ?: bundledSpecs.map { spec ->
            val variants = dimensions.map { (label, size) ->
                val asset = "wallpapers/${spec.slug}-$label.webp"
                val bytes = context.assets.open(asset).use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                    }
                    total
                }
                Variant(label, size.first, size.second, "asset://$asset", bytes).also {
                    require(it.bytes > 0) { "Bundled wallpaper asset is empty: $asset" }
                }
            }
            Entry(spec.id, spec.slug, spec.name, "AMOLED", spec.subtitle,
                "asset://wallpapers/${spec.slug}-720p.webp", variants)
        }.also { bundled = it }
    }

    private fun mergeWithBundled(remote: List<Entry>, local: List<Entry>): List<Entry> {
        val localIds = local.mapTo(HashSet()) { it.id }
        return (remote.filterNot { it.id in localIds } + local).sortedBy { it.id }
    }

    internal fun parseCatalog(text: String): List<Entry> {
        val root = JSONObject(text)
        require(root.getInt("version") == 1) { "Unsupported wallpaper catalog" }
        val array = root.getJSONArray("wallpapers")
        val parsed = (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            val variants = item.getJSONObject("variants")
            val available = quality.filter { variants.has(it) }.map { key ->
                val v = variants.getJSONObject(key)
                Variant(key, v.getInt("width"), v.getInt("height"), address(v.getString("url")), v.getLong("bytes")).also {
                    require(it.width > 0 && it.height > 0 && it.bytes > 0) { "Invalid wallpaper resolution" }
                }
            }
            Entry(item.getInt("id"), item.getString("slug"), item.getString("name"),
                item.getString("category"), item.optString("description"), address(item.getString("preview")), available).also {
                require(it.id >= 0 && it.variants.isNotEmpty()) { "Wallpaper has no available downloads" }
            }
        }
        require(parsed.map { it.id }.distinct().size == parsed.size) { "Duplicate wallpaper IDs" }
        return parsed.filter { it.id != 0 }
    }
    private fun address(path: String): String {
        val url = URL(URL("$BASE_URL/"), path)
        require(url.protocol == "https" && url.host == URL(BASE_URL).host) { "Invalid wallpaper download host" }
        return url.toString()
    }
    fun restoreCache(context: Context) {
        val cached = runCatching { parseCatalog(File(context.filesDir, "wallpaper-catalog.json").readText()) }
            .getOrDefault(emptyList())
        entries = mergeWithBundled(cached, bundledEntries(context))
    }
    /** Call on Dispatchers.IO. A cached catalog remains usable when the network is unavailable. */
    fun loadCatalog(context: Context): List<Entry> {
        restoreCache(context)
        return try {
            val text = connection(CATALOG_URL) { it.inputStream.bufferedReader().use { reader -> reader.readText() } }
            val parsed = parseCatalog(text)
            require(parsed.isNotEmpty()) { "The wallpaper catalog is empty" }
            val cache = File(context.filesDir, "wallpaper-catalog.json")
            val temp = File(context.filesDir, "wallpaper-catalog-next.json")
            temp.writeText(text)
            android.system.Os.rename(temp.absolutePath, cache.absolutePath)
            val merged = mergeWithBundled(parsed, bundledEntries(context))
            entries = merged
            merged
        } catch (e: Exception) {
            if (entries.isEmpty()) entries = bundledEntries(context)
            if (entries.isEmpty()) throw e
            entries
        }
    }
    private fun variant(id: Int, resolution: Int) =
        entries.firstOrNull { it.id == id }?.variants?.firstOrNull { it.quality == quality.getOrNull(resolution) }
    fun hasResolution(id: Int, resolution: Int) = id == 0 || variant(id, resolution) != null
    fun fileBytes(id: Int, resolution: Int): Long? = variant(id, resolution)?.bytes
    fun sizeLabel(id: Int, resolution: Int): String = if (id == 0) "Included" else
        fileBytes(id, resolution)?.let { "%.2f MB".format(java.util.Locale.ROOT, it / 1_000_000.0) } ?: "Unavailable"

    fun preview(context: Context, id: Int): Bitmap? {
        val entry = entries.firstOrNull { it.id == id } ?: return null
        val cached = File(context.cacheDir, "wallpaper-previews/$id.webp")
        if (cached.isFile) BitmapFactory.decodeFile(cached.absolutePath)?.let { return it }
        return runCatching {
            cached.parentFile?.mkdirs()
            val temp = File(cached.parentFile, "$id-${UUID.randomUUID()}.tmp")
            try {
                download(context, entry.preview, temp)
                val image = BitmapFactory.decodeFile(temp.absolutePath) ?: throw java.io.IOException("Invalid preview")
                android.system.Os.rename(temp.absolutePath, cached.absolutePath)
                image
            } finally { temp.delete() }
        }.getOrNull()
    }
    fun downloadAndApply(context: Context, id: Int, resolution: Int, apply: (File) -> Unit) {
        if (entries.none { it.id == id }) loadCatalog(context)
        val selected = variant(id, resolution) ?: throw java.io.IOException("This resolution is unavailable")
        val root = File(context.filesDir, "wallpapers").apply { mkdirs() }
        val temp = File(root, "next-${UUID.randomUUID()}.tmp")
        val current = File(root, "current.webp")
        try {
            download(context, selected.url, temp)
            if (temp.length() != selected.bytes) throw java.io.IOException("Incomplete wallpaper download")
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(temp.absolutePath, bounds)
            if (bounds.outWidth != selected.width || bounds.outHeight != selected.height)
                throw java.io.IOException("Wallpaper dimensions do not match the catalog")
            apply(temp)
            // Atomic replacement preserves the previous file until download and apply both succeed.
            android.system.Os.rename(temp.absolutePath, current.absolutePath)
            root.listFiles()?.filter { it.isFile && it.name.startsWith("next-") && it != current }?.forEach { it.delete() }
        } finally { temp.delete() }
    }
    fun downloadBytes(context: Context, id: Int, resolution: Int): ByteArray {
        if (entries.none { it.id == id }) loadCatalog(context)
        val selected = variant(id, resolution) ?: throw java.io.IOException("This resolution is unavailable")
        val bytes = downloadToBytes(context, selected.url)
        if (bytes.size.toLong() != selected.bytes) throw java.io.IOException("Incomplete wallpaper download")
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth != selected.width || bounds.outHeight != selected.height)
            throw java.io.IOException("Wallpaper dimensions do not match the catalog")
        return bytes
    }

    fun downloadAndApplyPrivate(context: Context, id: Int, resolution: Int, modeId: String) {
        val bytes = downloadBytes(context, id, resolution)
        LauncherWallpapers.applyBytes(context, bytes)
        PrivateModeWallpapers.saveWallpaper(context, modeId, bytes)
        HomeModeRepository.modeWallpaperFile(context, modeId).delete()
        clearActiveDownload(context)
    }

    fun clearActiveDownload(context: Context) {
        File(context.filesDir, "wallpapers/current.webp").delete()
    }
    private fun downloadToBytes(context: Context, address: String): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        if (address.startsWith("asset://")) {
            val assetPath = address.removePrefix("asset://")
            require(assetPath.matches(Regex("wallpapers/[a-z0-9-]+\\.webp"))) { "Invalid bundled wallpaper path" }
            context.assets.open(assetPath).use { input -> input.copyTo(output) }
        } else connection(address) { connection ->
            connection.inputStream.use { input -> input.copyTo(output) }
        }
        val bytes = output.toByteArray()
        if (bytes.isEmpty()) throw java.io.IOException("Wallpaper file was empty")
        return bytes
    }
    private fun download(context: Context, address: String, target: File) {
        if (address.startsWith("asset://")) {
            val assetPath = address.removePrefix("asset://")
            require(assetPath.matches(Regex("wallpapers/[a-z0-9-]+\\.webp"))) { "Invalid bundled wallpaper path" }
            context.assets.open(assetPath).use { input -> target.outputStream().use { output -> input.copyTo(output) } }
        } else connection(address) { connection ->
            connection.inputStream.use { input -> target.outputStream().use { output -> input.copyTo(output) } }
        }
        if (target.length() <= 0L) throw java.io.IOException("Wallpaper file was empty")
    }
    private fun <T> connection(address: String, read: (HttpURLConnection) -> T): T {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000; readTimeout = 30000; requestMethod = "GET"
        }
        try {
            if (connection.responseCode !in 200..299) throw java.io.IOException("Wallpaper server returned ${connection.responseCode}")
            return read(connection)
        } finally { connection.disconnect() }
    }
}
