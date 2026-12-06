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

package dev.daymor.ultimanexus.jvm.application.contract.client;

import java.util.List;
import java.util.Objects;

/**
 * The ordered-children editor of one parent as a typed client reads and stores it.
 *
 * <p>
 * The generated editor endpoints of a parent whose collection declared an in-place editor answer this shape and accept
 * a list of {@link ClientChildRow}: the collection, the inputs a row carries and the children in order. The values are
 * text, as on the wire, and the server turns them into the child's property types when it stores the list.
 * </p>
 *
 * {@snippet :
 *
 * ClientChildEditor editor = shelfClient.readBooksEditor(shelfId);
 *
 * ClientChildRow emma = ClientChildRow.added(Map.of("title", "Emma"));
 *
 * ClientChildEditor stored = shelfClient.replaceBooksEditor(shelfId, List.of(emma));
 * }
 *
 * @param  name   the parent's collection name.
 * @param  label  the heading the editor is shown under.
 * @param  fields the inputs of a row, in the order they are shown.
 * @param  rows   the children, in order.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record ClientChildEditor(String name, String label, List<ClientChildField> fields, List<ClientChildRow> rows) {

    /**
     * Canonical constructor rejecting absent parts and copying the lists.
     *
     * @param name   the collection name.
     * @param label  the heading.
     * @param fields the row inputs.
     * @param rows   the children.
     */
    public ClientChildEditor {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(label, "label");
        fields = List.copyOf(fields);
        rows = List.copyOf(rows);
    }
}
