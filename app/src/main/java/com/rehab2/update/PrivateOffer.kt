package com.rehab2.update

import org.json.JSONObject

/** The installer never receives a repository URL or a recovery asset. */
internal data class PrivateOffer(val expected: ApkTrust.Expected, val size: Long, val receipt: String) {
    companion object {
        private fun digest(value: String) = value.matches(Regex("[a-f0-9]{64}")) && value.any { it != '0' }
        fun parse(json: JSONObject, installed: Long, original: String): PrivateOffer {
            fun number(key: String): Long {
                val n=json.get(key)
                require(n is Int || n is Long)
                return (n as Number).toLong()
            }
            require(json.length()==7 && number("from")==installed && installed%2L==0L)
            require(digest(original) && json.get("original")==original)
            val code=number("to")
            require(code in 11288L..1010187L && code>installed && code%2==0L)
            val label="1.2."+(code-10188)
            require(json.get("version")==label)
            val size=number("size")
            require(size in 1L..536870912L)
            val receipt=json.get("receipt") as String
            val hash=json.get("sha256") as String
            require(digest(receipt) && digest(hash) && setOf(hash,original,receipt).size==3)
            return PrivateOffer(ApkTrust.Expected(label,code,hash,false),size,receipt)
        }
    }
}
