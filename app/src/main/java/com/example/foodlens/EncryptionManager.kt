package com.example.foodlens

import android.content.Context
import androidx.security.crypto.EncryptedFile
import androidx.security.crypto.MasterKey
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/**
 * EncryptionManager implementing AES-256 (PsiRa Standard)
 * Uses Android Keystore for master key management.
 */
object EncryptionManager {

    private fun getMasterKey(context: Context): MasterKey {
        return MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
    }

    fun getEncryptedFile(context: Context, file: File): EncryptedFile {
        return EncryptedFile.Builder(
            context,
            file,
            getMasterKey(context),
            EncryptedFile.FileEncryptionScheme.AES256_GCM_HKDF_4KB
        ).build()
    }

    fun encryptData(context: Context, data: ByteArray, targetFile: File) {
        val encryptedFile = getEncryptedFile(context, targetFile)
        encryptedFile.openFileOutput().use { output ->
            output.write(data)
        }
    }

    fun decryptData(context: Context, sourceFile: File): ByteArray {
        val encryptedFile = getEncryptedFile(context, sourceFile)
        return encryptedFile.openFileInput().use { input ->
            input.readBytes()
        }
    }
}
