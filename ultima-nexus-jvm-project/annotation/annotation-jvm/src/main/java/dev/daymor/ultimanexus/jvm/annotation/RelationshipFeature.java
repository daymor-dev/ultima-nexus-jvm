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
 * Enumerates the code generation features available for a
 * {@link Relationship}.
 *
 * <p>
 * Each feature generates a complete hexagonal stack:
 * Repository → OutputPort → Service → InputAdapter → Controller.
 * Features that don't apply to a relationship type are silently
 * ignored with a compile-time warning.
 * </p>
 *
 * <p>
 * <b>Singular vs plural relationships:</b>
 * </p>
 * <ul>
 * <li><b>{@link #COUNT}</b> and <b>{@link #EXISTS}</b> only generate
 * distinct code on plural relationships ({@code @ManyToMany} /
 * {@code @OneToMany}). On singular relationships
 * ({@code @ManyToOne} / {@code @OneToOne}) they are no-ops:
 * {@code FIND} alone auto-registers the {@code <relationship>.id}
 * filter path, and the entity-level filter-aware count surface
 * (enabled by {@code @Queryable(count = true)}) answers count and
 * existence questions through {@code GET /entities/count?relation.id=X}
 * (returning {@code 0} or a positive integer). Setting them on the
 * singular side produces a compile-time warning.</li>
 * <li><b>{@link #FIND}</b> on a singular relationship requires the
 * hosting entity to opt in to filtering with
 * {@code @Queryable(filterable = true)}.</li>
 * </ul>
 *
 * {@snippet :
 * // ManyToOne — find by parent id (FIND alone is enough; entity-level
 * // @Queryable(count = true) covers count via /count?company.id=X)
 * @Relationship(generate = {RelationshipFeature.FIND})
 * @Nullable Company company
 *
 * // ManyToMany — link/unlink + find linked + sub-resource count
 * @Relationship(type = RelationshipType.MANY_TO_MANY,
 *     generate = {RelationshipFeature.LINK, RelationshipFeature.FIND, RelationshipFeature.COUNT})
 * @Nullable Set<Course> courses
 * }
 *
 * @author Malcolm Rozé
 * @see    Relationship
 * @since  0.9.0
 */
public enum RelationshipFeature {

    /**
     * Paginated finder.
     *
     * <p>
     * For {@code @ManyToOne} / {@code @OneToOne}: auto-registers
     * the {@code <relationship>.id} filter path on the hosting
     * entity's {@code FilterRequest}, so callers can issue
     * {@code GET /children?relation.id=<X>} (and, when
     * {@code @Queryable(count = true)} is set,
     * {@code GET /children/count?relation.id=<X>}). Requires
     * {@code @Queryable(filterable = true)} on the hosting entity.
     * </p>
     *
     * <p>
     * For {@code @ManyToMany} (requires {@link #LINK}): generates
     * an efficient {@code Specification}-driven finder returning
     * actual linked target entities and a
     * {@code GET /{id}/target} endpoint with full pagination,
     * filtering, and {@code ?expand=...} support.
     * </p>
     */
    FIND,

    /**
     * Sub-resource cardinality count (plural relationships only).
     *
     * <p>
     * For {@code @ManyToMany} (requires {@link #LINK}): generates
     * a {@code GET /{id}/target/count} endpoint backed by a
     * {@code SELECT COUNT(*)} on the join table.
     * </p>
     *
     * <p>
     * <b>No effect on singular relationships</b>
     * ({@code @ManyToOne}, {@code @OneToOne}). The compiler emits a
     * warning when this flag is used on the singular side. Use
     * {@code @Queryable(count = true)} on the hosting entity and
     * {@code GET /entities/count?relation.id=<X>} instead — same
     * SQL, no relationship-level flag needed.
     * </p>
     */
    COUNT,

    /**
     * Sub-resource existence probe (plural relationships only).
     *
     * <p>
     * For {@code @ManyToMany} (requires {@link #LINK}): generates
     * a {@code GET /{id}/target/exists} endpoint backed by a
     * single-row probe on the join table.
     * </p>
     *
     * <p>
     * <b>No effect on singular relationships</b>
     * ({@code @ManyToOne}, {@code @OneToOne}). The compiler emits a
     * warning when this flag is used on the singular side. Use
     * {@code @Queryable(count = true)} and
     * {@code GET /entities/count?relation.id=<X>} (interpret a
     * non-zero result as "exists") — no relationship-level flag
     * needed.
     * </p>
     */
    EXISTS,

    /**
     * Link/unlink management for {@code @ManyToMany}.
     *
     * <p>
     * Generates an intermediate join entity with
     * {@code @EmbeddedId}, a join repository, and idempotent
     * link/unlink endpoints through the full hexagonal stack:
     * {@code PUT /{id}/target/{targetId}} (link) and
     * {@code DELETE /{id}/target/{targetId}} (unlink).
     * </p>
     *
     * <p>
     * Ignored on {@code @ManyToOne}, {@code @OneToMany}, and
     * {@code @OneToOne} (produces a compile-time warning).
     * </p>
     */
    LINK,

    /**
     * Sub-resource endpoints for {@code @ManyToOne}.
     *
     * <p>
     * Generates a dedicated sub-resource controller with:
     * {@code GET /parents/{parentId}/children} (paginated
     * listing) and
     * {@code POST /parents/{parentId}/children} (create under
     * parent). Requires {@link #FIND}.
     * </p>
     *
     * <p>
     * Ignored on {@code @ManyToMany}, {@code @OneToMany}, and
     * {@code @OneToOne} (produces a compile-time warning).
     * </p>
     */
    SUB_RESOURCE,

    /**
     * Creates a parent together with its children in one request.
     *
     * <p>
     * Declared on the parent's {@code @OneToMany} collection, whose
     * {@code mappedBy} names the child's to-one back to the parent. The child's
     * stack generates {@code POST /parents/with-children}, whose body carries the
     * parent and the list of children (named after the collection), stores them in
     * a single transaction and answers the parent with every child, ids included.
     * One refused child refuses the whole request and nothing is stored.
     * </p>
     *
     * <p>
     * Every child is written through its own use case, so what protects a single
     * child create protects each of these: {@code @OwnedThrough} and
     * {@code @OwnedBy} scopes, write guards and the child's constraints. A child
     * body names no parent — it takes the parent being created — so the child's
     * property pointing at the parent must be {@code @Nullable}. Both entities
     * generate a DTO ({@code @GenerateDto}), the child's store holds its parent as
     * the parent's domain type, and the stack is blocking.
     * </p>
     *
     * {@snippet :
     * @Relationship(type = RelationshipType.ONE_TO_MANY, mappedBy = "playlist",
     *     generate = {RelationshipFeature.CREATE_WITH_CHILDREN})
     * @Nullable List<PlaylistEntry> entries
     * }
     *
     * <p>
     * Has no effect on a relationship that is not a {@code @OneToMany} with a
     * {@code mappedBy}.
     * </p>
     */
    CREATE_WITH_CHILDREN,

    /**
     * Edits the ordered children of a parent in place on the parent's generated
     * web form.
     *
     * <p>
     * Declared on the parent's {@code @OneToMany} collection, which must be an
     * ordered list ({@link Relationship#orderBy()}) and must also declare
     * {@link #FIND}. When the parent has {@code @GenerateFrontend}, the Vaadin form
     * and the htmx edit page of an existing parent show the collection as a list of
     * editable rows, each with the child's editable scalar properties: a row can be
     * added, edited, moved up or down, or removed, and one save stores the whole
     * list. The children are written through the child's own service in one
     * transaction, so what protects a single child write ({@code @OwnedThrough},
     * {@code @OwnedBy}, write guards, constraints) protects each of these; the
     * framework owns the ordering property and stores each child with its index in
     * the list saved, from {@code 0}.
     * </p>
     *
     * <p>
     * A Compose frontend of the parent ({@code @GenerateFrontend(backends = "compose")}
     * with {@code @GenerateClient}) shows the same rows on the form of an existing
     * parent. The app reaches the children through two REST endpoints the child's
     * stack generates under the parent's path, {@code GET} and {@code PUT}
     * {@code /{id}/<collection>-editor}, which call the same accessor: the parent is
     * read through its own service on every call, so a parent the caller may not read
     * answers not found and one it may not change refuses the replace.
     * </p>
     *
     * <p>
     * The child's stack generates the accessor the form reads and saves through, so
     * the child's property pointing at the parent must be held as the parent's
     * domain type. The editor needs the service-bound, blocking frontend: a
     * client-bound or reactive form does not show it, and a declaration this stack
     * cannot serve is reported as a compiler note.
     * </p>
     *
     * {@snippet :
     * @Relationship(type = RelationshipType.ONE_TO_MANY, mappedBy = "shelf", orderBy = "position",
     *     generate = {RelationshipFeature.FIND, RelationshipFeature.CHILDREN_EDITOR})
     * @Nullable Set<Book> books
     * }
     *
     * <p>
     * Has no effect on a relationship that is not a {@code @OneToMany} with a
     * {@code mappedBy} and an {@code orderBy}.
     * </p>
     */
    CHILDREN_EDITOR
}
