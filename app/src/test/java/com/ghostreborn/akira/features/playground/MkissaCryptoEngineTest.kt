package com.ghostreborn.akira.features.playground

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MkissaCryptoEngineTest {
    @Test fun derivesBuild193Mask() {
        assertEquals("9c1281116ae556291cd1257c814c3985689d86b826c75b625cb1544270ca5172",
            MkissaCryptoEngine.bytesToHex(MkissaCryptoEngine.deriveMask()))
    }

    @Test fun derivesBootstrapSignature() {
        assertEquals("38d38d66ca0fe31d57812ce75127f49de7584dd3143664befc18e64500e1cb7e",
            MkissaCryptoEngine.bootstrapSignature(5, "k7", "nexanime.app", "mkissa"))
    }

    @Test fun buildsBootstrapUrl() {
        assertEquals("https://api.mkissa.net/client-crypto/v1/bootstrap?buildId=193&k=k7",
            MkissaCryptoEngine.bootstrapUrl())
    }

    @Test fun derivesContentKeyFromPartB() {
        assertEquals("9c1383126ee0502e14d82f778d41378a788c94ab32d24d7544a84e596cd74f6d",
            MkissaCryptoEngine.bytesToHex(MkissaCryptoEngine.deriveContentKey(
                "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=")))
    }

    @Test fun selectsPreviousEpochDuringGraceWindow() {
        val epochLength = 315_360_000_000L
        assertEquals(listOf(4L, 5L), MkissaCryptoEngine.epochCandidates(5 * epochLength + 1))
        assertEquals(listOf(5L), MkissaCryptoEngine.epochCandidates(5 * epochLength + 86_400_001L))
    }

    @Test fun hashesExactGraphQlDocument() {
        val doc = "query Episode(${'$'}showId: String!, ${'$'}translationType: VaildTranslationTypeEnumType!, ${'$'}episodeString: String!) { episode(showId: ${'$'}showId, translationType: ${'$'}translationType, episodeString: ${'$'}episodeString) { episodeString } }"
        assertEquals("4755fe2687b310e9d6d47cd06bdb6ebf2873755a6aa66941c18b75889fa17657",
            MkissaCryptoEngine.queryHash(doc))
    }

    @Test fun requestMetadataRoundTripsThroughAesGcm() {
        val key = ByteArray(32) { it.toByte() }
        val hash = "4755fe2687b310e9d6d47cd06bdb6ebf2873755a6aa66941c18b75889fa17657"
        val encrypted = MkissaCryptoEngine.encryptRequestMetadata(key, 5, hash, 1_700_000_123_456L)
        assertEquals(MkissaCryptoEngine.requestMetadataJson(5, hash, 1_700_000_100_000L),
            MkissaCryptoEngine.decryptPayload(encrypted, key))
    }

    @Test fun rejectsTamperedAuthenticationTag() {
        val key = ByteArray(32) { (it * 3).toByte() }
        val blob = MkissaCryptoEngine.encryptEnvelope(key, ByteArray(12) { (it + 1).toByte() }, "{}".toByteArray())
        val bytes = MkissaCryptoEngine.base64Decode(blob)
        bytes[bytes.lastIndex] = (bytes.last().toInt() xor 1).toByte()
        assertTrue(runCatching { MkissaCryptoEngine.decryptPayload(MkissaCryptoEngine.base64Encode(bytes), key) }.isFailure)
    }
}
