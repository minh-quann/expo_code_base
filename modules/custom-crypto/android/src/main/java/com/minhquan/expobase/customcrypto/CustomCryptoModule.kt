package com.minhquan.expobase.customcrypto

import android.util.Base64
import expo.modules.kotlin.modules.Module
import expo.modules.kotlin.modules.ModuleDefinition
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class CustomCryptoModule : Module() {
    override fun definition() = ModuleDefinition {
        Name("CustomCrypto")

        // Computes HMAC-SHA256 of a message with a Base64-encoded key, returns Base64 string
        Function("hmacSha256") { message: String, base64Key: String ->
            try {
                val keyBytes = Base64.decode(base64Key, Base64.DEFAULT)
                val secretKey = SecretKeySpec(keyBytes, "HmacSHA256")
                val mac = Mac.getInstance("HmacSHA256")
                mac.init(secretKey)
                val hmacBytes = mac.doFinal(message.toByteArray(Charsets.UTF_8))
                Base64.encodeToString(hmacBytes, Base64.NO_WRAP)
            } catch (e: Exception) {
                ""
            }
        }

        // Computes SHA-256 hex digest of a message
        Function("sha256") { message: String ->
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                val hashBytes = digest.digest(message.toByteArray(Charsets.UTF_8))
                hashBytes.joinToString("") { "%02x".format(it) }
            } catch (e: Exception) {
                ""
            }
        }
    }
}
