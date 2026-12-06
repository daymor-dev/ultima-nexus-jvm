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
 * Predefined meta-annotation profile: read-only reference data
 * API with caching and filtering.
 *
 * <p>
 * Composes {@link GenerateStack} (read-only operations) +
 * {@link Persistence} (immutable) + {@link Cached} +
 * {@link Queryable} (filterable). Ideal for reference/lookup
 * tables (Country, Currency, Status).
 * </p>
 *
 * {@snippet :
 * // Read-only, cached, filterable — one annotation
 * @ReadOnlyApi
 * public record Country(@Nullable UUID id, String name, String code) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateStack
 * @see    Persistence
 * @see    Cached
 * @see    Queryable
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
@GenerateStack(operations = {
    CrudOperation.FIND_BY_ID, CrudOperation.EXISTS_BY_ID
})
@Persistence(immutable = true)
@Cached
@Queryable(filterable = true)
public @interface ReadOnlyApi {

    /**
     * The REST path for the generated endpoints.
     *
     * <p>
     * When empty (the default), the path is auto-derived from the
     * record name (e.g., {@code Company} becomes
     * {@code /companies}). A path written on {@link GenerateStack}
     * placed directly on the record takes precedence over this one.
     * </p>
     *
     * {@snippet :
     * @ReadOnlyApi(path = "/catalogue")
     * public record Product(@Nullable UUID id, String name) {}
     * }
     *
     * @return the REST path, or empty for auto-derived
     */
    String path() default "";
}
