/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.kmp.client

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Confirms the person holding an Android device with [BiometricPrompt].
 *
 * This is the prompt half of the gate and, on its own, only a UI check: a caller that shows it and then reads a
 * plaintext token is defeated by patching out the call. [AndroidKeystoreTokenStore] is the half that makes the
 * confirmation matter, by binding the key the token is encrypted with to the biometric so a skipped prompt yields
 * ciphertext nobody can read. Use the two together.
 *
 * Only class-3 (`BIOMETRIC_STRONG`) authenticators are accepted, because a weak one cannot release a Keystore key and
 * would give a prompt that appears to work and then fails to decrypt.
 *
 * The activity is held as a supplier rather than a reference: this gate outlives any single activity, and capturing one
 * would leak it across a rotation.
 *
 * ```kotlin
 * val gate = AndroidBiometricGate { requireActivity() }
 * ```
 *
 * @property activity supplies the activity to show the prompt on, or `null` when none is in the foreground.
 * @property title the prompt's heading.
 * @property negativeLabel the label of the button that dismisses the prompt.
 */
public class AndroidBiometricGate(
    private val activity: () -> FragmentActivity?,
    private val title: String = "Confirm it's you",
    private val negativeLabel: String = "Cancel",
) : KmpBiometricGate {

    override suspend fun isAvailable(): Boolean {
        val host = activity() ?: return false

        return BiometricManager.from(host).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS
    }

    // The prompt must be built and shown on the main thread, and the callback arrives there too;
    // a caller on any dispatcher therefore still gets a correct prompt.
    override suspend fun confirm(reason: String): Boolean =
        withContext(Dispatchers.Main) {
            val host = activity() ?: return@withContext false

            suspendCancellableCoroutine { continuation ->
                val prompt =
                    BiometricPrompt(
                        host,
                        { command -> command.run() },
                        object : BiometricPrompt.AuthenticationCallback() {

                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                if (!continuation.isCompleted) continuation.resume(true)
                            }

                            // Every non-confirmation resumes false rather than raising: cancelled, not
                            // recognised and lockout all mean the same thing to a caller — leave it locked.
                            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                                if (!continuation.isCompleted) continuation.resume(false)
                            }

                            // Deliberately NOT resuming: a single rejected finger leaves the prompt open so
                            // the person can try again. Resuming here would report failure on the first miss.
                            override fun onAuthenticationFailed() = Unit
                        },
                    )

                prompt.authenticate(
                    BiometricPrompt.PromptInfo.Builder()
                        .setTitle(title)
                        .setSubtitle(reason)
                        .setNegativeButtonText(negativeLabel)
                        .setAllowedAuthenticators(BIOMETRIC_STRONG)
                        .setConfirmationRequired(false)
                        .build()
                )

                continuation.invokeOnCancellation { prompt.cancelAuthentication() }
            }
        }
}
