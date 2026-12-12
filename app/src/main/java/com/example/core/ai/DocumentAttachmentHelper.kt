package com.example.core.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

data class OrbitDocumentAttachment(
    val id: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val isPdf: Boolean,
    val extractedText: String = "",
    val pdfBytes: ByteArray? = null
) {
    val extensionLabel: String
        get() {
            val ext = fileName.substringAfterLast('.', "").uppercase()
            return when {
                isPdf -> "PDF"
                ext.isNotBlank() && ext.length <= 6 -> ext
                else -> "TXT"
            }
        }
}

object DocumentAttachmentHelper {
    private const val MAX_PDF_BYTES = 4 * 1024 * 1024 // 4 MB safe inline payload
    private const val MAX_TEXT_READ_BYTES = 80 * 1024 // 80 KB text cap
    private const val MAX_TEXT_CHARS = 45_000

    private val supportedTextExtensions = setOf(
        "txt", "md", "markdown", "csv", "tsv", "json", "xml", "html", "htm",
        "kt", "kts", "java", "py", "js", "jsx", "ts", "tsx", "css", "scss",
        "yaml", "yml", "toml", "ini", "cfg", "conf", "properties", "gradle",
        "sql", "sh", "bash", "log", "c", "cpp", "h", "hpp", "cs", "go", "rs",
        "rb", "php", "swift", "dart", "svg"
    )

    fun formatHumanSize(bytes: Long): String {
        if (bytes <= 0L) return "archivo"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return "${kb.coerceAtLeast(1.0).toInt()} KB"
        val mb = kb / 1024.0
        return String.format("%.1f MB", mb)
    }

    fun buildTextDocumentsPromptBlock(documents: List<OrbitDocumentAttachment>): String {
        val textDocs = documents.filter { !it.isPdf && it.extractedText.isNotBlank() }.take(3)
        if (textDocs.isEmpty()) return ""
        return buildString {
            textDocs.forEach { doc ->
                appendLine("[DOCUMENTO ADJUNTO: ${doc.fileName} (${doc.mimeType})]")
                appendLine("```")
                appendLine(doc.extractedText.take(MAX_TEXT_CHARS))
                appendLine("```")
                appendLine()
            }
        }.trim()
    }

    suspend fun readDocumentAttachment(
        context: Context,
        uri: Uri
    ): Result<OrbitDocumentAttachment> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var displayName = "documento"
            var reportedSize = -1L

            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) {
                            cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                        }
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            reportedSize = cursor.getLong(sizeIdx)
                        }
                    }
                }

            val rawMime = resolver.getType(uri).orEmpty().lowercase()
            val ext = displayName.substringAfterLast('.', "").lowercase()
            val isPdf = rawMime == "application/pdf" || ext == "pdf"

            if (isPdf) {
                if (reportedSize > MAX_PDF_BYTES) {
                    throw IllegalArgumentException(
                        "El PDF \"$displayName\" supera el límite de 4 MB (${formatHumanSize(reportedSize)})."
                    )
                }
                val bytes = resolver.openInputStream(uri)?.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_PDF_BYTES) {
                            throw IllegalArgumentException("El PDF \"$displayName\" supera el límite de 4 MB.")
                        }
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                } ?: throw IllegalStateException("No se pudo abrir el PDF seleccionado.")

                if (bytes.isEmpty()) {
                    throw IllegalArgumentException("El PDF \"$displayName\" está vacío.")
                }

                OrbitDocumentAttachment(
                    id = "doc_${System.currentTimeMillis()}_${displayName.hashCode()}",
                    fileName = displayName,
                    mimeType = "application/pdf",
                    sizeBytes = bytes.size.toLong(),
                    isPdf = true,
                    extractedText = "",
                    pdfBytes = bytes
                )
            } else {
                val isSupportedTextMime = rawMime.startsWith("text/") ||
                    rawMime == "application/json" ||
                    rawMime == "application/xml" ||
                    rawMime == "application/javascript" ||
                    rawMime == "application/xhtml+xml" ||
                    ext in supportedTextExtensions

                if (!isSupportedTextMime) {
                    val label = ext.ifBlank { rawMime.ifBlank { "desconocido" } }
                    throw IllegalArgumentException(
                        "Formato no compatible ($label). Adjunta PDF o archivos de texto/código (TXT, MD, CSV, JSON, XML, HTML, código)."
                    )
                }

                val rawBytes = resolver.openInputStream(uri)?.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(4096)
                    var total = 0
                    while (total < MAX_TEXT_READ_BYTES) {
                        val toRead = minOf(buf.size, MAX_TEXT_READ_BYTES - total)
                        val read = input.read(buf, 0, toRead)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        total += read
                    }
                    out.toByteArray()
                } ?: throw IllegalStateException("No se pudo leer el archivo seleccionado.")

                val decoded = String(rawBytes, StandardCharsets.UTF_8)
                    .replace("\u0000", "")
                    .take(MAX_TEXT_CHARS)
                    .trim()

                if (decoded.isBlank()) {
                    throw IllegalArgumentException("El archivo \"$displayName\" está vacío.")
                }

                val finalSize = if (reportedSize > 0L) reportedSize else rawBytes.size.toLong()
                OrbitDocumentAttachment(
                    id = "doc_${System.currentTimeMillis()}_${displayName.hashCode()}",
                    fileName = displayName,
                    mimeType = rawMime.ifBlank { "text/plain" },
                    sizeBytes = finalSize,
                    isPdf = false,
                    extractedText = decoded,
                    pdfBytes = null
                )
            }
        }
    }
}
