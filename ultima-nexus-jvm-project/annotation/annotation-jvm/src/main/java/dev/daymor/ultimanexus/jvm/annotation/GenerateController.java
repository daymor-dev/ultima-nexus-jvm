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
 * Marks a type for compile-time generation of a REST controller.
 *
 * <p>
 * <b>On an entity</b>: generates a standalone
 * {@code {ClassName}Controller}.
 * </p>
 *
 * <p>
 * <b>On a custom base type</b>: generates
 * {@code {ClassName}Impl} that extends/implements the annotated
 * type. Custom endpoints defined in the base type are inherited.
 * </p>
 *
 * {@snippet :
 * // On entity — generates standalone CompanyController
 * @GenerateEntity
 * @GenerateController("/companies")
 * public record Company(@Nullable UUID id, String name) {}
 *
 * // On custom base — generates CompanyControllerImpl
 * @GenerateController("/companies")
 * public abstract class CompanyController {}
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateEntity
 * @see    CrudOperation
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface GenerateController {

    /**
     * The REST resource path for the generated controller.
     *
     * <p>
     * Shorthand: {@code @GenerateController("/companies")}
     * sets this value directly. When empty (the default), the
     * path is auto-derived from the entity name.
     * </p>
     *
     * @return the REST path, or empty for auto-derivation
     */
    String value() default "";

    /**
     * The entity class to generate for.
     *
     * <p>
     * When {@code void.class} (the default), resolved by
     * convention from the annotated class name. Only used
     * when the annotation is on a custom base type.
     * </p>
     *
     * @return the entity class, or {@code void.class} for
     *         convention-based resolution
     */
    Class<?> entity() default void.class;

    /**
     * The CRUD operations to include.
     *
     * <p>
     * Defaults to all operations.
     * </p>
     *
     * @return the operations to include
     */
    CrudOperation[] operations() default {
        CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.EXISTS_BY_ID,
        CrudOperation.UPDATE_BY_ID, CrudOperation.PATCH_BY_ID, CrudOperation.DELETE_BY_ID
    };

    /**
     * The package for the generated classes.
     *
     * <p>
     * When empty (the default), same package as the annotated
     * type.
     * </p>
     *
     * @return the target package, or empty for same package
     */
    String packageName() default "";
}
