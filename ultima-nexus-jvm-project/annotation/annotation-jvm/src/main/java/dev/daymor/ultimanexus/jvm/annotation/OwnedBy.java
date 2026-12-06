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
 * Restricts every generated read and write to the rows the authenticated
 * subject owns.
 *
 * <p>
 * {@link Secured} expresses <em>which role</em> may reach an endpoint; it has
 * no way to express <em>whose row</em>. An entity holding per-person data and
 * carrying only {@code @Secured(readRoles = "USER", writeRoles = "USER")} is
 * therefore readable and deletable by every other user with that role — the
 * role matches, and no predicate narrows the rows. {@code @OwnedBy} is the
 * missing peer: it names the property holding the owner, and the generated
 * stack adds that property as a conjunct of every filtered query and of every
 * lookup by id, on both the blocking and the reactive stack.
 * </p>
 *
 * <p>
 * The predicate is a conjunct of the whole request rather than another filter
 * directive. A caller-supplied filter may combine its own criteria with
 * {@code OR}, and an owner check appended to that expression would widen the
 * result instead of narrowing it.
 * </p>
 *
 * <p>
 * A {@code null} owner means the row is shared: it is readable by everyone the
 * role matrix admits, and writable only by a subject holding one of
 * {@link #sharedRoles()}. That is what lets one table hold both a
 * curated common set and each subject's own rows — without it, an application
 * needs two tables for what is one concept.
 * </p>
 *
 * <p>
 * An owner can also let other subjects read a row without giving them the
 * right to change it. Naming a boolean property in {@link #publishedProperty()}
 * makes every row whose flag is {@code true} readable by every authenticated
 * subject the role matrix admits, while update, patch and delete stay with the
 * owner. The flag is an ordinary property, so the owner flips it through the
 * same generated update as any other field, and nobody else can.
 * </p>
 *
 * <p>
 * Two more members open a row to a <em>named</em> subject rather than to
 * everybody. {@link #readableVia()} lets rows of another entity — a share, an
 * invitation — grant a subject read access to the row they point at, and
 * {@link #alsoReadableBy()} makes a second subject property of the row itself
 * (the invitee of an invitation) read it and drive its lifecycle transitions.
 * Both are read-side only: update, patch and delete stay with the owner.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Secured(readRoles = "LISTENER", writeRoles = "LISTENER")
 * @OwnedBy(value = "account", sharedRoles = "ADMIN")
 * public record Tag(@Nullable UUID id, String name, @Nullable Account account) {}
 *
 * @GenerateStack
 * @Secured(readRoles = "LISTENER", writeRoles = "LISTENER")
 * @OwnedBy(value = "owner", sharedReadable = false, publishedProperty = "shared")
 * public record Playlist(@Nullable UUID id, String name, String owner, boolean shared) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Secured
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface OwnedBy {

    /**
     * The property holding the row's owner.
     *
     * <p>
     * Either a to-one relationship to the account entity ({@code "account"}),
     * in which case the generated predicate compares the related row's
     * identifier, or a scalar holding the subject's name directly
     * ({@code "ownerName"}). A dotted path reaches through one relationship
     * ({@code "account.id"}) when the owner is not the related row's
     * identifier.
     * </p>
     *
     * @return the owner property path
     */
    String value();

    /**
     * The roles that may write a row no subject owns.
     *
     * <p>
     * A row whose owner is {@code null} is shared. Restricting who may create,
     * change and remove one is the whole difference between a curated common
     * set and a free-for-all: without this, any subject the write matrix
     * admits could edit everybody's rows by leaving the owner unset. When
     * empty (the default), no subject may write a shared row through the
     * generated endpoints, and shared rows are seeded by a migration or an
     * administrative path of the application's own.
     * </p>
     *
     * @return the roles permitted to write an unowned row
     */
    String[] sharedRoles() default {};

    /**
     * Whether a subject may read rows no subject owns.
     *
     * <p>
     * Defaults to {@code true}, which is what a shared set is for. Setting it
     * to {@code false} makes the owner mandatory for reads too, so a row with
     * no owner is invisible to everyone — useful when an unowned row is a
     * defect rather than a shared one.
     * </p>
     *
     * @return whether unowned rows are readable
     */
    boolean sharedReadable() default true;

    /**
     * The boolean property that publishes a row to other subjects.
     *
     * <p>
     * A row whose property is {@code true} is readable — listed, counted,
     * fetched by id and reached through links — by every authenticated subject
     * the role matrix admits, in addition to its owner. Publishing grants
     * <em>read access only</em>: update, patch and delete address the owner's
     * own rows, so a subject who can see a published row still gets "not
     * found" when they try to change or remove it. An anonymous request never
     * reaches a published row; it is a visibility between subjects, not
     * publication to the open web.
     * </p>
     *
     * <p>
     * Must name a {@code boolean} or {@code Boolean} property declared on the
     * entity itself. Persisted as a column of the entity's own table, so it
     * works on every store the ownership predicate itself works on. When empty
     * (the default), rows are never published and only the owner, plus the
     * shared rows {@link #sharedReadable()} admits, can read them.
     * </p>
     *
     * @return the published-flag property, empty when rows cannot be published
     */
    String publishedProperty() default "";

    /**
     * The grants that make a row readable by a subject named in another
     * entity's rows.
     *
     * <p>
     * Each {@link ReadGrant} names the grant entity, the property pointing at
     * this row, the property holding the subject and, optionally, the status
     * under which the grant holds. A row is then readable — listed, counted,
     * fetched by id, reached through links and by the rows owned through it —
     * by its owner, by every subject it is published to, and by every subject a
     * grant row names. Update, patch and delete stay with the owner, and
     * deleting a grant row, or moving it out of its status, removes the access
     * on the next request.
     * </p>
     *
     * @return the read grants, none by default
     */
    ReadGrant[] readableVia() default {};

    /**
     * A second subject property of the row, whose subject may read the row and
     * drive its lifecycle transitions.
     *
     * <p>
     * For an entity two parties share: a playlist invitation has an inviter
     * (the {@link #value() owner}) and an invitee. The invitee lists and reads
     * the invitations addressed to them, and may run the transitions declared
     * for them ({@link Transition#by()}), while creating, updating, patching and
     * deleting the row stay with the owner. The property must be a scalar or a
     * to-one relationship of the same kind as the owner property and is
     * persisted as a column of the entity's own table.
     * </p>
     *
     * @return the second-subject property, empty when the row has one party
     */
    String alsoReadableBy() default "";
}
