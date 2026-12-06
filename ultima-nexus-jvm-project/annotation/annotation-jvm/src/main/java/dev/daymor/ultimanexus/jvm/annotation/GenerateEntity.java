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
 * Marks a type for compile-time generation of a JPA entity class
 * containing fields, getters, setters, {@code equals},
 * {@code hashCode}, and {@code compareTo}.
 *
 * <p>
 * When this annotation is present on a type, an annotation processor
 * generates {@code {ClassName}Entity} in the same package. The
 * behavior depends on the source kind:
 * </p>
 * <ul>
 * <li><b>Interface</b>: generates a class that implements the
 * interface, extracting properties from getter methods.</li>
 * <li><b>Abstract class</b>: generates a class that extends the
 * abstract class, extracting properties from abstract getters.</li>
 * <li><b>Concrete class</b>: generates a standalone class,
 * extracting properties from declared fields.</li>
 * <li><b>Record</b>: generates a standalone class, extracting
 * properties from record components.</li>
 * </ul>
 *
 * {@snippet :
 * // Record with versioning and soft delete
 * @GenerateEntity(@EntityConfig(versioned = true, softDelete = true))
 * public record Company(@Nullable UUID id, String name) {}
 *
 * // Plain usage (all defaults)
 * @GenerateEntity
 * public record Department(@Nullable UUID id, String title) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface GenerateEntity {

    /**
     * Entity configuration: table name, suffix, package, JPA
     * features (versioning, auditing, soft delete, inheritance).
     *
     * <p>
     * Shorthand: {@code @GenerateEntity(@EntityConfig(...))}
     * sets this value directly.
     * </p>
     *
     * @return the entity configuration
     * @see    EntityConfig
     */
    EntityConfig value() default @EntityConfig;
}
