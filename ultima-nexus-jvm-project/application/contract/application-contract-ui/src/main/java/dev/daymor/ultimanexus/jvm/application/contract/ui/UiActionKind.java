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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

/**
 * The intent of a {@link UiAction} — a button or link in the generated UI.
 *
 * <p>
 * An action kind is neutral: a backend maps it onto a concrete control and a
 * data operation. The write kinds ({@link #CREATE}, {@link #EDIT},
 * {@link #DELETE}, {@link #SUBMIT}) resolve against the page's
 * {@code UiDataBinding} — an in-process input port for a
 * {@code ServiceBinding}, or a generated typed-client call for a
 * {@code ClientBinding}. {@link #EXPORT} resolves against the same binding
 * but reads rather than writes, returning a file. {@link #NAVIGATE} and
 * {@link #CANCEL} are pure client-side navigation and touch no data.
 * </p>
 *
 * {@snippet :
 *
 * UiAction create = new UiAction("New", UiActionKind.CREATE, "/blog-posts/new", "save", false);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum UiActionKind {

    /** Open a form to create a new entity instance. */
    CREATE,

    /** Open a form to edit an existing entity instance. */
    EDIT,

    /** Delete an entity instance, typically after confirmation. */
    DELETE,

    /** Persist the current form, creating or updating an instance. */
    SUBMIT,

    /** Discard the current form and return without persisting. */
    CANCEL,

    /** Navigate to another page without a data operation. */
    NAVIGATE,

    /**
     * Download the current list as a file, applying the same filter,
     * sort, and projection the list itself shows. Unlike the write
     * kinds it changes no data, and unlike {@link #NAVIGATE} it does
     * reach the backend — it is a read whose response is a file rather
     * than a page.
     */
    EXPORT
}
