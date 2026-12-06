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
 * Lets rows of another entity make an owned row readable by the subject they
 * name.
 *
 * <p>
 * {@link OwnedBy#readableVia()} takes one of these per kind of grant. A grant
 * row says "this subject may read that row": it points at the owned row
 * ({@link #targetProperty()}), names the subject ({@link #subjectProperty()})
 * and, when the grant is only valid in some states, the status it holds in
 * ({@link #whenProperty()} and {@link #whenValues()}). The generated predicate
 * of the owned entity then reads
 * {@code owner = :me OR published OR id IN (rows granted to :me)}, for the list,
 * the count, the lookup by id, the relationship reads, the aggregates and the
 * rows of entities {@link OwnedThrough owned through it}.
 * </p>
 *
 * <p>
 * A grant is read-only. Update, patch and delete keep addressing the owner's
 * rows, so a subject who reads a row through a grant gets "not found" when they
 * try to change it. The grant is looked up on every request: deleting the grant
 * row, or moving it out of {@link #whenValues()}, removes access on the next
 * call.
 * </p>
 *
 * <p>
 * The processor refuses, with an error naming the declaration, a grant entity
 * that is not a type of the compilation, a property that does not exist on it,
 * a target property that is not a to-one relationship to the owned entity, and a
 * status property that is not an enum or a string. Read grants are generated
 * for the relational stores (R2DBC, JPA, Spring Data JDBC and jOOQ); the grant
 * entity must be persisted with the same store as the owned entity.
 * </p>
 *
 * <p>
 * A grant can also open a <em>preview</em> before it opens the row: while the grant row is in one of the
 * {@link #previewValues()} states (a pending invitation, say), the subject reads the
 * {@link #previewFields()} of the row and nothing else, through a separate generated surface
 * ({@code GET /{path}/previews} and {@code GET /{path}/{id}/preview}, answering a generated
 * {@code {Entity}Preview} record). The row itself stays closed on every other endpoint, so no filter, sort,
 * aggregate or relationship can reach a field outside the preview; once the grant row moves into
 * {@link #whenValues()} the subject reads the whole row and the row leaves the preview list.
 * </p>
 *
 * {@snippet :
 * @OwnedBy(
 *     value = "owner",
 *     readableVia = @ReadGrant(
 *         entity = PlaylistShare.class,
 *         targetProperty = "playlist",
 *         subjectProperty = "invitee",
 *         whenProperty = "status",
 *         whenValues = "ACCEPTED",
 *         previewValues = "PENDING",
 *         previewFields = "name"))
 * public record Playlist(@Nullable UUID id, String name, String owner) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnedBy#readableVia()
 * @since  0.9.0
 */
@Target({})
@Retention(RetentionPolicy.CLASS)
public @interface ReadGrant {

    /**
     * The entity whose rows are the grants.
     *
     * @return the grant entity
     */
    Class<?> entity();

    /**
     * The grant entity's to-one relationship to the owned entity.
     *
     * @return the property pointing at the owned row
     */
    String targetProperty();

    /**
     * The grant entity's property naming the subject that may read.
     *
     * <p>
     * Holds the same kind of value as the owned entity's owner property: the
     * authenticated subject's name.
     * </p>
     *
     * @return the property holding the subject
     */
    String subjectProperty();

    /**
     * The grant entity's property the grant is conditional on, such as a share's
     * status.
     *
     * @return the condition property, empty when every grant row opens the row
     */
    String whenProperty() default "";

    /**
     * The values of {@link #whenProperty()} under which the grant holds.
     *
     * <p>
     * Enum constant names or strings. Required when {@link #whenProperty()} is
     * set.
     * </p>
     *
     * @return the values opening the row
     */
    String[] whenValues() default {};

    /**
     * The values of {@link #whenProperty()} under which the subject reads only the {@link #previewFields()} of the
     * row, before the grant opens it.
     *
     * <p>
     * Enum constant names or strings, disjoint from {@link #whenValues()}. Requires {@link #whenProperty()} and
     * {@link #previewFields()}.
     * </p>
     *
     * @return the values opening the preview, empty when the grant has no preview
     */
    String[] previewValues() default {};

    /**
     * The properties of the owned entity a subject holding only the preview reads.
     *
     * <p>
     * Scalar properties of the owned entity, declared once per entity: every grant of an entity that declares a
     * preview names the same fields. The identifier is always part of the preview.
     * </p>
     *
     * @return the previewed properties, empty when the grant has no preview
     */
    String[] previewFields() default {};
}
