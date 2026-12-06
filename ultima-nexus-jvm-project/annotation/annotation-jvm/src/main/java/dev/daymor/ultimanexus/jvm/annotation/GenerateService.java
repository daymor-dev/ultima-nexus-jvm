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
 * Marks a type for compile-time generation of a service class.
 *
 * <p>
 * <b>On an entity</b>: when placed on a domain record, interface,
 * or class, generates a standalone {@code {ClassName}Service}.
 * </p>
 *
 * <p>
 * <b>On a custom base type</b>: when placed on an interface or
 * abstract class that is not itself an entity, generates
 * {@code {ClassName}Impl} that extends/implements the annotated
 * type. The entity is resolved from the {@link #entity()} attribute
 * or by convention (strip the {@code Service} suffix from the
 * class name).
 * </p>
 *
 * {@snippet :
 * // Mode 1: On entity — generates standalone CompanyService
 * @GenerateEntity
 * @GenerateService
 * public record Company(@Nullable UUID id, @Nullable String name) {}
 *
 * // Mode 2: On custom interface — generates CompanyServiceImpl
 * @GenerateService
 * public interface CompanyService {
 *
 *     default CompanyReport generateReport(UUID id) {
 *
 *         // custom business logic
 *         return new CompanyReport();
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateEntity
 * @see    CrudOperation
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface GenerateService {

    /**
     * The entity class to generate for.
     *
     * <p>
     * When set to {@code void.class} (the default), resolved by
     * convention: the annotated class name with the layer suffix
     * stripped (e.g., {@code CompanyService} resolves to
     * {@code Company}). Only used when the annotation is on a
     * custom base type (interface or abstract class), not on the
     * entity itself.
     * </p>
     *
     * {@snippet :
     * @GenerateService(entity = Product.class)
     * public interface ProductService {
     *     // custom methods
     * }
     * }
     *
     * @return the entity class, or {@code void.class} for
     *         convention-based resolution
     */
    Class<?> entity() default void.class;

    /**
     * The CRUD operations to include in the generated service.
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
     * When empty (the default), the generated classes are
     * placed in the same package as the annotated type.
     * </p>
     *
     * @return the target package, or empty for same package
     */
    String packageName() default "";
}
