// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core.catalog

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/**
 * The second generation of the catalog's files (docs/CATALOG_V2_PLAN.md, tools/catalog/publish.py): a small manifest
 * that names each file's SHA-256 and sizes, and the packed files it vouches for. The TV asks for the manifest first,
 * downloads a file only when its hash changed, and uses one only when its bytes are the ones the manifest names.
 *
 * Everything here comes from the network and is read as untrusted: a manifest that is off in any way is no manifest
 * (null), a file of another size or hash is refused, and unpacking stops at the size the manifest gave, so a small
 * file cannot unpack into a huge one.
 */
object CatalogFiles {
    const val MANIFEST_NAME = "manifest.json"
    const val CATALOG_NAME = "catalog-v2.json.gz"
    const val PEOPLE_NAME = "people-v1.json.gz"
    const val SERIES_NAME = "series-v1.json.gz"
    const val SUPPORTED_VERSION = 1

    /** A manifest is a few hundred characters; one far longer is something else. */
    const val MAX_MANIFEST_CHARS = 8_000

    /** The same limits the builder holds its files to (publish.py). */
    const val MAX_PACKED_BYTES = 4_000_000L
    const val MAX_UNPACKED_BYTES = 16_000_000L

    private val datePattern = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val hashPattern = Regex("^[0-9a-f]{64}$")
    private val json = Json { ignoreUnknownKeys = true }

    /** One file as the manifest names it: the packed bytes' SHA-256 (lower-case hex) and size, and the size unpacked. */
    data class Listed(val name: String, val sha256: String, val size: Long, val rawSize: Long)

    /** The day the files were built (ISO), the catalog, and the people and film series indexes when they were published. */
    data class Manifest(val generated: String, val catalog: Listed, val people: Listed?, val series: Listed? = null)

    @Serializable
    private data class ManifestFile(val version: Int = 0, val generated: String = "", val files: Map<String, Entry> = emptyMap())

    @Serializable
    private data class Entry(val sha256: String = "", val size: Long = 0, val rawSize: Long = 0)

    /** The manifest in [text]; null when it is not one this version can use. A file it names beyond the three known is ignored. */
    fun parseManifest(text: String): Manifest? {
        if (text.length > MAX_MANIFEST_CHARS) return null
        val file = try {
            json.decodeFromString(ManifestFile.serializer(), text)
        } catch (e: IllegalArgumentException) {
            return null
        }
        if (file.version != SUPPORTED_VERSION || !datePattern.matches(file.generated)) return null
        val catalog = file.files[CATALOG_NAME]?.let { listed(CATALOG_NAME, it) } ?: return null
        // A people entry that is off costs the people, not the catalog.
        val people = file.files[PEOPLE_NAME]?.let { listed(PEOPLE_NAME, it) }
        // The same for the film series: an entry that is off costs the series alone.
        val series = file.files[SERIES_NAME]?.let { listed(SERIES_NAME, it) }
        return Manifest(file.generated, catalog, people, series)
    }

    private fun listed(name: String, entry: Entry): Listed? {
        if (!hashPattern.matches(entry.sha256)) return null
        if (entry.size !in 1..MAX_PACKED_BYTES || entry.rawSize !in 1..MAX_UNPACKED_BYTES) return null
        return Listed(name, entry.sha256, entry.size, entry.rawSize)
    }

    /** Whether [packed] is the file the manifest names: the same size and the same SHA-256. */
    fun vouchesFor(listed: Listed, packed: ByteArray): Boolean =
        packed.size.toLong() == listed.size && sha256(packed) == listed.sha256

    /**
     * The text inside [packed] (gzip, UTF-8), only when the manifest vouches for the file and it unpacks to exactly
     * the size the manifest gave; null otherwise. Never reads past that size.
     */
    fun unpack(listed: Listed, packed: ByteArray): String? {
        if (!vouchesFor(listed, packed)) return null
        val limit = listed.rawSize.coerceAtMost(MAX_UNPACKED_BYTES).toInt()
        return try {
            GZIPInputStream(ByteArrayInputStream(packed)).use { input ->
                val out = ByteArrayOutputStream(limit.coerceAtMost(1 shl 20))
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    // One byte over the size the manifest gave is already another file.
                    if (out.size() + n > limit) return null
                    out.write(buffer, 0, n)
                }
                if (out.size() != limit) null else out.toString(Charsets.UTF_8.name())
            }
        } catch (e: IOException) {
            null
        }
    }

    fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
}
