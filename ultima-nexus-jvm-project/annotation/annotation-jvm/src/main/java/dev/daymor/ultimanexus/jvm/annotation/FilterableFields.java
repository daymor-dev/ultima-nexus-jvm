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

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Fine-grained selection of filterable fields on a queryable
 * entity.
 *
 * <p>
 * Used as the value of {@link Queryable#fields()}. The default
 * {@code @FilterableFields} (both {@code include} and
 * {@code exclude} empty) means "every property is filterable".
 * Setting {@code include} narrows the filterable surface to that
 * exact whitelist; setting {@code exclude} subtracts the listed
 * properties from the candidate set. The two attributes may be
 * combined; {@code exclude} is applied after {@code include}.
 * </p>
 *
 * <p>
 * Property names refer to record components or instance fields
 * declared on the entity record. Names that do not match any
 * declared property are ignored silently — the resolved filter
 * surface is the intersection of declared properties with the
 * include/exclude rules.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Queryable(filterable = true, fields = @FilterableFields(exclude = {
 *     "passwordHash"
 * }))
 * public record User(@Nullable UUID id, String email, String passwordHash) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Queryable
 * @since  0.9.0
 */
@Target({})
@Retention(RetentionPolicy.CLASS)
public @interface FilterableFields {

    /**
     * The exact whitelist of filterable property names.
     *
     * <p>
     * When empty, every property is a candidate (subject to
     * {@link #exclude()}). When non-empty, only the listed
     * properties are candidates.
     * </p>
     *
     * @return the property names to include.
     */
    String[] include() default {};

    /**
     * Property names to remove from the filterable surface.
     *
     * <p>
     * Applied after {@link #include()}. Useful for excluding a
     * small number of sensitive fields (passwords, internal flags)
     * while keeping the include-all default for everything else.
     * </p>
     *
     * @return the property names to exclude.
     */
    String[] exclude() default {};
}
