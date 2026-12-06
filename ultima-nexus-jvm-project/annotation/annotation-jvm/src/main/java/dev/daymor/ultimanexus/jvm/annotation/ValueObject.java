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
 * Groups scalar fields into a generated embeddable value object,
 * or configures the generated embeddable at the class level.
 *
 * <p>
 * <b>On a field</b>: assigns the field to a named group. All
 * fields sharing the same {@link #value()} are combined into a
 * single generated {@code @Embeddable} class. The field is
 * removed from the entity and replaced by an
 * {@code @Embedded} reference to the generated class.
 * </p>
 *
 * <p>
 * <b>On a type</b> (repeatable): configures the generated
 * embeddable class for the named group — annotations to place
 * on the {@code @Embedded} field and on the generated class
 * itself. When placed on the type, it does not assign any
 * fields; use field-level {@code @ValueObject} for that.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @ValueObject(className = "Address", fieldAnnotations = {
 *     Nullable.class
 * })
 * public record Company(
 *     @Nullable UUID id, String name, @ValueObject("Address") @Nullable String street,
 *     @ValueObject("Address") @Nullable String city, @ValueObject("Address") @Nullable String zipCode) {}
 *
 * // Generates:
 * // - Address class with @Embeddable, fields: street, city, zipCode
 * // - CompanyEntity with @Embedded @Nullable Address address
 * }
 *
 * @author Malcolm Rozé
 * @see    ValueObjects
 * @since  0.9.0
 */
@Target({
    ElementType.TYPE, ElementType.FIELD, ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.CLASS)
@Repeatable(ValueObjects.class)
public @interface ValueObject {

    /**
     * The group name. All fields sharing this value are
     * combined into one generated embeddable class.
     *
     * <p>
     * On a type-level annotation, this identifies which
     * field group this configuration applies to. The
     * generated class name is derived from this value
     * (first letter capitalized, e.g., {@code "address"}
     * generates {@code Address}).
     * </p>
     *
     * @return the group name
     */
    String value() default "";

    /**
     * Alias for {@link #value()} — the generated class name.
     *
     * <p>
     * When both {@link #value()} and {@code className} are
     * set, {@code className} takes precedence. Use this for
     * explicit naming (e.g., {@code className = "PostalAddress"}
     * when the group name is {@code "address"}).
     * </p>
     *
     * @return the generated class name, or empty to derive
     *         from {@link #value()}
     */
    String className() default "";

    /**
     * Annotations to place on the {@code @Embedded} field
     * in the generated entity (type-level only).
     *
     * <p>
     * For example, {@code fieldAnnotations = { Nullable.class }}
     * adds {@code @Nullable} to the embedded field.
     * </p>
     *
     * @return annotation types for the embedded field
     */
    Class<?>[] fieldAnnotations() default {};

    /**
     * Annotations to place on the generated
     * {@code @Embeddable} class (type-level only).
     *
     * @return annotation types for the generated class
     */
    Class<?>[] classAnnotations() default {};

    /**
     * Overrides the field name inside the generated
     * embeddable class (field-level only).
     *
     * <p>
     * When empty (the default), the source field name is
     * used as-is (e.g., {@code String street} becomes
     * {@code private String street} in the embeddable).
     * </p>
     *
     * @return the field name override, or empty for default
     */
    String fieldName() default "";
}
