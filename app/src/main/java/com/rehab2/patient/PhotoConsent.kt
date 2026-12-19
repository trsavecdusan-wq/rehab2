package com.rehab2.patient

import java.security.MessageDigest

/** In-memory approval for one displayed batch. No token, photo or persistent permission. */
class PhotoConsent(
    private val owner: String, val endpoint: String, token: String,
    items: List<String>, photos: List<ByteArray>
) {
    private val service = digest(token.toByteArray())
    private val symbols = items.toSet()
    private val prints = fingerprints(photos)
    @Volatile private var revoked = false
    init {
        require(owner.isNotBlank() && token.isNotBlank() && endpoint.startsWith("https://"))
        require(items.isNotEmpty() && symbols.size == items.size && symbols.none { it.isBlank() })
    }

    private fun digest(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes)
    private fun fingerprints(photos: List<ByteArray>): List<ByteArray> {
        require(photos.size in 1..3 && photos.none { it.isEmpty() })
        require(photos.sumOf { it.size.toLong() } <= 8L * 1024 * 1024)
        return photos.map(::digest)
    }

    fun revoke() { revoked = true }

    fun requireActive(patient: String, item: String, address: String, token: String) {
        check(!revoked && patient == owner && item in symbols && endpoint == address &&
            MessageDigest.isEqual(service, digest(token.toByteArray())))
    }

    /** Only the compared bytes may enter the HTTP body. Never reopen a path after checking. */
    fun verified(patient: String, item: String, address: String, token: String, photos: List<ByteArray>): List<ByteArray> {
        requireActive(patient,item,address,token)
        require(photos.size == prints.size && photos.sumOf { it.size.toLong() } <= 8L * 1024 * 1024)
        val snapshot = photos.map { it.copyOf() }
        try {
            val actual = fingerprints(snapshot)
            check(actual.indices.all { MessageDigest.isEqual(actual[it], prints[it]) })
            requireActive(patient,item,address,token)
            return snapshot
        } catch(e:Throwable){
            snapshot.forEach{it.fill(0)}
            throw e
        }
    }
}
