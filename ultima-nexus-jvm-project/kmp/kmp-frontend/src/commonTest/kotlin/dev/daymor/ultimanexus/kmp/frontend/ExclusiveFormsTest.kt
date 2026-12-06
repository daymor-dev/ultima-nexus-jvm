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

package dev.daymor.ultimanexus.kmp.frontend

import dev.daymor.ultimanexus.kmp.account.CredentialField
import dev.daymor.ultimanexus.kmp.account.CredentialForm
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A page that counts its forms: every call that adds or removes one is logged with how many are live afterwards, so a
 * test can assert the count at every point the page could be observed, not only at the end.
 */
internal class CountingPage : FormSurface {

    /** What happened, in order: `attach:<id>` or `detach:<id>`. */
    val log = mutableListOf<String>()

    /** How many forms were live after each logged call. */
    val liveAfter = mutableListOf<Int>()

    private val live = mutableListOf<String>()

    private val values = mutableMapOf<String, String>()

    /** The ids of the forms in the page now. */
    val forms: List<String>
        get() = live.toList()

    fun valueOf(id: String, field: CredentialField): String? = values["$id/${field.name}"]

    override fun attach(id: String, spec: String, onInput: (String, String) -> Unit): Any {
        live += id
        log += "attach:$id"
        liveAfter += live.size
        return id
    }

    override fun detach(form: Any) {
        live -= form as String
        log += "detach:$form"
        liveAfter += live.size
    }

    override fun set(form: Any, field: String, value: String) {
        values["$form/$field"] = value
    }

    override fun submit(form: Any) {
        log += "submit:$form"
    }
}

/**
 * The rule that keeps a browser's password manager from seeing two forms: a screen's form is removed before the next
 * one is attached, however the screens' disposals are ordered or delayed.
 *
 * Each test fails if the rule were reversed (the new form attached before the old one is removed, a late close removing
 * the new form, a count above one at any logged moment). What it cannot show is what a real browser does with the DOM
 * calls, which the end-to-end spec of the application proves.
 */
class ExclusiveFormsTest {

    private val page = CountingPage()

    private val forms = ExclusiveForms(page, "app")

    private fun open(form: CredentialForm) = forms.open(form) { _, _ -> }

    @Test
    fun shouldRemoveTheFormThatWasLiveBeforeItAttachesTheNextOne() {
        open(CredentialForm.SIGN_IN)
        open(CredentialForm.REGISTER)

        assertEquals(listOf("attach:app-sign_in-1", "detach:app-sign_in-1", "attach:app-register-2"), page.log)
        assertEquals(listOf("app-register-2"), page.forms)
    }

    @Test
    fun shouldNeverHaveMoreThanOneFormAtAnyLoggedPointAcrossARoundTrip() {
        val signIn = open(CredentialForm.SIGN_IN)
        val register = open(CredentialForm.REGISTER)
        signIn.close()
        val signInAgain = open(CredentialForm.SIGN_IN)
        register.close()
        signInAgain.close()

        assertTrue(page.liveAfter.all { it <= 1 }, "forms live after each call: ${page.liveAfter}")
        assertEquals(emptyList(), page.forms, "signing out leaves no form behind")
    }

    @Test
    fun shouldIgnoreTheLateCloseOfAScreenWhoseFormWasReplaced() {
        val signIn = open(CredentialForm.SIGN_IN)
        open(CredentialForm.REGISTER)

        signIn.close()
        signIn.close()

        assertEquals(listOf("app-register-2"), page.forms)
        assertEquals(1, page.log.count { it.startsWith("detach:") })
    }

    @Test
    fun shouldIgnoreWhatAReplacedScreenStillSaysToItsForm() {
        val signIn = open(CredentialForm.SIGN_IN)
        val register = open(CredentialForm.REGISTER)

        signIn.update(CredentialField.USERNAME, "leaving")
        signIn.submit()
        register.update(CredentialField.USERNAME, "arriving")
        register.submit()

        assertEquals(null, page.valueOf("app-sign_in-1", CredentialField.USERNAME))
        assertEquals("arriving", page.valueOf("app-register-2", CredentialField.USERNAME))
        assertEquals(listOf("submit:app-register-2"), page.log.filter { it.startsWith("submit:") })
    }

    @Test
    fun shouldRemoveTheLastFormWhenItsScreenCloses() {
        open(CredentialForm.SIGN_IN).close()

        assertEquals(emptyList(), page.forms)
        assertEquals(listOf("attach:app-sign_in-1", "detach:app-sign_in-1"), page.log)
    }

    @Test
    fun shouldGiveTheInputsTheAutocompleteSpecOfTheForm() {
        val specs = mutableListOf<String>()
        val recording =
            object : FormSurface by page {
                override fun attach(id: String, spec: String, onInput: (String, String) -> Unit): Any {
                    specs += spec
                    return page.attach(id, spec, onInput)
                }
            }

        ExclusiveForms(recording, "app").open(CredentialForm.REGISTER) { _, _ -> }

        assertEquals(
            CredentialForm.REGISTER.fields.map { listOf(it.autocomplete, it.inputType, it.inputName, it.name) },
            specs.single().split("\n").map { it.split("\t") },
        )
    }

    @Test
    fun shouldHandBackWhatAutofillWritesAsTheFieldItIsFor() {
        val filled = mutableListOf<Pair<CredentialField, String>>()
        val captured = mutableListOf<(String, String) -> Unit>()
        val recording =
            object : FormSurface by page {
                override fun attach(id: String, spec: String, onInput: (String, String) -> Unit): Any {
                    captured += onInput
                    return page.attach(id, spec, onInput)
                }
            }

        ExclusiveForms(recording, "app").open(CredentialForm.SIGN_IN) { field, value -> filled += field to value }
        captured.single()(CredentialField.CURRENT_PASSWORD.name, "secret-pw")

        assertEquals(listOf(CredentialField.CURRENT_PASSWORD to "secret-pw"), filled)
    }

    @Test
    fun shouldHoldWhatAScreenShowedUntilItsFormExistsAndNothingAfterItCloses() {
        val deferred = DeferredMirror()

        deferred.update(CredentialField.USERNAME, "malcolm")
        deferred.submit()
        assertEquals(emptyList(), page.log, "nothing is in the page before the screen's effect runs")

        deferred.attach(forms.open(CredentialForm.SIGN_IN) { _, _ -> })
        assertEquals("malcolm", page.valueOf("app-sign_in-1", CredentialField.USERNAME))

        deferred.close()
        deferred.update(CredentialField.USERNAME, "late")
        assertEquals(emptyList(), page.forms)
        assertEquals("malcolm", page.valueOf("app-sign_in-1", CredentialField.USERNAME))
    }

    @Test
    fun shouldCloseAFormThatArrivesAfterItsScreenWasDisposed() {
        val deferred = DeferredMirror()

        deferred.close()
        deferred.attach(forms.open(CredentialForm.SIGN_IN) { _, _ -> })

        assertEquals(emptyList(), page.forms)
    }
}
