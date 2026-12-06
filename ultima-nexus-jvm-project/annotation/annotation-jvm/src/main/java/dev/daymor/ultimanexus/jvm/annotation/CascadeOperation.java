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
 * Enumerates the JPA cascade operations that can be configured
 * via {@link Relationship#cascade()}.
 *
 * <p>
 * This enum mirrors {@code jakarta.persistence.CascadeType} to
 * avoid requiring a Jakarta Persistence dependency in the
 * annotation module. The annotation processor maps these values
 * to the corresponding JPA cascade types during code generation.
 * </p>
 *
 * <p>
 * <b>Best practices</b>:
 * </p>
 * <ul>
 * <li>{@code @OneToMany} (parent → children): use
 * {@link #PERSIST} + {@link #MERGE}.</li>
 * <li>{@code @ManyToOne} (child → parent): use no cascade
 * (the default).</li>
 * <li>{@code @ManyToMany}: use no cascade (the default).</li>
 * <li>Never use {@link #REMOVE} on {@code @ManyToOne} or
 * {@code @ManyToMany} — it deletes the shared entity.</li>
 * </ul>
 *
 * {@snippet :
 *
 * @Relationship(cascade = {
 *     CascadeOperation.PERSIST, CascadeOperation.MERGE
 * })
 * Set<Department> departments;
 * }
 *
 * @author Malcolm Rozé
 * @see    Relationship
 * @since  0.9.0
 */
public enum CascadeOperation {

    /**
     * Cascade persist operations.
     */
    PERSIST,

    /**
     * Cascade merge operations.
     */
    MERGE,

    /**
     * Cascade remove operations.
     *
     * <p>
     * <b>Warning</b>: never use on {@code @ManyToOne} or
     * {@code @ManyToMany} — deleting a child would cascade
     * and delete the shared parent or associated entity.
     * </p>
     */
    REMOVE,

    /**
     * Cascade refresh operations.
     */
    REFRESH,

    /**
     * Cascade detach operations.
     */
    DETACH,

    /**
     * Cascade all operations.
     *
     * <p>
     * Equivalent to specifying all individual cascade types.
     * Use with caution — only appropriate for strict
     * aggregate-root patterns where the child entity is fully
     * owned by the parent.
     * </p>
     */
    ALL
}
