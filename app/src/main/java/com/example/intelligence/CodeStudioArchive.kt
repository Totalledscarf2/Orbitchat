package com.example.intelligence

import com.example.core.local.CodeProjectFiles
import com.example.core.local.codeStudioHash
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

internal const val ARCHIVE_MANIFEST = "orbit-project.json"
internal data class CodeArchiveSnapshot(val title: String, val files: Map<String, String>)

internal fun decodeProjectBytes(path: String, bytes: ByteArray): String {
    CodeProjectFiles.validatePath(path)
    require(bytes.size <= CodeProjectFiles.MAX_FILE_BYTES) { "Archivo demasiado grande: $path" }
    return if (CodeProjectFiles.isBinary(path)) CodeProjectFiles.assetContent(path, bytes)
    else Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
}

/** Deliberately conservative scan: blocks familiar credential formats, not a guarantee of no secrets. */
internal fun credentialWarnings(files: Map<String, String>): List<String> {
    val markers = Regex("""-----BEGIN [A-Z ]*PRIVATE KEY-----|github_pat_[A-Za-z0-9_]{20,}|gh[pousr]_[A-Za-z0-9]{20,}|sk-or-v1-[A-Za-z0-9_-]{20,}|sk-(?:proj-)?[A-Za-z0-9_-]{24,}|AIza[A-Za-z0-9_-]{35}|AKIA[0-9A-Z]{16}""")
    return files.filter { (path, content) -> !CodeProjectFiles.isBinary(path) && markers.containsMatchIn(content) }.keys.sorted()
}

internal fun validateExport(files: Map<String, String>) {
    CodeProjectFiles.validate(files)
    val warnings = credentialWarnings(files)
    require(warnings.isEmpty()) { "Posibles credenciales en: ${warnings.joinToString()}. Elimínalas antes de exportar o publicar." }
}

internal fun readBounded(stream: InputStream, max: Int): ByteArray {
    val buffer = ByteArray(8192)
    val output = ByteArrayOutputStream()
    while (true) {
        val n = stream.read(buffer)
        if (n < 0) return output.toByteArray()
        require(output.size() + n <= max) { "Archivo o archivo comprimido demasiado grande." }
        output.write(buffer, 0, n)
    }
}

internal object CodeStudioArchive {
    fun write(output: OutputStream, title: String, source: Map<String, String>, pwa: Boolean) {
        validateExport(source)
        val files = if (pwa) pwaFiles(title, source) else source
        validateExport(files)
        require(files.keys.none { it.equals(ARCHIVE_MANIFEST,true) }) { "La ruta $ARCHIVE_MANIFEST está reservada para el manifiesto de exportación." }
        val manifest = JSONObject().put("format", 1).put("title", title.take(120)).put("pwa", pwa)
            .put("files", JSONArray(files.toSortedMap().map { (path, content) ->
                val bytes = CodeProjectFiles.bytesFor(path, content)
                JSONObject().put("path", path).put("sha256", codeStudioHash(bytes)).put("bytes", bytes.size)
            }))
        ZipOutputStream(output).use { zip ->
            for ((path, content) in files.toSortedMap()) {
                zip.putNextEntry(ZipEntry(path).apply { time = 0L })
                zip.write(CodeProjectFiles.bytesFor(path, content))
                zip.closeEntry()
            }
            zip.putNextEntry(ZipEntry(ARCHIVE_MANIFEST).apply { time = 0L })
            zip.write(manifest.toString().toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
    }

    /** Read in memory, never extract a ZIP entry to a filesystem path. */
    fun read(input: InputStream, fallback: String): CodeArchiveSnapshot {
        val files = linkedMapOf<String, String>()
        val names = mutableSetOf<String>()
        var manifest: JSONObject? = null
        var bytes = 0L
        var entries = 0
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(++entries <= CodeProjectFiles.MAX_FILES + 32) { "Demasiadas entradas en el ZIP." }
                val path = entry.name
                if (entry.isDirectory) {
                    val logical = path.removeSuffix("/")
                    require(logical.isNotEmpty() && logical.length <= 150 && logical.split('/').all { it.matches(Regex("[A-Za-z0-9_][A-Za-z0-9_.-]{0,63}")) && it != "." && it != ".." })
                    require(zip.read() == -1) { "Directorio ZIP con contenido." }
                    zip.closeEntry()
                    continue
                }
                require(names.add(path.lowercase())) { "Entrada duplicada: $path" }
                if (path != ARCHIVE_MANIFEST) CodeProjectFiles.validatePath(path)
                require(files.size < CodeProjectFiles.MAX_FILES || path == ARCHIVE_MANIFEST)
                val limit = if (path == ARCHIVE_MANIFEST) 64_000 else CodeProjectFiles.MAX_FILE_BYTES
                val payload = readBounded(zip, limit)
                bytes += payload.size
                require(bytes <= CodeProjectFiles.MAX_PROJECT_BYTES + 64_000L) { "El ZIP supera el límite descomprimido." }
                if (path == ARCHIVE_MANIFEST) manifest = JSONObject(Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(payload)).toString())
                else files[path] = decodeProjectBytes(path, payload)
                zip.closeEntry()
            }
        }
        CodeProjectFiles.validate(files)
        require(isCompleteCodeStudioHtml(files.getValue(CodeProjectFiles.ENTRY))) { "El ZIP necesita index.html completo en la raíz." }
        manifest?.let { meta ->
            require(meta.getInt("format") == 1) { "Formato de archivo no compatible." }
            val listed = meta.getJSONArray("files")
            require(listed.length() == files.size)
            val seen = mutableSetOf<String>()
            for (i in 0 until listed.length()) {
                val record = listed.getJSONObject(i)
                val path = record.getString("path")
                require(seen.add(path))
                val payload = CodeProjectFiles.bytesFor(path, files.getValue(path))
                check(record.getInt("bytes") == payload.size && record.getString("sha256") == codeStudioHash(payload)) { "Hash de archivo incorrecto: $path" }
            }
        }
        return CodeArchiveSnapshot(manifest?.optString("title")?.takeIf { it.isNotBlank() }?.take(120) ?: fallback, files.toMap())
    }

    fun pwaFiles(title: String, source: Map<String, String>): Map<String, String> {
        validateExport(source)
        val reserved = listOf("orbit-pwa/manifest.json", "orbit-pwa/icon-192.png", "orbit-pwa/icon-512.png", "orbit-pwa/register.js", "orbit-sw.js")
        require(reserved.none { target -> source.keys.any { it.equals(target, true) } }) {
            "El proyecto ya contiene archivos PWA reservados. Exporta ZIP sin regenerar el kit."
        }
        // Keep file URLs relative to the deployment directory (including GitHub project Pages).
        val name = title.take(80).ifBlank { "Orbit App" }
        val manifest = JSONObject().put("id", "../").put("name", name).put("short_name", name.take(20))
            .put("start_url", "../index.html").put("scope", "../").put("display", "standalone")
            .put("background_color", "#101726").put("theme_color", "#101726")
            .put("icons", JSONArray(listOf(192,512).map { size ->
                JSONObject().put("src", "icon-$size.png").put("sizes", "${size}x$size").put("type","image/png").put("purpose","any")
            }))
        // Relocate only known root-relative project references in exported HTML/CSS.
        // Never rewrite arbitrary URLs, JavaScript strings or the saved source snapshot.
        val relocated=source.mapValues { (path,content) ->
            val up="../".repeat(path.count { it=='/' })
            if (path.endsWith(".html",true)) Regex("""(?i)(\b(?:href|src)\s*=\s*["'])/([^/"']+[^"']*)(["'])""").replace(content) { match ->
                val target=match.groupValues[2]
                if(target.substringBefore('?').substringBefore('#') in source) match.groupValues[1]+up+target+match.groupValues[3] else match.value
            } else if(path.endsWith(".css",true)) Regex("""(?i)(url\(\s*["']?)/([^/"')]+[^"')]*)(["']?\s*\))""").replace(content) { match ->
                val target=match.groupValues[2].trim()
                if(target.substringBefore('?').substringBefore('#') in source) match.groupValues[1]+up+target+match.groupValues[3] else match.value
            } else content
        }
        val index = relocated.getValue(CodeProjectFiles.ENTRY)
        require(isCompleteCodeStudioHtml(index))
        val entry = Regex("(?is)</head\\s*>").find(index)
        val link = "<link rel=\"manifest\" href=\"orbit-pwa/manifest.json\"><meta name=\"theme-color\" content=\"#101726\"><script defer src=\"orbit-pwa/register.js\"></script>"
        val root = Regex("(?is)<html(?:\\s[^>]*)?>").find(index)
        val head = if (entry != null) index.substring(0, entry.range.first) + link + index.substring(entry.range.first)
            else if (root != null) index.substring(0,root.range.last+1) + "<head>$link</head>" + index.substring(root.range.last+1) else error("HTML inválido.")
        val resources = source.keys + reserved
        val cacheName = "orbit-" + CodeProjectFiles.snapshotHash(source).take(20)
        val urls = JSONArray(listOf("./") + resources.sorted().map { "./$it" }).toString()
        val worker = """
            const CACHE = "$cacheName" + ":" + self.registration.scope;
            const FILES = $urls;
            self.addEventListener('install', event => event.waitUntil(caches.open(CACHE).then(cache => cache.addAll(FILES))));
            self.addEventListener('activate', event => event.waitUntil(self.clients.claim()));
            self.addEventListener('fetch', event => {
              if (event.request.method !== 'GET') return;
              const request = new URL(event.request.url);
              const allowed = FILES.some(path => request.href === new URL(path, self.registration.scope).href);
              if (!allowed) return;
              event.respondWith(caches.open(CACHE).then(cache => cache.match(event.request)).then(hit => hit || fetch(event.request)));
            });
        """.trimIndent()
        val registration = """
            if ('serviceWorker' in navigator && window.isSecureContext) {
              const script = document.currentScript;
              navigator.serviceWorker.register(new URL('../orbit-sw.js', script.src)).catch(error => console.warn('Orbit PWA', error));
            }
        """.trimIndent()
        val result = relocated + (CodeProjectFiles.ENTRY to head) + mapOf(
            "orbit-pwa/manifest.json" to manifest.toString(),
            "orbit-pwa/icon-192.png" to icon(name,192),
            "orbit-pwa/icon-512.png" to icon(name,512),
            "orbit-pwa/register.js" to registration,
            "orbit-sw.js" to worker
        )
        CodeProjectFiles.validate(result)
        return result
    }

    private fun icon(title: String, size: Int): String {
        val output=ByteArrayOutputStream()
        output.write(byteArrayOf(137.toByte(),80,78,71,13,10,26,10))
        fun chunk(name: String,data: ByteArray) {
            val type=name.toByteArray(Charsets.US_ASCII)
            val writer=java.io.DataOutputStream(output)
            writer.writeInt(data.size);writer.write(type);writer.write(data)
            val crc=java.util.zip.CRC32().apply {update(type);update(data)}
            writer.writeInt(crc.value.toInt())
        }
        val header=ByteArrayOutputStream().also { buffer ->
            java.io.DataOutputStream(buffer).apply { writeInt(size);writeInt(size);writeByte(8);writeByte(6);writeByte(0);writeByte(0);writeByte(0) }
        }.toByteArray()
        chunk("IHDR",header)
        val pixels=ByteArrayOutputStream()
        val hue=(codeStudioHash(title).take(2).toInt(16) % 80)
        java.util.zip.DeflaterOutputStream(pixels).use { zipped ->
            for(y in 0 until size) {
                zipped.write(0)
                for(x in 0 until size) {
                    val a=(x+.5-size/2.0)/size
                    val b=(y+.5-size/2.0)/size
                    val u=a*.866+b*.5;val v=-a*.5+b*.866
                    val ring=kotlin.math.sqrt(u*u/.16+v*v/.045)
                    val planet=kotlin.math.sqrt(a*a+b*b)
                    val rgb=when {
                        planet<.19 -> intArrayOf(95+hue,166,245)
                        kotlin.math.abs(ring-1.0)<.065 -> intArrayOf(167,211,255)
                        else -> intArrayOf(16,23,38)
                    }
                    zipped.write(rgb[0]);zipped.write(rgb[1]);zipped.write(rgb[2]);zipped.write(255)
                }
            }
        }
        chunk("IDAT",pixels.toByteArray());chunk("IEND",byteArrayOf())
        return CodeProjectFiles.assetContent("icon.png",output.toByteArray())
    }
}
