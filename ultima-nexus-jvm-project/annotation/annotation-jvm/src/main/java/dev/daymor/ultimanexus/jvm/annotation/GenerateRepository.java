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
 * Marks a type for compile-time generation of a Spring Data JPA
 * repository interface.
 *
 * <p>
 * <b>On an entity</b>: when placed on a domain record, interface,
 * or class, generates a standalone {@code {ClassName}Repository}.
 * </p>
 *
 * <p>
 * <b>On a custom base type</b>: when placed on an interface or
 * abstract class that is not itself an entity, generates
 * {@code {ClassName}Impl} that extends the annotated type. The
 * entity is resolved from the {@link #entity()} attribute or by
 * convention (strip the {@code Repository} suffix).
 * </p>
 *
 * {@snippet :
 * // Mode 1: On entity — generates standalone CompanyRepository
 * @GenerateEntity
 * @GenerateRepository
 * public record Company(@Nullable UUID id, @Nullable String name) {}
 *
 * // Mode 2: On custom interface — generates CompanyRepositoryImpl
 * @GenerateRepository
 * public interface CompanyRepository {
 *
 *     List<CompanyEntity> findByNameContaining(String name);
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
public @interface GenerateRepository {

    /**
     * The entity class to generate for.
     *
     * <p>
     * When set to {@code void.class} (the default), resolved by
     * convention: the annotated class name with the layer suffix
     * stripped (e.g., {@code CompanyRepository} resolves to
     * {@code Company}). Only used when the annotation is on a
     * custom base type, not on the entity itself.
     * </p>
     *
     * @return the entity class, or {@code void.class} for
     *         convention-based resolution
     */
    Class<?> entity() default void.class;

    /**
     * The CRUD operations to include in the generated repository.
     *
     * <p>
     * Defaults to all operations. Only the repository-relevant
     * operations ({@link CrudOperation#SAVE},
     * {@link CrudOperation#FIND_BY_ID},
     * {@link CrudOperation#EXISTS_BY_ID},
     * {@link CrudOperation#DELETE_BY_ID}) produce repository
     * fragments; other operations are silently ignored.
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
