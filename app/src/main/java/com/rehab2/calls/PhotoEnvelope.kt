package com.rehab2.calls

import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.interfaces.RSAPublicKey
import java.security.spec.MGF1ParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.OAEPParameterSpec
import javax.crypto.spec.PSource
import javax.crypto.spec.SecretKeySpec

/** One ephemeral receiver. Only the public part leaves that tablet.
 * The authenticated call service routes the receiver's public key and session ID. */
internal object PhotoEnvelope {
    private val oaep=OAEPParameterSpec("SHA-256","MGF1",MGF1ParameterSpec.SHA256,PSource.PSpecified.DEFAULT)
    fun receiver()=KeyPairGenerator.getInstance("RSA").apply{initialize(2048)}.generateKeyPair()
    private fun context(session:String):ByteArray {
        require(session.matches(Regex("[a-f0-9]{48}")))
        return "rehab-photo-v1/$session".toByteArray(Charsets.US_ASCII)
    }
    fun seal(session:String,recipient:ByteArray,image:ByteArray):ByteArray {
        require(recipient.size in 256..450 && image.size in 32..CallImagePolicy.CAP)
        val aad=context(session)
        val publicKey=KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(recipient)) as RSAPublicKey
        require(publicKey.modulus.bitLength()==2048 && publicKey.publicExponent==java.math.BigInteger.valueOf(65537))
        val key=KeyGenerator.getInstance("AES").apply{init(256)}.generateKey()
        val raw=key.encoded
        val wrapped=try{
            Cipher.getInstance("RSA/ECB/OAEPPadding").run{init(Cipher.ENCRYPT_MODE,publicKey,oaep);doFinal(raw)}
        }finally{raw.fill(0)}
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key)
        cipher.updateAAD(aad)
        require(cipher.iv.size==12 && wrapped.size==256)
        return wrapped+cipher.iv+cipher.doFinal(image)
    }
    fun open(session:String,recipient:PrivateKey,envelope:ByteArray):ByteArray {
        require(envelope.size in 316..(CallImagePolicy.CAP+284))
        val aad=context(session)
        val raw=Cipher.getInstance("RSA/ECB/OAEPPadding").run{
            init(Cipher.DECRYPT_MODE,recipient,oaep);doFinal(envelope,0,256)
        }
        try{
            require(raw.size==32)
            val cipher=Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE,SecretKeySpec(raw,"AES"),GCMParameterSpec(128,envelope,256,12))
            cipher.updateAAD(aad)
            return cipher.doFinal(envelope,268,envelope.size-268)
        }finally{raw.fill(0)}
    }
}
