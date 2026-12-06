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
import kotlin.js.ExperimentalWasmJsInterop
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext

@JsFun("(selector) => document.querySelectorAll(selector).length") private external fun count(selector: String): Int

@JsFun(
    "(selector, name) => { const e = document.querySelector(selector); return e ? (e.getAttribute(name) || '') : '<none>'; }"
)
private external fun attribute(selector: String, name: String): String

@JsFun("(selector) => { const e = document.querySelector(selector); return e ? e.value : '<none>'; }")
private external fun valueOf(selector: String): String

@JsFun(
    "(selector) => { const e = document.querySelector(selector); if (!e) { return '<none>'; } " +
        "const box = e.getBoundingClientRect(); const style = getComputedStyle(e); " +
        "return (box.width > 0 && box.height > 0 && style.display !== 'none' && style.visibility !== 'hidden') ? 'shown' : 'invisible'; }"
)
private external fun visibility(selector: String): String

@JsFun(
    "(selector, value) => { const e = document.querySelector(selector); e.value = value; " +
        "e.dispatchEvent(new Event('input', { bubbles: true })); }"
)
private external fun typeInto(selector: String, value: String)

@JsFun(
    "() => { window.__submits = []; window.__submitListener = (e) => { window.__submits.push({ id: e.target.id, prevented: e.defaultPrevented }); }; " +
        "document.addEventListener('submit', window.__submitListener, false); }"
)
private external fun spyOnSubmits()

@JsFun(
    "() => { document.removeEventListener('submit', window.__submitListener, false); return window.__submits.length; }"
)
private external fun stopSpyingOnSubmits(): Int

@JsFun("() => window.__submits.map((s) => s.id + ':' + s.prevented).join(',')") private external fun submitted(): String

@JsFun(
    "(answer) => { window.__credentialsSpy = { stored: [], gets: [], store: navigator.credentials.store, get: navigator.credentials.get }; " +
        "navigator.credentials.store = (c) => { window.__credentialsSpy.stored.push(c.type + '|' + c.id + '|' + c.password); return Promise.resolve(); }; " +
        "navigator.credentials.get = (o) => { window.__credentialsSpy.gets.push(JSON.stringify(o)); " +
        "return Promise.resolve(answer ? new PasswordCredential({ id: answer.split('|')[0], password: answer.split('|')[1] }) : null); }; }"
)
private external fun spyOnCredentials(answer: String)

@JsFun(
    "() => { navigator.credentials.store = window.__credentialsSpy.store; navigator.credentials.get = window.__credentialsSpy.get; }"
)
private external fun restoreCredentials()

@JsFun("() => window.__credentialsSpy.stored.join(';')") private external fun storedCredentials(): String

@JsFun("() => window.__credentialsSpy.gets.join(';')") private external fun credentialRequests(): String

@JsFun("() => typeof PasswordCredential !== 'undefined' && window.isSecureContext")
private external fun hasCredentialApi(): Boolean

@JsFun("() => { document.querySelectorAll('form').forEach((f) => f.remove()); }") private external fun clearForms()

/**
 * The browser password manager in a real browser: the form a password manager recognises, and the Credential Management
 * calls, which a spy on `navigator.credentials` records.
 *
 * Chrome's headless profile has no saved passwords, and a spy is what proves the manager made the call with the login
 * the screen was given. Each test fails if the behaviour it names were reversed: no form, a wrong `autocomplete` token,
 * a form that is not removed, a store of a refused login.
 */
class BrowserPasswordManagerTest {

    private val manager = BrowserPasswordManager("probe")

    private val filled = mutableListOf<Pair<CredentialField, String>>()

    @BeforeTest
    fun start() {
        clearForms()
    }

    @AfterTest
    fun finish() {
        clearForms()
    }

    private fun signIn() = manager.open(CredentialForm.SIGN_IN) { field, value -> filled += field to value }

    @Test
    fun theSignInFormHasTheInputsAPasswordManagerRecognises() {
        signIn()

        assertEquals(1, count("form[id^=probe-sign_in]"))
        assertEquals("username", attribute("form input[name=username]", "autocomplete"))
        assertEquals("text", attribute("form input[name=username]", "type"))
        assertEquals("current-password", attribute("form input[name=password]", "autocomplete"))
        assertEquals("password", attribute("form input[name=password]", "type"))
        assertEquals(
            0,
            count("form input[autocomplete=new-password]"),
            "a sign-in form must not offer a generated password",
        )
    }

    @Test
    fun theRegistrationFormAsksForANewPasswordAndNeverAnExistingOne() {
        manager.open(CredentialForm.REGISTER) { _, _ -> }

        assertEquals("username", attribute("form input[name=username]", "autocomplete"))
        assertEquals("email", attribute("form input[name=email]", "autocomplete"))
        assertEquals("new-password", attribute("form input[name=new-password]", "autocomplete"))
        assertEquals(0, count("form input[autocomplete=current-password]"))
    }

    @Test
    fun theFormIsRealToTheBrowserButHiddenFromAssistiveTechnology() {
        signIn()

        assertEquals(
            "shown",
            visibility("form[id^=probe-sign_in]"),
            "display:none forms are skipped by password managers",
        )
        assertEquals("true", attribute("form[id^=probe-sign_in]", "aria-hidden"))
        assertEquals("-1", attribute("form input[name=username]", "tabindex"))
    }

    @Test
    fun whatTheScreenHoldsIsWhatTheFormHolds() {
        val mirror = signIn()

        mirror.update(CredentialField.USERNAME, "malcolm")
        mirror.update(CredentialField.CURRENT_PASSWORD, "secret-pw")
        mirror.update(CredentialField.NEW_PASSWORD, "ignored: not a field of this form")

        assertEquals("malcolm", valueOf("form input[name=username]"))
        assertEquals("secret-pw", valueOf("form input[name=password]"))
    }

    @Test
    fun aValueTheBrowserAutofillsReachesTheScreen() {
        signIn()

        typeInto("form input[name=username]", "malcolm")
        typeInto("form input[name=password]", "secret-pw")

        assertEquals(
            listOf(CredentialField.USERNAME to "malcolm", CredentialField.CURRENT_PASSWORD to "secret-pw"),
            filled,
        )
    }

    @Test
    fun submittingFiresOneRealSubmitEventThatDoesNotLeaveThePage() {
        val mirror = signIn()

        spyOnSubmits()
        mirror.submit()
        val fired = submitted()

        assertEquals(1, stopSpyingOnSubmits())
        assertTrue(fired.startsWith("probe-sign_in-") && fired.endsWith(":true"), fired)
    }

    @Test
    fun theFormGoesWithTheScreen() {
        val mirror = signIn()

        mirror.close()

        assertEquals(0, count("form"), "the form must be removed, which is how a browser learns that sign-in succeeded")
    }

    @Test
    fun aNewScreenReplacesTheFormOfTheOneBeforeItInTheSameCall() {
        val fresh = BrowserPasswordManager("pair")

        val first = fresh.open(CredentialForm.SIGN_IN) { _, _ -> }

        assertEquals(1, count("form"))
        fresh.open(CredentialForm.REGISTER) { _, _ -> }

        assertEquals(1, count("form"), "never two forms at once, with no wait")
        assertEquals(0, count("form[id=pair-sign_in-1]"))
        assertEquals(1, count("form[id=pair-register-2]"))
        first.close()
        assertEquals(1, count("form"), "a late close of the replaced screen must not remove the new form")
    }

    @Test
    fun anAcceptedLoginIsStoredThroughTheCredentialManagementApi() = runTest {
        assertTrue(hasCredentialApi(), "the browser under test must have PasswordCredential in a secure context")
        spyOnCredentials("")
        try {
            manager.remember(StoredLogin("malcolm", "secret-pw"))

            assertEquals("password|malcolm|secret-pw", storedCredentials())
        } finally {
            restoreCredentials()
        }
    }

    @Test
    fun aSavedLoginIsRecalledAfterAskingForPasswordsOnly() = runTest {
        spyOnCredentials("malcolm|secret-pw")
        try {
            val recalled = withContext(Dispatchers.Default) { manager.recall() }

            assertEquals(StoredLogin("malcolm", "secret-pw"), recalled)
            assertTrue("\"password\":true" in credentialRequests(), credentialRequests())
        } finally {
            restoreCredentials()
        }
    }

    @Test
    fun nothingIsRecalledWhenTheBrowserHasNothingSaved() = runTest {
        spyOnCredentials("")
        try {
            assertNull(withContext(Dispatchers.Default) { manager.recall() })
        } finally {
            restoreCredentials()
        }
    }
}
