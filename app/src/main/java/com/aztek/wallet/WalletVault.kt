package com.aztek.wallet

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.web3j.crypto.Bip32ECKeyPair
import org.web3j.crypto.Credentials
import org.web3j.crypto.MnemonicUtils
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts the BIP-39 phrase with an AES-256-GCM key held by Android Keystore.
 * The key is non-exportable and the encrypted file is stored only in app-private
 * internal storage. Android backup is disabled in the manifest.
 */
internal object WalletVault {
    private const val KEY_ALIAS = "aztek_wallet_v1"
    private const val FILE_NAME = "aztek_wallet_vault.bin"
    private const val GCM_TAG_BITS = 128

    fun saveMnemonic(context: Context, mnemonic: String) {
        require(MnemonicUtils.validateMnemonic(mnemonic)) { "Invalid BIP-39 phrase" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val plaintext = mnemonic.toByteArray(StandardCharsets.UTF_8)
        try {
            val ciphertext = cipher.doFinal(plaintext)
            val payload = ByteBuffer.allocate(1 + cipher.iv.size + ciphertext.size)
                .put(cipher.iv.size.toByte())
                .put(cipher.iv)
                .put(ciphertext)
                .array()
            context.openFileOutput(FILE_NAME, Context.MODE_PRIVATE).use { it.write(payload) }
        } finally {
            plaintext.fill(0)
        }
    }

    fun loadAddress(context: Context): String? {
        val file = context.getFileStreamPath(FILE_NAME)
        if (!file.exists()) return null
        val payload = context.openFileInput(FILE_NAME).use { it.readBytes() }
        require(payload.size > 13) { "Wallet data is damaged" }

        val buffer = ByteBuffer.wrap(payload)
        val ivLength = buffer.get().toInt() and 0xff
        require(ivLength in 12..16 && buffer.remaining() > ivLength) { "Wallet data is damaged" }
        val iv = ByteArray(ivLength).also { buffer.get(it) }
        val ciphertext = ByteArray(buffer.remaining()).also { buffer.get(it) }

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getExistingKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        val plaintext = cipher.doFinal(ciphertext)
        return try {
            val phrase = String(plaintext, StandardCharsets.UTF_8)
            require(MnemonicUtils.validateMnemonic(phrase)) { "Stored recovery phrase is invalid" }
            deriveCredentials(phrase).address
        } finally {
            plaintext.fill(0)
            ciphertext.fill(0)
            payload.fill(0)
        }
    }

    fun <T> withCredentials(context: Context, block: (org.web3j.crypto.Credentials) -> T): T {
        val payload = context.openFileInput(FILE_NAME).use { it.readBytes() }
        require(payload.size > 13) { "Wallet data is damaged" }
        val buffer = ByteBuffer.wrap(payload)
        val ivLength = buffer.get().toInt() and 0xff
        require(ivLength in 12..16 && buffer.remaining() > ivLength) { "Wallet data is damaged" }
        val iv = ByteArray(ivLength).also { buffer.get(it) }
        val ciphertext = ByteArray(buffer.remaining()).also { buffer.get(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getExistingKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        val plaintext = cipher.doFinal(ciphertext)
        return try {
            val phrase = String(plaintext, StandardCharsets.UTF_8)
            require(MnemonicUtils.validateMnemonic(phrase)) { "Stored recovery phrase is invalid" }
            val credentials = deriveCredentials(phrase)
            block(credentials)
        } finally {
            plaintext.fill(0)
            ciphertext.fill(0)
            payload.fill(0)
        }
    }

    /** Derive the standard Ethereum/BSC BIP-44 account: m/44'/60'/0'/0/0. */
    private fun deriveCredentials(mnemonic: String): Credentials {
        val seed = MnemonicUtils.generateSeed(mnemonic, "")
        val master = Bip32ECKeyPair.generateKeyPair(seed)
        val hard = Bip32ECKeyPair.HARDENED_BIT
        val path = intArrayOf(44 or hard, 60 or hard, 0 or hard, 0, 0)
        val child = Bip32ECKeyPair.deriveKeyPair(master, path)
        seed.fill(0)
        return Credentials.create(child)
    }

    private fun getExistingKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return store.getKey(KEY_ALIAS, null) as? SecretKey
            ?: throw IllegalStateException("Device encryption key is unavailable")
    }

    private fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(128)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
