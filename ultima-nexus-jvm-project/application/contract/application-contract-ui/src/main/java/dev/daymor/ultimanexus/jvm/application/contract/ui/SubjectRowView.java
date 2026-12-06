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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * One entity's holding of a data subject's information, as a page shows it.
 *
 * <p>
 * The neutral row a privacy-admin view renders. Every renderer — Vaadin
 * full-page and htmx partial — and every binding — in-process and typed
 * client — produces this same shape, so what a person is shown about
 * themselves does not depend on how the page was built.
 * </p>
 *
 * <p>
 * Values are carried as a name-to-value map rather than a typed record
 * because the rows come from different entities with different fields; a
 * page renders them as a table either way, and the alternative would be one
 * view type per entity.
 * </p>
 *
 * {@snippet :
 *
 * SubjectRowView row = SubjectRowView.of("Customer", "019f94e3-...", Map.of("email", "ada@example.com"));
 * }
 *
 * @param  entityType the simple name of the entity holding the data.
 * @param  entityId   the identifier of the holding row, as text.
 * @param  values     the personal values the caller is entitled to see.
 * @author            Malcolm Rozé
 * @see               FrontendPrivacyAccessor
 * @since             0.9.0
 */
public record SubjectRowView(String entityType, String entityId, Map<String, @Nullable Object> values) {

    /**
     * Creates a row, rejecting a {@code null} component and defensively
     * copying the values.
     *
     * @param entityType the entity's simple name.
     * @param entityId   the row's identifier as text.
     * @param values     the personal field values.
     */
    public SubjectRowView {

        Objects.requireNonNull(entityType, "entityType");
        Objects.requireNonNull(entityId, "entityId");
        Objects.requireNonNull(values, "values");
        // A personal field may legitimately hold null — it was never supplied, or an erasure already cleared it —
        // which Map.copyOf rejects, and the rendered column order must match the entity's declaration order.
        values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    /**
     * Creates a row.
     *
     * @param  entityType the entity's simple name.
     * @param  entityId   the row's identifier as text.
     * @param  values     the personal field values.
     * @return            the row.
     */
    public static
        SubjectRowView of(final String entityType, final String entityId, final Map<String, @Nullable Object> values) {

        return new SubjectRowView(entityType, entityId, values);
    }
}
