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
 * Configures a JPA relationship on an entity property.
 *
 * <p>
 * When placed on a field or record component, this annotation
 * explicitly configures the JPA relationship mapping. Without
 * this annotation, the processor auto-detects relationships:
 * </p>
 * <ul>
 * <li>A single reference to another generated entity type
 * is inferred as {@code @ManyToOne}.</li>
 * <li>A {@code Set<T>}, {@code List<T>}, or
 * {@code Collection<T>} where T is a generated entity
 * is inferred as {@code @OneToMany}.</li>
 * </ul>
 *
 * <p>
 * <b>Directionality</b>: by default, relationships are
 * <b>unidirectional</b>. Set {@link #bidirectional()} to
 * {@code true} to generate the inverse side. For
 * {@code @ManyToOne}, this means generating
 * {@code @OneToMany(mappedBy = ...)} on the parent entity.
 * Unidirectional {@code @ManyToOne} is the cleanest and most
 * efficient mapping (Vlad Mihalcea, Thorben Janssen).
 * </p>
 *
 * <p>
 * <b>@ManyToMany</b>: by default generates an intermediate
 * entity for clean lifecycle management. Set
 * {@link #joinTable()} to {@code true} for a direct
 * {@code @JoinTable} mapping.
 * </p>
 *
 * {@snippet :
 * // Auto-detected @ManyToOne (unidirectional, default)
 * @GenerateStack
 * public record Department(@Nullable UUID id, String title, Company company) {}
 *
 * // Explicit bidirectional with custom cascade
 * @GenerateStack
 * public record Department(@Nullable UUID id, String title, @Relationship(bidirectional = true) Company company) {}
 *
 * // ManyToMany with link + find
 * @GenerateStack
 * public record Student(
 *     @Nullable UUID id, String name, @Relationship(type = RelationshipType.MANY_TO_MANY, generate = {
 *         LINK, FIND
 *     }) Set<Course> courses){
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationshipType
 * @since  0.9.0
 */
@Target({
    ElementType.FIELD, ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.CLASS)
public @interface Relationship {

    /**
     * The relationship type.
     *
     * <p>
     * Defaults to {@link RelationshipType#AUTO}, which infers
     * the type from the property (single reference →
     * {@code @ManyToOne}, collection → {@code @OneToMany}).
     * </p>
     *
     * @return the relationship type
     */
    RelationshipType type() default RelationshipType.AUTO;

    /**
     * Whether the relationship is bidirectional.
     *
     * <p>
     * When {@code true}, the processor generates the inverse
     * mapping on the target entity. For {@code @ManyToOne},
     * this generates {@code @OneToMany(mappedBy = ...)} with
     * bidirectional helper methods ({@code addChild},
     * {@code removeChild}) on the parent entity.
     * </p>
     *
     * <p>
     * Defaults to {@code false} (unidirectional).
     * </p>
     *
     * @return {@code true} for bidirectional mapping
     */
    boolean bidirectional() default false;

    /**
     * The {@code mappedBy} attribute for the inverse side of a
     * bidirectional relationship.
     *
     * <p>
     * When empty (the default), auto-derived from the field
     * name on the owning side.
     * </p>
     *
     * @return the mappedBy value, or empty for auto-derivation
     */
    String mappedBy() default "";

    /**
     * Whether to enable orphan removal on collection
     * relationships.
     *
     * <p>
     * Only meaningful for {@code @OneToMany} and
     * {@code @OneToOne}. When {@code true}, removing a child
     * from the collection also deletes it from the database.
     * </p>
     *
     * @return {@code true} to enable orphan removal
     */
    boolean orphanRemoval() default false;

    /**
     * The cascade types for this relationship.
     *
     * <p>
     * Defaults to {@code PERSIST} and {@code MERGE} for
     * {@code @OneToMany} and {@code @OneToOne}. Defaults to
     * no cascade for {@code @ManyToOne} and
     * {@code @ManyToMany} (safe defaults).
     * </p>
     *
     * @return the cascade types
     */
    CascadeOperation[] cascade() default {};

    /**
     * The child property that orders this collection, for a
     * {@code @OneToMany} whose children form an ordered list.
     *
     * <p>
     * Names an integer property of the child ({@code int}, {@code Integer},
     * {@code long} or {@code Long}) that is primitive or {@code @Nullable}, since
     * a request leaves it out. The framework owns it: the create-with-children
     * request ({@link RelationshipFeature#CREATE_WITH_CHILDREN}) stores each
     * child with its index in the list sent, from {@code 0}, whatever the request
     * names, and the sub-resource listing of the collection
     * ({@link RelationshipFeature#FIND}) returns the children in that order unless
     * the caller asks for another. Empty (the default) leaves the order to the
     * store.
     * </p>
     *
     * {@snippet :
     * @Relationship(
     *     type = RelationshipType.ONE_TO_MANY,
     *     mappedBy = "reminder",
     *     orderBy = "position",
     *     generate = {RelationshipFeature.FIND, RelationshipFeature.CREATE_WITH_CHILDREN})
     * @Nullable Set<ReminderStep> steps
     * }
     *
     * @return the child's ordering property, or empty for none
     */
    String orderBy() default "";

    /**
     * The join column name for this relationship.
     *
     * <p>
     * When empty (the default), auto-derived from the property
     * name (e.g., {@code company} → {@code company_id}).
     * Only meaningful for {@code @ManyToOne} and
     * {@code @OneToOne} on the owning side.
     * </p>
     *
     * @return the join column name, or empty for auto-derivation
     */
    String joinColumn() default "";

    /**
     * Whether to use a direct {@code @JoinTable} mapping for
     * {@code @ManyToMany} instead of generating an intermediate
     * entity.
     *
     * <p>
     * Defaults to {@code false} (intermediate entity is
     * generated). Set to {@code true} for simple associations
     * that need no extra attributes on the join.
     * </p>
     *
     * @return {@code true} for direct join table mapping
     */
    boolean joinTable() default false;

    /**
     * Whether the relationship can be replaced wholesale via the
     * parent entity's {@code PATCH /\{id}} endpoint.
     *
     * <p>
     * Defaults to {@code false} — the parent endpoint rejects
     * every relationship-mutation patch and the client must use
     * the dedicated sub-resource endpoints generated by
     * {@link RelationshipFeature#LINK} or
     * {@link RelationshipFeature#SUB_RESOURCE}.
     * </p>
     *
     * <p>
     * When {@code true}: the parent endpoint accepts wholesale
     * relationship replacement via JSON Patch
     * ({@code replace /tags [\{"id":"..."}]}) and JSON Merge Patch
     * ({@code \{"tags":[\{"id":"..."}]}}). The wire array contains
     * resource-identifier objects per JSON:API §To-Many semantics;
     * every id is validated for existence before the swap, and the
     * whole patch is rolled back if any id does not resolve (RFC
     * 6902 §5 atomicity). Granular add / remove operations still
     * route through the sub-resource endpoints — both surfaces
     * coexist.
     * </p>
     *
     * <p>
     * No-op for singular relationships ({@code @ManyToOne},
     * {@code @OneToOne}): the framework already supports
     * {@code replace /relationship/id <uuid>} for foreign-key swap
     * regardless of this flag.
     * </p>
     *
     * @return {@code true} to enable parent-side wholesale
     *         relationship replacement via PATCH
     */
    boolean patchable() default false;

    /**
     * Code generation features for this relationship.
     *
     * <p>
     * Each feature generates a complete hexagonal stack
     * (Repository → OutputPort → Service → InputAdapter →
     * Controller). Features that don't apply to the
     * relationship type produce a compile-time warning.
     * </p>
     *
     * {@snippet :
     * @Relationship(generate = {FIND, COUNT})
     * @Nullable Company company
     *
     * @Relationship(type = RelationshipType.MANY_TO_MANY,
     *     generate = {LINK, FIND, COUNT, EXISTS})
     * @Nullable Set<Course> courses
     * }
     *
     * @return the features to generate
     * @see    RelationshipFeature
     */
    RelationshipFeature[] generate() default {};

    /**
     * Whether the parent entity's HATEOAS-aware response advertises
     * this relationship as a {@code _links} entry.
     *
     * <p>
     * Defaults to {@code true}. When the hosting entity opts into
     * {@code @Queryable(hateoas = true)} and the relationship
     * declares any {@link RelationshipFeature} that produces a
     * reachable URL ({@link RelationshipFeature#FIND},
     * {@link RelationshipFeature#SUB_RESOURCE},
     * {@link RelationshipFeature#LINK}), the generated controller
     * adds a {@code _links.<fieldName>} entry pointing at the
     * relationship endpoint:
     * </p>
     * <ul>
     * <li>{@code @ManyToOne} / {@code @OneToOne} with
     * {@link RelationshipFeature#FIND} → href is the resolved
     * target {@code /target-collection/{targetId}} (read from the
     * parent's foreign-key column; omitted when the FK is null).</li>
     * <li>{@code @ManyToOne} / {@code @OneToOne} with
     * {@link RelationshipFeature#SUB_RESOURCE} → href is the
     * parent-scoped {@code /parents/{parentId}/<fieldName>}.</li>
     * <li>{@code @ManyToMany} / {@code @OneToMany} with
     * {@link RelationshipFeature#LINK} → href is the join
     * controller's {@code /parents/{parentId}/<fieldName>}.
     * When {@link RelationshipFeature#COUNT} is also set, an
     * additional {@code _links.<fieldName>Count} entry points at
     * the {@code .../count} endpoint.</li>
     * </ul>
     *
     * <p>
     * Set to {@code false} to suppress this relationship from the
     * advertised link surface even when the underlying endpoint
     * exists — for relationships the application doesn't want to
     * expose (security or capability filtering).
     * </p>
     *
     * <p>
     * No-op when the hosting entity does not opt into
     * {@code @Queryable(hateoas = true)} or when the relationship
     * has no reachable endpoint to advertise.
     * </p>
     *
     * @return {@code false} to suppress the relationship from the
     *         HATEOAS link surface
     */
    boolean hateoasLink() default true;
}
