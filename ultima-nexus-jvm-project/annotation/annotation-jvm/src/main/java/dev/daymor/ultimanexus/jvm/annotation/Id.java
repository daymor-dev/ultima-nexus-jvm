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
 * Configures the identifier generation strategy for generated
 * entities.
 *
 * <p>
 * When absent, the framework auto-detects the strategy from the
 * id field type: {@code UUID} fields default to UUIDv7,
 * {@code Long}/{@code Integer} fields default to IDENTITY.
 * This annotation overrides the auto-detection.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Id(strategy = "SEQUENCE", sequence = "company_seq", allocationSize = 50)
 * public record Company(@Nullable UUID id, String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    EntityConfig
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface Id {

    /**
     * The ID generation strategy.
     *
     * <p>
     * Supported values: {@code "AUTO"} (default — framework picks
     * based on field type), {@code "UUIDv4"}, {@code "UUIDv7"},
     * {@code "TSID"}, {@code "SEQUENCE"}, {@code "IDENTITY"}.
     * </p>
     *
     * @return the strategy name
     */
    String strategy() default "AUTO";

    /**
     * The sequence name for {@code SEQUENCE} strategy.
     *
     * @return the sequence name, or empty for auto-derived
     */
    String sequence() default "";

    /**
     * The allocation size for {@code SEQUENCE} strategy.
     *
     * @return the allocation size (default 50)
     */
    int allocationSize() default 50;

    /**
     * Whether to generate a strongly-typed ID wrapper.
     *
     * <p>
     * When {@code true}, the framework generates a plain
     * {@code CompanyId} domain record plus a JPA
     * {@code @Embeddable CompanyIdEmbeddable} that the entity uses as
     * its {@code @EmbeddedId}. (The JPA specification forbids an
     * {@code AttributeConverter} on an {@code @Id} field, so the typed
     * id is mapped as a single-column embedded id rather than a
     * converted simple id.) Under {@code @GenerateStack} the framework
     * also emits a Spring MVC {@code Converter} for path-variable
     * binding. An {@code @EmbeddedId} identifier is assigned by the
     * caller, not generated.
     * </p>
     *
     * @return true to generate a typed ID wrapper
     */
    boolean stronglyTyped() default false;

    /**
     * The database column name for the primary key.
     *
     * <p>
     * When empty (the default), the column name is {@code "id"}.
     * </p>
     *
     * @return the column name, or empty for default
     */
    String columnName() default "";
}
