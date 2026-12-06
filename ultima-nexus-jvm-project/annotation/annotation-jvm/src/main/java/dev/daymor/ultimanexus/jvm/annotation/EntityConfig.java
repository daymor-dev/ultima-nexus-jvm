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
 * Nested annotation that groups entity generation configuration.
 *
 * <p>
 * This annotation is not meant to be used standalone — it is
 * embedded within {@link GenerateEntity}, {@link GenerateStack},
 * and {@link GenerateApplication} to avoid duplicating
 * entity-related attributes across multiple annotation
 * definitions.
 * </p>
 *
 * <p>
 * All attributes default to "not set" sentinel values. When
 * used inside {@link GenerateApplication}, unset values fall
 * back to the application-level defaults. When used inside
 * {@link GenerateStack} or {@link GenerateEntity}, unset values
 * are auto-derived from the source type.
 * </p>
 *
 * {@snippet :
 * @GenerateStack(entity = @EntityConfig(versioned = true, auditable = true, tableName = "companies"))
 * public record Company(@Nullable UUID id, String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateEntity
 * @see    GenerateStack
 * @see    GenerateApplication
 * @since  0.9.0
 */
@Target({})
@Retention(RetentionPolicy.CLASS)
public @interface EntityConfig {

    /**
     * The database table name for the generated entity.
     *
     * <p>
     * When empty (the default), the table name is auto-derived
     * from the class name by converting to snake_case
     * (e.g., {@code Company} becomes {@code company}).
     * </p>
     *
     * @return the table name, or empty for auto-derivation
     */
    String tableName() default "";

    /**
     * The suffix appended to the source class name for the
     * generated entity class.
     *
     * <p>
     * Defaults to {@code "Entity"} (e.g., {@code Company}
     * becomes {@code CompanyEntity}).
     * </p>
     *
     * @return the entity class suffix
     */
    String entitySuffix() default "Entity";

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

    /**
     * Whether to generate a {@code @Version} field for
     * optimistic locking.
     *
     * <p>
     * When {@code true}, the generated entity includes a
     * {@code @Version private Long version;} field that
     * Hibernate uses for optimistic concurrency control.
     * Defaults to {@code false}.
     * </p>
     *
     * @return {@code true} to enable optimistic locking
     */
    boolean versioned() default false;

    /**
     * Whether to generate auditing fields for automatic
     * timestamp tracking.
     *
     * <p>
     * When {@code true}, the generated entity includes
     * {@code @CreatedDate Instant createdAt} and
     * {@code @LastModifiedDate Instant lastModifiedAt} fields,
     * and the class is annotated with
     * {@code @EntityListeners(AuditingEntityListener.class)}.
     * Requires {@code @EnableJpaAuditing} on a configuration
     * class. Defaults to {@code false}.
     * </p>
     *
     * <p>
     * On the stores without an ORM ({@code @PersistJdbc},
     * {@code @PersistJooq}, {@code @PersistR2dbc}) the generated entity
     * owns {@code createdAt}, {@code lastModifiedAt},
     * {@code createdBy} and {@code lastModifiedBy} columns instead and
     * the generated adapter stamps every write itself, the author
     * coming from the application's {@code AuditorAware<String>} (from a
     * {@code ReactiveAuditorAware<String>} read from the Reactor context
     * on R2DBC), which the {@code configuration-spring-auditing} module
     * registers over Spring Security.
     * </p>
     *
     * @return {@code true} to enable auditing fields
     */
    boolean auditable() default false;

    /**
     * Whether to enable soft delete via Hibernate's
     * {@code @SoftDelete} annotation.
     *
     * <p>
     * When {@code true}, the generated entity is annotated with
     * {@code @SoftDelete}, which converts physical
     * {@code DELETE} statements into logical deletes
     * (an {@code UPDATE} setting a {@code deleted} column to
     * {@code true}). All queries automatically exclude
     * soft-deleted rows. Defaults to {@code false}.
     * </p>
     *
     * <p>
     * On the reactive stack ({@code @PersistR2dbc}) there is no Hibernate:
     * the generated entity maps an insert-only {@code deleted} column that
     * the R2DBC adapter alone writes, with the same visible behaviour.
     * It cannot be combined with row ownership there, which is rejected at
     * compile time.
     * </p>
     *
     * @return {@code true} to enable soft delete
     */
    boolean softDelete() default false;

    /**
     * Inheritance mapping configuration for JPA entity
     * hierarchies.
     *
     * <p>
     * Groups all inheritance-related attributes (strategy,
     * discriminator column/value, parent type) in a single
     * nested annotation. When left as default, the entity is
     * a standalone entity with no inheritance.
     * </p>
     *
     * {@snippet :
     * @GenerateStack(entity = @EntityConfig(inheritance = @InheritanceConfig(strategy = InheritanceStrategy.JOINED)))
     * public record Vehicle(@Nullable UUID id, String make) {}
     * }
     *
     * @return the inheritance configuration
     * @see    InheritanceConfig
     */
    InheritanceConfig inheritance() default @InheritanceConfig;
}
