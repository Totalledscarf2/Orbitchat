package com.example.core.local

import org.json.JSONObject

/** Logical paths only: never passed to File, WebView navigation or a shell. */
object CodeProjectFiles {
    const val ENTRY = "index.html"
    const val MAX_FILES = 64
    const val MAX_FILE_BYTES = 1_000_000
    const val MAX_PROJECT_BYTES = 5_000_000
    private val extensions = mapOf(
        "html" to "text/html", "css" to "text/css", "js" to "text/javascript",
        "mjs" to "text/javascript", "json" to "application/json", "svg" to "image/svg+xml",
        "txt" to "text/plain", "md" to "text/plain",
        "png" to "image/png", "jpg" to "image/jpeg", "jpeg" to "image/jpeg",
        "webp" to "image/webp", "gif" to "image/gif", "ico" to "image/x-icon"
    )

    fun mime(path: String): String = extensions[path.substringAfterLast('.', "").lowercase()]
        ?: throw IllegalArgumentException("Tipo de archivo no admitido: $path")

    fun isBinary(path: String): Boolean = mime(path).startsWith("image/") && !path.endsWith(".svg", true)

    fun assetContent(path: String, bytes: ByteArray): String {
        require(isBinary(path) && bytes.size in 1..MAX_FILE_BYTES) { "Imagen no admitida o superior a 1 MB." }
        val content = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        bytesFor(path, content) // verify the encoding before saving
        return content
    }

    fun bytesFor(path: String, content: String): ByteArray {
        if (!isBinary(path)) return content.toByteArray(Charsets.UTF_8)
        require(content.length <= ((MAX_FILE_BYTES + 2) / 3) * 4 && content.isNotBlank()) { "Imagen demasiado grande o vacía." }
        val bytes = android.util.Base64.decode(content, android.util.Base64.NO_WRAP)
        require(bytes.size in 1..MAX_FILE_BYTES) { "Imagen binaria inválida." }
        val matches = when (mime(path)) {
            "image/png" -> bytes.size > 8 && bytes.take(8).map { it.toInt() and 255 } == listOf(137,80,78,71,13,10,26,10)
            "image/jpeg" -> bytes.size > 3 && bytes.take(3).map { it.toInt() and 255 } == listOf(255,216,255)
            "image/gif" -> bytes.size > 6 && bytes.copyOfRange(0,6).toString(Charsets.US_ASCII) in setOf("GIF87a","GIF89a")
            "image/webp" -> bytes.size > 12 && bytes.copyOfRange(0,4).toString(Charsets.US_ASCII) == "RIFF" && bytes.copyOfRange(8,12).toString(Charsets.US_ASCII) == "WEBP"
            "image/x-icon" -> bytes.size > 4 && bytes.take(4).map { it.toInt() and 255 } == listOf(0,0,1,0)
            else -> false
        }
        require(matches) { "El contenido no coincide con el tipo de imagen de $path." }
        return bytes
    }

    fun validatePath(path: String): String {
        require(path.length in 1..180 && path.split('/').all { segment ->
            segment.length in 1..64 && segment.matches(Regex("[A-Za-z0-9_][A-Za-z0-9_.-]*")) &&
                segment != "." && segment != ".." && !segment.endsWith(".")
        }) { "Ruta de archivo inválida: $path" }
        mime(path)
        return path
    }

    fun validate(files: Map<String, String>) {
        require(files.size in 1..MAX_FILES && files[ENTRY]?.isNotBlank() == true) {
            "El proyecto necesita index.html y admite hasta $MAX_FILES archivos."
        }
        require(files.keys.map { it.lowercase() }.distinct().size == files.size) { "Rutas duplicadas por mayúsculas." }
        var total = 0L
        for ((path, content) in files) {
            validatePath(path)
            val bytes = bytesFor(path, content).size
            require(bytes <= MAX_FILE_BYTES) { "Archivo demasiado grande: $path" }
            total += bytes
        }
        require(total <= MAX_PROJECT_BYTES) { "El proyecto supera el límite local de 5 MB. No se guardó ningún cambio." }
    }

    fun asJson(files: Map<String, String>): JSONObject = JSONObject().apply {
        files.toSortedMap().forEach { (path, content) -> put(path, content) }
    }

    fun fromJson(json: JSONObject?): Map<String, String> {
        if (json == null) return emptyMap()
        return json.keys().asSequence().associateWith {
            validatePath(it)
            require(it != ENTRY) { "index.html pertenece al archivo principal." }
            json.getString(it)
        }
    }

    fun snapshotHash(files: Map<String, String>): String = codeStudioHash(asJson(files).toString())
}

fun OrbitCodeApp.projectFiles(): Map<String, String> = mapOf(CodeProjectFiles.ENTRY to htmlCode) + files
fun OrbitCodeAppVersion.projectFiles(): Map<String, String> = mapOf(CodeProjectFiles.ENTRY to htmlCode) + files
