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
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares a database {@code CHECK} constraint as a SQL
 * expression.
 *
 * <p>
 * When placed on a record component (field-level), the check is
 * emitted on the column definition. When placed on the type
 * (table-level), the check is emitted on the table — typically
 * used for cross-column constraints. Repeatable at both levels.
 * </p>
 *
 * <p>
 * Maps to Jakarta Persistence 3.2
 * {@code @CheckConstraint} on the generated entity.
 * </p>
 *
 * {@snippet :
 * // Field-level: column check
 * @GenerateEntity
 * public record Post(@Nullable UUID id, @Check("length(title) >= 3") String title) {}
 *
 * // Type-level: cross-column check
 * @GenerateEntity
 * @Check(name = "chk_date_order", expression = "start_date < end_date")
 * public record Event(@Nullable UUID id, Instant startDate, Instant endDate) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Schema
 * @since  0.9.0
 */
@Target({
    ElementType.TYPE, ElementType.FIELD, ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.CLASS)
@Repeatable(Check.Checks.class)
public @interface Check {

    /**
     * The SQL expression to enforce.
     *
     * {@snippet :
     * @Check("amount > 0")
     * @Check(expression = "start < end", name = "chk_order")
     * }
     *
     * @return the SQL expression
     */
    String value() default "";

    /**
     * Alias for {@link #value()} when using other attributes.
     *
     * @return the SQL expression
     */
    String expression() default "";

    /**
     * The constraint name.
     *
     * <p>
     * When empty, the provider generates a name.
     * </p>
     *
     * @return the constraint name, or empty for provider default
     */
    String name() default "";

    /**
     * Container for repeated {@link Check} annotations.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Target({
        ElementType.TYPE, ElementType.FIELD, ElementType.RECORD_COMPONENT
    })
    @Retention(RetentionPolicy.CLASS)
    @interface Checks {

        /**
         * The contained {@link Check} instances.
         *
         * @return the checks
         */
        Check[] value();
    }
}
