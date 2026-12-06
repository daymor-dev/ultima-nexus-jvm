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

import java.util.Objects;
import java.util.function.Function;

/**
 * A single htmx list-table column: a header and a value accessor.
 *
 * <p>
 * A generated {@code {Entity}HtmxController} declares one column per shown field.
 * The base controller reads these to build the table model handed to the shared
 * Thymeleaf list fragment, so the fragment renders any entity without
 * entity-specific templates.
 * </p>
 *
 * {@snippet :
 *
 * HtmxColumn<BlogPostResponse> title = new HtmxColumn<>("title", "Title", BlogPostResponse::title);
 * }
 *
 * @param  <M>    the entity model type
 * @param  name   the field's own name, which its translation is keyed on
 * @param  header the column header label
 * @param  value  the function extracting the display value from an entity
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record HtmxColumn<M>(String name, String header, Function<M, ?> value) {

    /**
     * Canonical constructor validating the non-null components.
     *
     * <p>
     * The field name is carried alongside the header because the two are not
     * interchangeable as a translation key: the header is derived wording that a
     * translation replaces, while the name is the stable identifier the key is
     * built from. Keying on the header would make a translated column stop
     * matching its own entry.
     * </p>
     *
     * @param name   the field's own name
     * @param header the column header label
     * @param value  the value accessor
     */
    public HtmxColumn {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(header, "header");
        Objects.requireNonNull(value, "value");
    }
}
