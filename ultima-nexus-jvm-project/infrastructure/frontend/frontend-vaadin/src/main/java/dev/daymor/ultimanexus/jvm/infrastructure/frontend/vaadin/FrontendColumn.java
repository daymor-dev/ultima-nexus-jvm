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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin;

import java.util.Objects;
import java.util.function.Function;

/**
 * A single list-view column: a header and a value accessor.
 *
 * <p>
 * A generated {@code {Entity}ListView} declares one column per shown field,
 * supplying the header label and a function reading the display value from the
 * entity. The base list view renders these onto a Vaadin {@code Grid} without
 * knowing the entity type, keeping the generated glue thin.
 * </p>
 *
 * {@snippet :
 *
 * FrontendColumn<BlogPostResponse> title = new FrontendColumn<>("title", "Title", BlogPostResponse::title);
 * }
 *
 * @param  <M>    the entity model type
 * @param  name   the field's own name, which its translation is keyed on
 * @param  header the column header label
 * @param  value  the function extracting the display value from an entity
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record FrontendColumn<M>(String name, String header, Function<M, ?> value) {

    /**
     * Canonical constructor validating the non-null components.
     *
     * <p>
     * The field name is carried alongside the header because the two are not
     * interchangeable as a translation key: the header is derived wording that a
     * translation replaces, while the name is the stable identifier the key is
     * built from.
     * </p>
     *
     * @param name   the field's own name
     * @param header the column header label
     * @param value  the value accessor
     */
    public FrontendColumn {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(header, "header");
        Objects.requireNonNull(value, "value");
    }
}
