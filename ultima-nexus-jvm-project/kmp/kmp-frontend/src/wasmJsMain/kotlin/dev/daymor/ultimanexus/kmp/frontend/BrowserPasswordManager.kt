/*
 * Copyright (C) 2026 daymor.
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

@file:OptIn(ExperimentalWasmJsInterop::class)

package dev.daymor.ultimanexus.kmp.frontend

import dev.daymor.ultimanexus.kmp.account.CredentialField
import dev.daymor.ultimanexus.kmp.account.CredentialForm
import dev.daymor.ultimanexus.kmp.account.StoredLogin
import kotlin.coroutines.resume
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.js.JsAny
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The browser's password manager, reached the two ways a page can reach it.
 *
 * **A form the browser can read.** A Compose screen is drawn on a canvas and its text input is a hidden
 * `contenteditable` element, neither of which a browser's password manager recognises as a sign-in form, and Compose's
 * `contentType` semantics are not read on the web (Compose Multiplatform 1.13.0-beta02, whose web notes mention no text
 * input or autofill change, checked 2026-11-17). So each screen opens a real `<form>` ([open]) with `<input
 * autocomplete="username">` and `<input type="password" autocomplete="current-password">` (or `new-password`), as
 * web.dev's sign-in form guidance asks (checked 2026-11-17). It is clipped to one pixel and hidden from assistive
 * technology, because the canvas already carries the accessible fields; it is kept equal to what the screen's fields
 * hold, submitted when the person submits (a real `submit` event whose default is prevented: the page is a single-page
 * app) and removed when the screen goes, which together are what Chrome, Safari and Firefox watch for before they offer
 * to save. A value the browser's autofill writes into it is handed back through the `input` and `change` events. At
 * most one such form is in the page at any time: opening one removes the one that was there ([ExclusiveForms]).
 *
 * **The Credential Management API.** After a login the server accepted, [remember] calls
 * `navigator.credentials.store(new PasswordCredential(...))`, the explicit "save this" call, and [recall] calls
 * `navigator.credentials.get({password: true, mediation: "optional"})` so a saved login can fill a sign-in screen whose
 * canvas inputs the browser cannot focus. `PasswordCredential` is Chromium-only (Chrome and Edge; MDN marks it limited
 * availability and experimental, checked 2026-11-17) and needs a secure top-level context, so both calls detect it and
 * do nothing elsewhere: in Safari and Firefox the form above is the whole mechanism. Passkeys (WebAuthn) are the next
 * step for this seam and are not part of it.
 *
 * Every call into the page is guarded: a browser without the API, an insecure context or an embedded view that throws
 * must not stop a sign-in.
 *
 * @param idPrefix starts the `id` of every form and input, so two applications on one origin do not collide.
 */
public class BrowserPasswordManager(private val idPrefix: String = "ultimanexus") : PasswordManager {

    private val forms = ExclusiveForms(BrowserDocument, idPrefix)

    override fun open(form: CredentialForm, onFilled: (CredentialField, String) -> Unit): CredentialMirror =
        forms.open(form, onFilled)

    override suspend fun remember(login: StoredLogin) {
        storeCredential(login.username, login.password)
    }

    override suspend fun recall(): StoredLogin? =
        withTimeoutOrNull(RECALL_LIMIT) {
            suspendCancellableCoroutine<StoredLogin?> { continuation ->
                requestCredential(
                    { id, password -> if (continuation.isActive) continuation.resume(StoredLogin(id, password)) },
                    { if (continuation.isActive) continuation.resume(null) },
                )
            }
        }

    private companion object {

        /** How long the browser's account chooser may stay open before the sign-in screen stops waiting for it. */
        val RECALL_LIMIT = 2.minutes
    }
}

// The page's document as the place the forms live: attached and removed synchronously, so ExclusiveForms can promise
// that the form that was live is gone when the next one exists.
private object BrowserDocument : FormSurface {

    override fun attach(id: String, spec: String, onInput: (String, String) -> Unit): Any =
        createForm(id, spec, onInput)

    override fun detach(form: Any) = removeNode(form as JsAny)

    override fun set(form: Any, field: String, value: String) = setInputValue(form as JsAny, field, value)

    override fun submit(form: Any) = submitForm(form as JsAny)
}

// The form is not display:none and not off-screen, which several password managers treat as "not a real field"; it is
// one clipped pixel. One line per field of the spec: autocomplete, type, name and the CredentialField the value is for.
@JsFun(
    "(id, spec, onInput) => {" +
        "const form = document.createElement('form');" +
        "form.id = id; form.method = 'post'; form.noValidate = true;" +
        "form.setAttribute('autocomplete', 'on'); form.setAttribute('aria-hidden', 'true');" +
        "form.style.cssText = 'position:fixed;top:0;left:0;width:1px;height:1px;overflow:hidden;" +
        "clip-path:inset(50%);pointer-events:none;';" +
        "form.addEventListener('submit', (event) => { event.preventDefault(); });" +
        "spec.split('\\n').forEach((line) => {" +
        "const parts = line.split('\\t');" +
        "const input = document.createElement('input');" +
        "input.type = parts[1]; input.name = parts[2]; input.id = id + '-' + parts[2]; input.tabIndex = -1;" +
        "input.setAttribute('autocomplete', parts[0]); input.setAttribute('data-field', parts[3]);" +
        "const report = () => { onInput(parts[3], input.value); };" +
        "input.addEventListener('input', report); input.addEventListener('change', report);" +
        "form.appendChild(input); });" +
        "const button = document.createElement('button');" +
        "button.type = 'submit'; button.tabIndex = -1; form.appendChild(button);" +
        "document.body.appendChild(form); return form; }"
)
private external fun createForm(id: String, spec: String, onInput: (String, String) -> Unit): JsAny

@JsFun(
    "(form, field, value) => {" +
        "const input = form.querySelector('input[data-field=\"' + field + '\"]');" +
        "if (input && input.value !== value) { input.value = value; } }"
)
private external fun setInputValue(form: JsAny, field: String, value: String)

@JsFun(
    "(form) => { if (typeof form.requestSubmit === 'function') { form.requestSubmit(); } " +
        "else { form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true })); } }"
)
private external fun submitForm(form: JsAny)

@JsFun("(node) => node.remove()") private external fun removeNode(node: JsAny)

@JsFun(
    "(username, password) => { try {" +
        "if (!window.isSecureContext || typeof PasswordCredential === 'undefined' || !navigator.credentials " +
        "|| typeof navigator.credentials.store !== 'function') { return; }" +
        "const credential = new PasswordCredential({ id: username, password: password, name: username });" +
        "navigator.credentials.store(credential).then(() => {}, () => {});" +
        "} catch (reason) {} }"
)
private external fun storeCredential(username: String, password: String)

@JsFun(
    "(onFound, onNone) => { try {" +
        "if (!window.isSecureContext || typeof PasswordCredential === 'undefined' || !navigator.credentials " +
        "|| typeof navigator.credentials.get !== 'function') { onNone(); return; }" +
        "navigator.credentials.get({ password: true, mediation: 'optional' }).then((credential) => {" +
        "if (credential && credential.type === 'password' && credential.id && credential.password) {" +
        "onFound(String(credential.id), String(credential.password)); } else { onNone(); } }, () => { onNone(); });" +
        "} catch (reason) { onNone(); } }"
)
private external fun requestCredential(onFound: (String, String) -> Unit, onNone: () -> Unit)
