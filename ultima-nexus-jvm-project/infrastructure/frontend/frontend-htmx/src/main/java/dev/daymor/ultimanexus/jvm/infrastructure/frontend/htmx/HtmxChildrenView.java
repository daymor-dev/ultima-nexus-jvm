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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiChildField;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiChildRow;

/**
 * The ordered-children editor as the shipped fragment renders it.
 *
 * {@snippet :
 *
 * HtmxChildrenView view = HtmxChildren.view(resolver, "Shelf", accessor, "ui/shelves/7/children/books", rows);
 * }
 *
 * @param  name   the collection's name, which names the editor's elements.
 * @param  label  the heading.
 * @param  path   where the editor posts.
 * @param  fields the inputs of a row.
 * @param  rows   the rows, in order.
 * @param  saved  whether the list was just stored.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record HtmxChildrenView(
    String name, String label, String path, List<UiChildField> fields, List<UiChildRow> rows, boolean saved) {

    /**
     * Canonical constructor copying the lists.
     *
     * @param name   the collection's name.
     * @param label  the heading.
     * @param path   where the editor posts.
     * @param fields the inputs of a row.
     * @param rows   the rows, in order.
     * @param saved  whether the list was just stored.
     */
    public HtmxChildrenView {

        fields = List.copyOf(fields);
        rows = List.copyOf(rows);
    }
}
