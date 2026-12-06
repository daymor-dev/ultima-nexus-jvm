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

/**
 * Where a platform keeps the real form a password manager reads: the page's document, in a browser.
 *
 * A seam so the rule about how many forms exist at a time is written once, in [ExclusiveForms], and tested without a
 * browser; only the three calls that touch the document are platform code.
 */
internal interface FormSurface {

    /**
     * Puts a form into the document, synchronously, so it is there when the call returns.
     *
     * @param id the form's `id`.
     * @param spec one line per field: autocomplete, type, name and the [CredentialField] name, tab separated.
     * @param onInput invoked with the [CredentialField] name and the value when autofill writes into the form.
     * @return the form, to hand back to the other calls.
     */
    fun attach(id: String, spec: String, onInput: (String, String) -> Unit): Any

    /** Takes a form out of the document, synchronously. */
    fun detach(form: Any)

    /** Sets what the field of a form holds. */
    fun set(form: Any, field: String, value: String)

    /** Fires the form's real `submit` event. */
    fun submit(form: Any)
}

/**
 * Keeps at most one credential form in the page, whatever order the screens come and go in.
 *
 * A browser's password manager reads the forms in the document, so two at once (the sign-in screen's mirror still
 * present while the registration screen's is added) can offer the wrong prompt or save the wrong credential. A screen
 * that is replaced is not always disposed before the next one is composed: a navigation transition keeps the leaving
 * screen composed until its exit animation ends. Ordering the two disposals cannot be relied on, so the rule is kept
 * here instead: [open] removes the form that is live before it attaches the new one, in the same call, and a mirror
 * whose form was removed that way ignores every later call, including its own [CredentialMirror.close].
 *
 * ```kotlin
 * val forms = ExclusiveForms(surface, "app")
 * val signIn = forms.open(CredentialForm.SIGN_IN) { _, _ -> }
 * val register = forms.open(CredentialForm.REGISTER) { _, _ -> } // signIn's form is gone before this one exists
 * ```
 *
 * @param surface where the forms live.
 * @param idPrefix starts the `id` of every form, so two applications on one origin do not collide.
 */
internal class ExclusiveForms(private val surface: FormSurface, private val idPrefix: String) {

    private var opened = 0

    private var live: Mirror? = null

    /**
     * Opens a form, after removing the one that was live.
     *
     * @param form which form the screen shows.
     * @param onFilled invoked when autofill writes into one of the form's fields.
     * @return the mirror of the new form.
     */
    fun open(form: CredentialForm, onFilled: (CredentialField, String) -> Unit): CredentialMirror {
        live?.close()
        opened += 1

        val spec =
            form.fields.joinToString(LINE) { field ->
                listOf(field.autocomplete, field.inputType, field.inputName, field.name).joinToString(CELL)
            }
        val element =
            surface.attach("$idPrefix-${form.name.lowercase()}-$opened", spec) { key, value ->
                onFilled(CredentialField.valueOf(key), value)
            }

        return Mirror(element).also { live = it }
    }

    private inner class Mirror(private val element: Any) : CredentialMirror {

        private var attached = true

        override fun update(field: CredentialField, value: String) {
            if (attached) surface.set(element, field.name, value)
        }

        override fun submit() {
            if (attached) surface.submit(element)
        }

        override fun close() {
            if (!attached) return
            attached = false
            surface.detach(element)
            if (live === this) live = null
        }
    }

    private companion object {
        const val LINE = "\n"

        const val CELL = "\t"
    }
}

/**
 * The mirror a screen holds before and after its form exists.
 *
 * A screen asks for its form while it is composed, but attaching a form to the page is a side effect, so it waits for
 * the screen's effect: effects of the screens that left are disposed before the effects of the screens that arrived
 * start, within one change of the composition. Until then what the screen shows is remembered here and handed to the
 * form when it opens; after [close] nothing reaches a form again, even if the screen is composed a moment longer.
 */
internal class DeferredMirror : CredentialMirror {

    private val shown = LinkedHashMap<CredentialField, String>()

    private var target: CredentialMirror? = null

    private var closed = false

    /**
     * Gives the mirror its form: the values the screen showed so far are written into it.
     *
     * @param mirror the opened form's mirror.
     */
    fun attach(mirror: CredentialMirror) {
        if (closed) {
            mirror.close()
            return
        }
        target = mirror
        shown.forEach { (field, value) -> mirror.update(field, value) }
    }

    override fun update(field: CredentialField, value: String) {
        if (closed) return
        shown[field] = value
        target?.update(field, value)
    }

    override fun submit() {
        if (!closed) target?.submit()
    }

    override fun close() {
        closed = true
        target?.close()
        target = null
    }
}
