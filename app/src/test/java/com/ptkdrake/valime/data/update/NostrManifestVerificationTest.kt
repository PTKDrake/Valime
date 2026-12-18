package com.ptkdrake.valime.data.update

import java.security.MessageDigest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies the Nostr update channel against a manifest signed the way the publish script signs one.
 *
 * It exercises the whole chain the app runs: NIP-01 id re-serialization, the d-tag check, and the
 * secp256k1 Schnorr verification.
 *
 * This is the test that would have caught the release being silently broken: R8 had shrunk the
 * secp256k1 JNI backend away, `Secp256k1.verifySchnorr` threw ExceptionInInitializerError, and
 * `runCatching { ... }.getOrDefault(false)` turned that into "signature invalid" — so every
 * release build rejected every manifest and the channel was inert.
 */
class NostrManifestVerificationTest {

    private val json = Json { ignoreUnknownKeys = true }
    private val manifestJson = """{"version":"0.1.54","changelog":"Grouped downloads by series, pinned caption appearance preview, robust stream resolution fallback for embeds & HLS, and cold-start recovery.","apkUrl":"https://github.com/PTKDrake/Valime/releases/latest/download/Valime.apk","sizeBytes":15022786}"""

    private fun event() = TestNostrSigner.sign(manifestJson, NostrUpdateSource.MANIFEST_D_TAG)

    private fun NostrEvent.isValid() = isValidSignedBy(
        TestNostrSigner.pubkeyHex,
        NostrUpdateSource.MANIFEST_KIND,
        NostrUpdateSource.MANIFEST_D_TAG,
    )

    @Test
    fun `a signed manifest event passes full NIP-01 verification`() {
        val event = event()
        assertEquals(NostrUpdateSource.MANIFEST_KIND, event.kind)
        // NIP-01's id, written out by hand rather than by the code under test.
        val preimage = "[0,\"" + event.pubkey + "\"," + event.createdAt + "," + event.kind +
            ",[[\"d\",\"" + NostrUpdateSource.MANIFEST_D_TAG + "\"]]," + JsonPrimitive(manifestJson).toString() + "]"
        val expectedId = MessageDigest.getInstance("SHA-256").digest(preimage.toByteArray())
            .joinToString("") { "%02x".format(it) }
        assertEquals(expectedId, event.computeEventIdHex())
        // ...and the Schnorr signature must check out against the signing key.
        assertTrue("signed manifest must verify", event.isValid())
    }

    @Test
    fun `the manifest parses into an installable update`() {
        val info = event().parseManifest(json)
        assertEquals("0.1.54", info.version)
        assertTrue("apk must be fetched over TLS", info.apkUrl.startsWith("https://"))
        assertTrue("size should be populated", info.sizeBytes > 0)
    }

    /** Manifests published before the flavor split have no variants; a TV must still update. */
    @Test
    fun `a legacy manifest still gives a TV something to install`() {
        val info = event().parseManifest(json, isTv = true)
        assertEquals("0.1.54", info.version)
        assertTrue("falls back to the single apkUrl", info.apkUrl.endsWith("Valime.apk"))
    }

    @Test
    fun `each form factor takes its own variant when the manifest offers them`() {
        val withVariants = event().copy(
            content = """
                {"version":"0.1.56","apkUrl":"https://example.test/Valime.apk","sizeBytes":11,
                 "variants":{
                   "mobile":{"url":"https://example.test/Valime.apk","sizeBytes":11},
                   "tv":{"url":"https://example.test/Valime_tv.apk","sizeBytes":22}}}
            """.trimIndent(),
        )
        val tv = withVariants.parseManifest(json, isTv = true)
        assertEquals("https://example.test/Valime_tv.apk", tv.apkUrl)
        assertEquals(22L, tv.sizeBytes)

        val phone = withVariants.parseManifest(json, isTv = false)
        assertEquals("https://example.test/Valime.apk", phone.apkUrl)
        assertEquals(11L, phone.sizeBytes)
    }

    @Test
    fun `the build number is read when published and absent otherwise`() {
        assertEquals(null, event().parseManifest(json).build)
        val withBuild = event().copy(
            content = """
                {"version":"0.1.80","versionCode":82,"apkUrl":"https://example.test/Valime.apk",
                 "variants":{"tv":{"url":"https://example.test/Valime_tv.apk","versionCode":83}}}
            """.trimIndent(),
        )
        assertEquals(82, withBuild.parseManifest(json, isTv = false).build)
        // A variant's own number wins, like its URL and size do.
        assertEquals(83, withBuild.parseManifest(json, isTv = true).build)
    }

    @Test
    fun `a manifest with only a mobile variant does not strand a TV`() {
        val mobileOnly = event().copy(
            content = """
                {"version":"0.1.56","apkUrl":"https://example.test/Valime.apk",
                 "variants":{"mobile":{"url":"https://example.test/Valime.apk"}}}
            """.trimIndent(),
        )
        assertEquals(
            "https://example.test/Valime.apk",
            mobileOnly.parseManifest(json, isTv = true).apkUrl,
        )
    }

    @Test
    fun `a tampered manifest is rejected`() {
        // Same signature, different content: the id no longer matches, so it must not be trusted.
        val forged = event().copy(content = event().content.replace("0.1.54", "9.9.9"))
        assertTrue("control: the untouched event verifies", event().isValid())
        assertFalse("content tampering must fail verification", forged.isValid())
    }

    @Test
    fun `an event from another key is rejected`() {
        val impostor = event().copy(pubkey = "0".repeat(64))
        assertFalse("only the signing key is trusted", impostor.isValid())
        // And the app's own key does not accept what the test key signed.
        assertFalse(event().isValidManifest())
    }
}
