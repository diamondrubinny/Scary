// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core

import io.github.diamondrubinny.scary.core.catalog.CatalogFiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class CatalogFilesTest {
    private fun gzip(text: String): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(text.toByteArray(Charsets.UTF_8)) }
        return out.toByteArray()
    }

    private fun entry(packed: ByteArray, rawSize: Int, sha256: String = CatalogFiles.sha256(packed), size: Int = packed.size) =
        """{"sha256":"$sha256","size":$size,"rawSize":$rawSize,"films":3}"""

    private fun manifest(files: String, version: Int = 1, generated: String = "2026-12-19") =
        """{"version":$version,"generated":"$generated","files":{$files}}"""

    private val text = """{"version":2,"films":["שלום"]}""" + "\n"
    private val packed = gzip(text)
    private val rawSize = text.toByteArray(Charsets.UTF_8).size

    @Test
    fun `sha256 is the well-known one`() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", CatalogFiles.sha256("abc".toByteArray()))
    }

    @Test
    fun `a manifest names the catalog, and the people when there are any`() {
        val both = CatalogFiles.parseManifest(manifest(""""catalog-v2.json.gz":${entry(packed, rawSize)},"people-v1.json.gz":${entry(packed, rawSize)},"later.json.gz":{"sha256":"x"}"""))
        assertNotNull(both)
        assertEquals("2026-12-19", both!!.generated)
        assertEquals(CatalogFiles.CATALOG_NAME, both.catalog.name)
        assertEquals(packed.size.toLong(), both.catalog.size)
        assertEquals(CatalogFiles.PEOPLE_NAME, both.people!!.name)
        val alone = CatalogFiles.parseManifest(manifest(""""catalog-v2.json.gz":${entry(packed, rawSize)}"""))
        assertNull(alone!!.people)
        // A people entry that is off costs the people, not the catalog.
        val half = CatalogFiles.parseManifest(manifest(""""catalog-v2.json.gz":${entry(packed, rawSize)},"people-v1.json.gz":{"sha256":"zz","size":1,"rawSize":1}"""))
        assertNotNull(half)
        assertNull(half!!.people)
    }

    @Test
    fun `a manifest names the film series when there are any, and one that is off costs the series alone`() {
        val good = """"catalog-v2.json.gz":${entry(packed, rawSize)},"people-v1.json.gz":${entry(packed, rawSize)}"""
        val all = CatalogFiles.parseManifest(manifest("""$good,"series-v1.json.gz":${entry(packed, rawSize)}"""))
        assertEquals(CatalogFiles.SERIES_NAME, all!!.series!!.name)
        assertEquals(CatalogFiles.sha256(packed), all.series!!.sha256)
        assertNull("A catalog published without the series has none", CatalogFiles.parseManifest(manifest(good))!!.series)
        val half = CatalogFiles.parseManifest(manifest("""$good,"series-v1.json.gz":{"sha256":"zz","size":1,"rawSize":1}"""))
        assertNull(half!!.series)
        assertNotNull(half.people)
    }

    @Test
    fun `a manifest that is off in any way is no manifest`() {
        val good = """"catalog-v2.json.gz":${entry(packed, rawSize)}"""
        assertNull("not json", CatalogFiles.parseManifest("<html>"))
        assertNull("another version", CatalogFiles.parseManifest(manifest(good, version = 2)))
        assertNull("no date", CatalogFiles.parseManifest(manifest(good, generated = "today")))
        assertNull("no catalog", CatalogFiles.parseManifest(manifest(""""people-v1.json.gz":${entry(packed, rawSize)}""")))
        assertNull("a hash that is none", CatalogFiles.parseManifest(manifest(""""catalog-v2.json.gz":${entry(packed, rawSize, sha256 = "ABC")}""")))
        assertNull("upper case is not how the builder writes it", CatalogFiles.parseManifest(manifest(""""catalog-v2.json.gz":${entry(packed, rawSize, sha256 = CatalogFiles.sha256(packed).uppercase())}""")))
        assertNull("no size", CatalogFiles.parseManifest(manifest(""""catalog-v2.json.gz":${entry(packed, rawSize, size = 0)}""")))
        assertNull("a file over the limit", CatalogFiles.parseManifest(manifest(""""catalog-v2.json.gz":${entry(packed, rawSize, size = 4_000_001)}""")))
        assertNull("an unpacked size over the limit", CatalogFiles.parseManifest(manifest(""""catalog-v2.json.gz":${entry(packed, 16_000_001)}""")))
        assertNull("too long to be a manifest", CatalogFiles.parseManifest(manifest(good) + " ".repeat(CatalogFiles.MAX_MANIFEST_CHARS)))
    }

    @Test
    fun `a file is used only when the manifest vouches for its bytes`() {
        val listed = CatalogFiles.parseManifest(manifest(""""catalog-v2.json.gz":${entry(packed, rawSize)}"""))!!.catalog
        assertTrue(CatalogFiles.vouchesFor(listed, packed))
        assertEquals(text, CatalogFiles.unpack(listed, packed))
        // One bit changed, one byte more, one byte less: another file.
        val flipped = packed.copyOf().also { it[it.size / 2] = (it[it.size / 2].toInt() xor 1).toByte() }
        assertFalse(CatalogFiles.vouchesFor(listed, flipped))
        assertNull(CatalogFiles.unpack(listed, flipped))
        assertNull(CatalogFiles.unpack(listed, packed + 0.toByte()))
        assertNull(CatalogFiles.unpack(listed, packed.copyOf(packed.size - 1)))
    }

    @Test
    fun `unpacking stops at the size the manifest gave`() {
        // A small file that unpacks to far more than it said: refused, without unpacking it all.
        val bomb = gzip("0".repeat(5_000_000))
        val claimsLittle = CatalogFiles.Listed(CatalogFiles.CATALOG_NAME, CatalogFiles.sha256(bomb), bomb.size.toLong(), 1_000)
        assertNull(CatalogFiles.unpack(claimsLittle, bomb))
        // A file that unpacks to less than it said is not the file either.
        val claimsMore = CatalogFiles.Listed(CatalogFiles.CATALOG_NAME, CatalogFiles.sha256(packed), packed.size.toLong(), rawSize + 1L)
        assertNull(CatalogFiles.unpack(claimsMore, packed))
        // Bytes that are no gzip at all.
        val plain = text.toByteArray(Charsets.UTF_8)
        assertNull(CatalogFiles.unpack(CatalogFiles.Listed(CatalogFiles.CATALOG_NAME, CatalogFiles.sha256(plain), plain.size.toLong(), plain.size.toLong()), plain))
    }
}
