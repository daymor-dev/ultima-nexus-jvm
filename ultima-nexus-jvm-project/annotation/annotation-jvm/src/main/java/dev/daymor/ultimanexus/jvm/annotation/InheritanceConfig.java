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
 * Nested annotation that configures JPA inheritance mapping for
 * a generated entity.
 *
 * <p>
 * This annotation is not used standalone — it is embedded within
 * {@link EntityConfig#inheritance()} to group inheritance-related
 * attributes separately from general entity configuration.
 * </p>
 *
 * {@snippet :
 * @GenerateStack(
 *     entity = @EntityConfig(
 *         inheritance = @InheritanceConfig(strategy = InheritanceStrategy.SINGLE_TABLE, discriminatorColumn = "type")))
 * public record Vehicle(@Nullable UUID id, String make) {}
 *
 * @GenerateStack(
 *     entity = @EntityConfig(inheritance = @InheritanceConfig(discriminatorValue = "CAR", parent = Vehicle.class)))
 * public record Car(@Nullable UUID id, String make, int doors) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    EntityConfig
 * @see    InheritanceStrategy
 * @since  0.9.0
 */
@Target({})
@Retention(RetentionPolicy.CLASS)
public @interface InheritanceConfig {

    /**
     * The inheritance mapping strategy.
     *
     * <p>
     * Defaults to {@link InheritanceStrategy#NONE} (standalone
     * entity). Set to {@link InheritanceStrategy#SINGLE_TABLE},
     * {@link InheritanceStrategy#JOINED}, or
     * {@link InheritanceStrategy#TABLE_PER_CLASS} to generate
     * a JPA {@code @Inheritance} annotation. Set to
     * {@link InheritanceStrategy#MAPPED_SUPERCLASS} to generate
     * {@code @MappedSuperclass} instead of {@code @Entity}.
     * </p>
     *
     * @return the inheritance strategy
     */
    InheritanceStrategy strategy() default InheritanceStrategy.NONE;

    /**
     * The discriminator column name.
     *
     * <p>
     * Only meaningful when {@link #strategy()} is
     * {@link InheritanceStrategy#SINGLE_TABLE} or
     * {@link InheritanceStrategy#JOINED}. Defaults to
     * {@code "dtype"} (the JPA default).
     * </p>
     *
     * @return the discriminator column name
     */
    String discriminatorColumn() default "dtype";

    /**
     * The discriminator value for this entity in an inheritance
     * hierarchy.
     *
     * <p>
     * When non-empty, the generated entity receives a
     * {@code @DiscriminatorValue} annotation. Used for child
     * entities in a hierarchy where the parent defines the
     * {@link #strategy()}.
     * </p>
     *
     * @return the discriminator value, or empty for default
     */
    String discriminatorValue() default "";

    /**
     * The parent entity type for JPA inheritance hierarchies.
     *
     * <p>
     * When set, the generated entity {@code extends} the parent
     * entity instead of implementing {@code Identifiable}
     * directly. The parent's {@code @Id}, {@code @Version},
     * auditing fields, and identity methods are inherited.
     * </p>
     *
     * <p>
     * The parent type must also be annotated with a generation
     * annotation and define a {@link #strategy()}.
     * </p>
     *
     * @return the parent type, or {@code void.class} for no
     *         parent
     */
    Class<?> parent() default void.class;
}
