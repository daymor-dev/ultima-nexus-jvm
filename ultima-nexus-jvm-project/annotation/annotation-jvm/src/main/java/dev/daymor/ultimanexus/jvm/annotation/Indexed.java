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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a record component for inclusion in a database index.
 *
 * <p>
 * Type-safe alternative to {@link Schema#indexes()} for
 * single-column and grouped composite indexes. For a simple
 * single-column index, place {@code @Indexed} on the field. For
 * a composite index, use the same {@code group} value on 2 or
 * more fields — the column order in the index follows the
 * record component declaration order.
 * </p>
 *
 * {@snippet :
 * // Single-column index
 * @GenerateEntity
 * public record User(@Nullable UUID id, @Indexed String email) {}
 *
 * // Composite index on (tenantId, status), in declaration order
 * @GenerateEntity
 * public record Task(
 *     @Nullable UUID id, @Indexed(group = "idx_tenant_status") String tenantId,
 *     @Indexed(group = "idx_tenant_status") String status) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Schema
 * @see    Unique
 * @since  0.9.0
 */
@Target({
    ElementType.FIELD, ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.CLASS)
public @interface Indexed {

    /**
     * The index name.
     *
     * <p>
     * When empty, the framework derives a name from the entity
     * and column(s).
     * </p>
     *
     * @return the index name, or empty for auto-derived
     */
    String name() default "";

    /**
     * The composite-index group identifier.
     *
     * <p>
     * When 2+ fields share the same non-empty {@code group}, a
     * composite index is generated spanning those fields in
     * declaration order. When empty, a single-column index on
     * this field is generated.
     * </p>
     *
     * @return the group identifier, or empty for single-column
     */
    String group() default "";

    /**
     * Whether the index is unique.
     *
     * <p>
     * Prefer {@link Unique} for pure uniqueness — this attribute
     * is a convenience for the rare case of a unique index with
     * a specific name or group.
     * </p>
     *
     * @return true for a unique index (default false)
     */
    boolean unique() default false;
}
