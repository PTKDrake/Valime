package com.ptkdrake.valime.data.update

import fr.acinq.secp256k1.Secp256k1
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

/**
 * Signs Nostr events with a fixed test key, the way `scripts/nostr_update.py` signs them with the
 * project key.
 *
 * The suite used to verify a manifest captured from a relay, but that event's content was later
 * edited (a placeholder put in its URL), so its id no longer matched and the event could not be
 * fetched again: a replaceable event is gone from relays as soon as a newer one replaces it. A
 * signature made here keeps the whole chain under test — id re-serialization, d-tag, Schnorr —
 * without depending on a key or an event this project does not hold.
 */
internal object TestNostrSigner {
    /** The key Anilili signed its real manifests and announcements with; fixtures from it verify against this. */
    const val ANILILI_PUBKEY_HEX = "f1abd1ac685aed1f5145271283cd9418bf13aa92ed26399df191ae0c08b22207"

    private val secretKey = ByteArray(32) { (it + 1).toByte() }

    /** The x-only public key (BIP-340) of [secretKey], hex. */
    val pubkeyHex: String = Secp256k1.pubkeyCreate(secretKey).copyOfRange(1, 33).hex()

    fun sign(
        content: String,
        dTag: String,
        createdAt: Long = 1_785_533_738,
        kind: Int = NostrUpdateSource.MANIFEST_KIND,
    ): NostrEvent {
        val unsigned = NostrEvent(
            id = "",
            pubkey = pubkeyHex,
            createdAt = createdAt,
            kind = kind,
            tags = JsonArray(listOf(JsonArray(listOf(JsonPrimitive("d"), JsonPrimitive(dTag))))),
            content = content,
            sig = "",
        )
        val id = unsigned.computeEventIdHex()
        val sig = Secp256k1.signSchnorr(id.unhex(), secretKey, ByteArray(32))
        return unsigned.copy(id = id, sig = sig.hex())
    }

    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

    private fun String.unhex() = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}
