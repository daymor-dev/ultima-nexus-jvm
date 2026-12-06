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

/**
 * Enumerates the JPA relationship types that can be configured
 * via {@link Relationship}.
 *
 * <p>
 * This enum determines which JPA annotation is generated on the
 * entity field: {@code @ManyToOne}, {@code @OneToMany},
 * {@code @OneToOne}, or {@code @ManyToMany}. The framework
 * auto-detects relationship type from the property type when
 * possible, but this enum allows explicit overrides.
 * </p>
 *
 * <p>
 * <b>Best practice</b>: prefer {@link #MANY_TO_ONE} (unidirectional)
 * as the cleanest default. Use {@link #ONE_TO_MANY} only when
 * navigation from parent to children is required. See Vlad Mihalcea
 * and Thorben Janssen's recommendations.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * public record Department(
 *     @Nullable UUID id, String title, @Relationship(type = RelationshipType.MANY_TO_ONE) Company company) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Relationship
 * @since  0.9.0
 */
public enum RelationshipType {

    /**
     * Auto-detect the relationship type from the property type.
     *
     * <p>
     * Single references to generated entities default to
     * {@code @ManyToOne}. {@code Set<T>} / {@code List<T>} /
     * {@code Collection<T>} references default to
     * {@code @OneToMany}.
     * </p>
     */
    AUTO,

    /**
     * Many-to-one relationship ({@code @ManyToOne}).
     *
     * <p>
     * The recommended and cleanest relationship type. The child
     * entity owns the foreign key. Always generated with
     * {@code FetchType.LAZY}.
     * </p>
     */
    MANY_TO_ONE,

    /**
     * One-to-many relationship ({@code @OneToMany}).
     *
     * <p>
     * Generated on the parent entity with {@code mappedBy}.
     * Requires a corresponding {@code @ManyToOne} on the child
     * entity. Uses {@code Set} by default to avoid Hibernate
     * bag semantics.
     * </p>
     */
    ONE_TO_MANY,

    /**
     * One-to-one relationship ({@code @OneToOne}).
     *
     * <p>
     * Generated with {@code FetchType.LAZY}. Prefer shared
     * primary key ({@code @MapsId}) when possible.
     * </p>
     */
    ONE_TO_ONE,

    /**
     * Many-to-many relationship ({@code @ManyToMany}).
     *
     * <p>
     * By default generates an intermediate entity for clean
     * lifecycle management. Set
     * {@link Relationship#joinTable()} to {@code true}
     * for a direct {@code @JoinTable} mapping without an
     * intermediate entity.
     * </p>
     */
    MANY_TO_MANY
}
