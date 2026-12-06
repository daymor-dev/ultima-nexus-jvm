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

import java.util.List;
import java.util.Objects;

/**
 * An ordered-children editor as a client reads it: the collection it edits, the inputs of a row and the rows in order.
 *
 * <p>
 * The generated editors of a server-rendered page assemble this from the accessor on every request; the REST endpoint
 * that serves a client with no page of its own (a Compose app) answers with it, and takes the rows back as the list to
 * store. The same accessor stands behind both, so the parent's read and write rules apply to every client alike.
 * </p>
 *
 * {@snippet :
 *
 * UiChildEditor editor = accessor.editor(shelfId);
 *
 * List<UiChildRow> rows = editor.rows();
 * }
 *
 * @param  name   the parent's collection property name.
 * @param  label  the heading the editor is shown under.
 * @param  fields the inputs of a row, in the order they are shown.
 * @param  rows   the children, in order.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record UiChildEditor(String name, String label, List<UiChildField> fields, List<UiChildRow> rows) {

    /**
     * Canonical constructor rejecting absent parts and copying the lists.
     *
     * @param name   the collection name.
     * @param label  the heading.
     * @param fields the row inputs.
     * @param rows   the children.
     */
    public UiChildEditor {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(label, "label");
        fields = List.copyOf(fields);
        rows = List.copyOf(rows);
    }
}
