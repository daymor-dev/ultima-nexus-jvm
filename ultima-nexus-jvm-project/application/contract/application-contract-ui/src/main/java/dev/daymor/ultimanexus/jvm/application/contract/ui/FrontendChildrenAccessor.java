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

/**
 * The seam an ordered-children editor on a parent's form reads and saves the parent's children through.
 *
 * <p>
 * The editor shows the children of one parent as a list of rows, in order, and lets a person add, edit, move and
 * remove them. The accessor reads the rows of a stored parent and stores the whole list at once: the children named
 * by an identifier are updated, those without one are created, those left out are removed, and each is stored with its
 * place in the list as its position, in one transaction. The generated accessor writes through the child's own
 * service, so the child's ownership and write guards apply to every row. It applies the access rules of both ends
 * before it shows or stores anything: the parent is read through its own service (a parent the caller may not read is
 * answered as not found) and a replace asks whether the caller may change it, then the child's own read and write
 * roles and save expression are asked, so a refusal is raised to the caller before the list is stored and a refused
 * list stores nothing.
 * </p>
 *
 * {@snippet :
 *
 * List<UiChildRow> rows = accessor.rows(shelfId);
 *
 * accessor.replace(shelfId, List.of(rows.get(1), rows.get(0), UiChildRow.added(Map.of("title", "Emma"))));
 * }
 *
 * @param  <I> the parent's identifier type.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface FrontendChildrenAccessor<I> {

    /**
     * Returns the name of the parent's collection, which names the editor in the page.
     *
     * @return the collection's property name.
     */
    String name();

    /**
     * Returns the heading the editor is shown under.
     *
     * @return the collection's label.
     */
    String label();

    /**
     * Returns the inputs of a row, in the order they are shown.
     *
     * @return the child's editable properties.
     */
    List<UiChildField> fields();

    /**
     * Reads the children of a stored parent, in order.
     *
     * @param  parentId the parent's identifier.
     * @return          the rows.
     */
    List<UiChildRow> rows(I parentId);

    /**
     * Reads the whole editor of a stored parent: the collection, the inputs of a row and the children in order.
     *
     * @param  parentId the parent's identifier.
     * @return          the editor.
     */
    default UiChildEditor editor(final I parentId) {

        return new UiChildEditor(name(), label(), fields(), rows(parentId));
    }

    /**
     * Stores the children of a stored parent as the list given, in one transaction.
     *
     * @param parentId the parent's identifier.
     * @param rows     the children as they are to be, in order.
     */
    void replace(I parentId, List<UiChildRow> rows);
}
