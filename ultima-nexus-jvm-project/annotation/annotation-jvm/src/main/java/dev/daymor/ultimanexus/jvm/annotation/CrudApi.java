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
 * Predefined meta-annotation profile: full CRUD API with
 * filtering and count.
 *
 * <p>
 * Composes {@link GenerateStack} + {@link Queryable} (filterable,
 * count). This is the "give me everything" one-liner for
 * beginners.
 * </p>
 *
 * <p>
 * Users can customize by adding individual annotations alongside
 * this profile — direct placement overrides profile defaults.
 * </p>
 *
 * {@snippet :
 * // Full CRUD + filtering + counting — one annotation
 * @CrudApi
 * public record Company(@Nullable UUID id, String name) {}
 *
 * // Same, with caching added (backend chosen by deployment via
 * // the cache starter on the classpath, not by the annotation).
 * @CrudApi
 * @Cached(ttl = "30m")
 * public record Company(@Nullable UUID id, String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateStack
 * @see    Queryable
 * @since  0.9.0
 */
@Target({
    ElementType.TYPE, ElementType.ANNOTATION_TYPE
})
@Retention(RetentionPolicy.CLASS)
@GenerateStack
@Queryable(filterable = true, count = true)
public @interface CrudApi {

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
     * @CrudApi(path = "/catalogue")
     * public record Product(@Nullable UUID id, String name) {}
     * }
     *
     * @return the REST path, or empty for auto-derived
     */
    String path() default "";
}
