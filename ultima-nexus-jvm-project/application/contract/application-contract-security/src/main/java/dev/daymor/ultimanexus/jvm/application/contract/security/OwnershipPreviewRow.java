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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * One row of a preview: the identifier of an owned row and the values of its preview fields.
 *
 * <p>
 * The values are positional, in the order of the grant's preview fields, so the persistence layer never has to
 * know the name a generated preview record gives a component.
 * </p>
 *
 * {@snippet :
 *
 * OwnershipPreviewRow row = new OwnershipPreviewRow(id, java.util.Arrays.asList("Road trip"));
 *
 * Object title = row.values().get(0);
 * }
 *
 * @param  id     the identifier of the owned row.
 * @param  values the values of the preview fields, in declaration order; a value may be {@code null}.
 * @author        Malcolm Rozé
 * @see           OwnershipGrantLookup#targetFields
 * @since         0.9.0
 */
public record OwnershipPreviewRow(Object id, List<@Nullable Object> values) {

    /**
     * Canonical constructor copying the values.
     *
     * @param id     the identifier of the owned row.
     * @param values the values of the preview fields.
     */
    public OwnershipPreviewRow {

        Objects.requireNonNull(id, "id");
        values = Collections.unmodifiableList(new ArrayList<>(values));
    }

    /**
     * The identifier as the given type.
     *
     * @param  <T>  the identifier type.
     * @param  type the identifier type of the owned entity.
     * @return      the identifier.
     */
    public <T> T id(final Class<T> type) {

        return type.cast(id);
    }

    /**
     * The value of a preview field as the given type.
     *
     * @param  <T>   the field type.
     * @param  index the position of the field among the preview fields.
     * @param  type  the field type.
     * @return       the value, {@code null} when the row holds none.
     */
    public <T> @Nullable T value(final int index, final Class<T> type) {

        return type.cast(values.get(index));
    }
}
