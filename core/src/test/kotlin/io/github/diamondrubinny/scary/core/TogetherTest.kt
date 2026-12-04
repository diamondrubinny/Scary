// SPDX-License-Identifier: Apache-2.0
// Powered by SCARY · Open source · https://github.com/diamondrubinny/Scary
// Copyright 2026 diamondrubinny. See the LICENSE and NOTICE files.

package io.github.diamondrubinny.scary.core

import io.github.diamondrubinny.scary.core.together.Together
import io.github.diamondrubinny.scary.core.together.Together.In
import io.github.diamondrubinny.scary.core.together.Together.Out
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TogetherTest {
    @Test
    fun `codes are typed loosely and read strictly`() {
        assertEquals("ABCDEFGH", Together.normalizeCode(" abcd-efgh "))
        assertNull(Together.normalizeCode("ABCD0FGH"))
        assertNull(Together.normalizeCode("ABC"))
        assertEquals("ABCD EFGH", Together.spaced("ABCDEFGH"))
    }

    @Test
    fun `what a TV sends is what the relay expects`() {
        assertEquals(
            """{"t":"create","name":"Dani","film":{"imdb":"tt0081505","title":"The Shining","hash":"aabbccddeeff00112233445566778899aabbccdd"}}""",
            Together.encode(Out.Create("Dani", Together.Film("tt0081505", "The Shining", "aabbccddeeff00112233445566778899aabbccdd"))),
        )
        assertEquals("""{"t":"position","at":61000,"playing":true}""", Together.encode(Out.Position(61_000, true)))
        assertEquals("""{"t":"join","code":"ABCDEFGH","name":"Avi"}""", Together.encode(Out.Join("ABCDEFGH", "Avi")))
    }

    @Test
    fun `what the relay says is read strictly`() {
        assertEquals(In.Created("ABCDEFGH"), Together.decode("""{"t":"created","code":"ABCDEFGH"}"""))
        assertEquals(
            In.Joined(Together.Film("tt0081505", "The Shining"), listOf("Dani")),
            Together.decode("""{"t":"joined","film":{"imdb":"tt0081505","title":"The Shining"},"names":["Dani"]}"""),
        )
        assertEquals(In.Relayed("Dani", Out.Pause(61_000)), Together.decode("""{"t":"relay","from":"Dani","m":{"t":"pause","at":61000}}"""))
        assertEquals(In.Failed(Together.Error.FULL), Together.decode("""{"t":"error","e":"full"}"""))
        // A direction override in a name never reaches the screen.
        assertEquals(In.PeerJoined("Avi"), Together.decode("""{"t":"peer_joined","name":"A‮vi"}"""))
        for (bad in listOf(
            "nonsense",
            """{"t":"relay","from":"Dani","m":{"t":"pause","at":-5}}""",
            """{"t":"relay","from":"Dani","m":{"t":"pause","at":"5"}}""",
            """{"t":"relay","from":"Dani","m":{"t":"create","name":"x","film":{"imdb":"tt0081505"}}}""",
            """{"t":"joined","film":{"imdb":"bad"},"names":[]}""",
            """{"t":"joined","film":{"imdb":"tt0081505","hash":"xyz"},"names":[]}""",
            """{"t":"error","e":"something"}""",
            """{"t":"created","code":"ABCD0FGH"}""",
        )) {
            assertNull(bad, Together.decode(bad))
        }
    }

    @Test
    fun `the TV behind jumps to the other only past two seconds`() {
        // Close enough: nothing.
        assertNull(Together.catchUp(mineMs = 60_000, theirMs = 59_000, theirsPlaying = true, ageMs = 500))
        // The other played on for the second since it spoke: 61 s, and this TV is at 58 s.
        assertEquals(61_000L, Together.catchUp(mineMs = 58_000, theirMs = 60_000, theirsPlaying = true, ageMs = 1_000))
        // Paused there: no going on.
        assertEquals(60_000L, Together.catchUp(mineMs = 57_000, theirMs = 60_000, theirsPlaying = false, ageMs = 4_000))
    }

    @Test
    fun `the page for a friend without SCARY is the relay's own, with the code after the hash`() {
        assertEquals("https://sync.example.net/together", Together.webLink("wss://sync.example.net/sync"))
        assertEquals("https://sync.example.net/together#ABCDEFGH", Together.webLink("wss://sync.example.net/sync", "abcd efgh"))
        assertEquals("https://sync.example.net/together", Together.webLink("wss://sync.example.net/sync", "bad"))
        assertNull(Together.webLink("ws://sync.example.net/sync"))
        assertNull(Together.webLink("wss://evil.net/x?y=/sync"))
    }

    @Test
    fun `a room to choose in has no film, and its lists keep every rule`() {
        assertEquals("""{"t":"create","name":"Dani"}""", Together.encode(Out.Create("Dani", null)))
        assertEquals(In.Joined(null, listOf("Dani")), Together.decode("""{"t":"joined","names":["Dani"]}"""))
        // A film that is there but broken still drops the message.
        assertNull(Together.decode("""{"t":"joined","film":{"imdb":"bad"},"names":["Dani"]}"""))

        val ids = listOf("tt0081505", "tt0070047")
        assertEquals("""{"t":"candidates","ids":["tt0081505","tt0070047"]}""", Together.encode(Out.Candidates(ids)))
        assertEquals(
            In.Relayed("Dani", Out.Candidates(ids)),
            Together.decode("""{"t":"relay","from":"Dani","m":{"t":"candidates","ids":["tt0081505","tt0070047"]}}"""),
        )
        assertEquals(
            In.Relayed("Avi", Out.Likes(emptyList())),
            Together.decode("""{"t":"relay","from":"Avi","m":{"t":"likes","ids":[]}}"""),
        )
        assertEquals(
            In.Relayed("Dani", Out.Choose(Together.Film("tt0081505", "The Shining"))),
            Together.decode(Together.encode(Out.Choose(Together.Film("tt0081505", "The Shining"))).let { """{"t":"relay","from":"Dani","m":$it}""" }),
        )
        val tooMany = (1..31).joinToString(",") { "\"tt${1000000 + it}\"" }
        for (bad in listOf(
            """{"t":"relay","from":"Dani","m":{"t":"likes","ids":["tt0081505","tt0081505"]}}""",
            """{"t":"relay","from":"Dani","m":{"t":"likes","ids":["nope"]}}""",
            """{"t":"relay","from":"Dani","m":{"t":"likes","ids":[42]}}""",
            """{"t":"relay","from":"Dani","m":{"t":"likes","ids":[$tooMany]}}""",
            """{"t":"relay","from":"Dani","m":{"t":"choose"}}""",
        )) {
            assertNull(bad, Together.decode(bad))
        }
    }
}
