package com.example.atelier

import org.json.JSONObject
import java.util.UUID

/** Portable tokens never include device-local image paths or private reference images. */
object AtelierPortable {
    const val MAX_BYTES = 90000
    fun encode(pkg: AestheticPackage): String = pkg.copy(
        customWallpaperUri = "", heroDrawableKey = "", isBuiltIn = false
    ).toJsonString()

    fun decode(raw: String): AestheticPackage? = runCatching {
        require(raw.toByteArray(Charsets.UTF_8).size <= MAX_BYTES)
        val json = JSONObject(raw)
        require(json.optInt("schemaVersion") in 1..AESTHETIC_PACKAGE_SCHEMA_VERSION)
        val pkg = requireNotNull(AestheticPackage.fromJsonString(raw))
        val safe = pkg.copy(id = "import_${UUID.randomUUID()}", customWallpaperUri = "",
            heroDrawableKey = "", isBuiltIn = false)
        require(validateAestheticPackage(safe).valid)
        safe
    }.getOrNull()

    fun css(pkg: AestheticPackage): String = with(pkg.colors) {
        listOf("--orbit-background" to backgroundHex, "--orbit-surface" to surfaceHex,
            "--orbit-primary" to primaryHex, "--orbit-secondary" to secondaryHex,
            "--orbit-text" to textPrimaryHex, "--orbit-border" to borderHex).joinToString(
            separator = "\n", prefix = ":root {\n", postfix = "\n}"
        ) { (key, value) ->
            val safe = value.takeIf { it.matches(Regex("^#[0-9a-fA-F]{6}$")) } ?: "#000000"
            "  $key: $safe;"
        }
    }

    fun workflow(pkg: AestheticPackage): String = JSONObject().apply {
        put("schema", "orbit.atelier.handoff")
        put("version", 1)
        put("aesthetic", JSONObject(encode(pkg)))
        put("targets", org.json.JSONArray(listOf("wallpapers", "posters", "code_studio")))
    }.toString()
}

data class AtelierCollection(val favorites: Set<String> = emptySet(), val groups: Map<String, String> = emptyMap()) {
    fun encode(): String = JSONObject().apply {
        put("favorites", org.json.JSONArray(favorites.toList()))
        put("groups", JSONObject(groups))
    }.toString()

    companion object {
        fun decode(raw: String): AtelierCollection = runCatching {
            val obj = JSONObject(raw)
            val f = obj.optJSONArray("favorites") ?: org.json.JSONArray()
            val g = obj.optJSONObject("groups") ?: JSONObject()
            AtelierCollection((0 until f.length()).map { f.optString(it) }.toSet(),
                g.keys().asSequence().associateWith { g.optString(it) })
        }.getOrDefault(AtelierCollection())
    }
}

data class AtelierAgentReport(val direction: String, val design: String, val audit: String)
