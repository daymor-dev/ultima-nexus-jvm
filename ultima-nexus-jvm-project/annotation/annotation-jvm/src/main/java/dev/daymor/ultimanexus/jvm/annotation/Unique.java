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
 * Marks a record component as part of a database unique
 * constraint.
 *
 * <p>
 * Type-safe alternative to
 * {@link Schema#uniqueConstraints()} for single-column and
 * grouped composite unique constraints. For a single-column
 * unique constraint, place {@code @Unique} on the field. For a
 * composite unique constraint, use the same {@code group} value
 * on 2 or more fields — the column order follows the record
 * component declaration order.
 * </p>
 *
 * {@snippet :
 * // Single-column unique constraint
 * @GenerateEntity
 * public record User(@Nullable UUID id, @Unique String email) {}
 *
 * // Composite unique on (tenantId, code)
 * @GenerateEntity
 * public record Product(
 *     @Nullable UUID id, @Unique(group = "uk_tenant_code") String tenantId,
 *     @Unique(group = "uk_tenant_code") String code) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Schema
 * @see    Indexed
 * @since  0.9.0
 */
@Target({
    ElementType.FIELD, ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.CLASS)
public @interface Unique {

    /**
     * The constraint name.
     *
     * <p>
     * When empty, the framework derives a name from the entity
     * and column(s).
     * </p>
     *
     * @return the constraint name, or empty for auto-derived
     */
    String name() default "";

    /**
     * The composite-unique-constraint group identifier.
     *
     * <p>
     * When 2+ fields share the same non-empty {@code group}, a
     * composite unique constraint is generated. When empty, a
     * single-column constraint on this field is generated.
     * </p>
     *
     * @return the group identifier, or empty for single-column
     */
    String group() default "";
}
