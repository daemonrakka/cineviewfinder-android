package com.cineviewfinder.app.util.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Gère le verrouillage sécurisé des projets par mot de passe :
 * - Dérivation de clé lente PBKDF2WithHmacSHA256 (120 000 itérations + sel aléatoire 128 bits par projet).
 * - Stockage chiffré via Android Keystore (`MasterKey.KeyScheme.AES256_GCM`) + `EncryptedSharedPreferences`.
 * - Comparaison à temps constant (`MessageDigest.isEqual`) contre les attaques temporelles.
 */
@Singleton
class ProjectSecurityManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val securePrefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        EncryptedSharedPreferences.create(
            context,
            PREFS_FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun setProjectPassword(projectId: Long, rawPassword: String) {
        val salt = ByteArray(SALT_LENGTH_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = deriveKey(rawPassword.toCharArray(), salt)
        val encoded = "${Base64.encodeToString(salt, Base64.NO_WRAP)}:${Base64.encodeToString(hash, Base64.NO_WRAP)}"
        securePrefs.edit().putString(keyForProject(projectId), encoded).apply()
    }

    fun verifyProjectPassword(projectId: Long, candidatePassword: String): Boolean {
        val stored = securePrefs.getString(keyForProject(projectId), null) ?: return false
        val parts = stored.split(":")
        if (parts.size != 2) return false
        val salt = runCatching { Base64.decode(parts[0], Base64.NO_WRAP) }.getOrNull() ?: return false
        val expectedHash = runCatching { Base64.decode(parts[1], Base64.NO_WRAP) }.getOrNull() ?: return false
        val candidateHash = deriveKey(candidatePassword.toCharArray(), salt)
        return MessageDigest.isEqual(expectedHash, candidateHash)
    }

    fun removeProjectPassword(projectId: Long) {
        securePrefs.edit().remove(keyForProject(projectId)).apply()
    }

    fun canUseBiometrics(): Boolean {
        val manager = BiometricManager.from(context)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        return manager.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun deriveKey(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun keyForProject(projectId: Long): String = "project_pwd_$projectId"

    companion object {
        private const val PREFS_FILE_NAME = "cine_viewfinder_secure_vault"
        private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val ITERATIONS = 120_000
        private const val SALT_LENGTH_BYTES = 16
        private const val KEY_LENGTH_BITS = 256
    }
}

/**
 * Déclenche la boîte de dialogue biométrique système (empreinte / reconnaissance faciale)
 * comme alternative rapide au mot de passe sur un projet verrouillé.
 */
object BiometricAuthLauncher {
    fun prompt(
        activity: FragmentActivity,
        projectTitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON
                    ) {
                        onError(errString.toString())
                    }
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Déverrouiller « $projectTitle »")
            .setSubtitle("Authentification biométrique pour accéder au storyboard")
            .setNegativeButtonText("Utiliser le mot de passe")
            .build()

        prompt.authenticate(promptInfo)
    }
}
