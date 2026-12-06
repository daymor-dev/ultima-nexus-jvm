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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * The rows the current subject may reach on an entity declaring
 * {@code @OwnedBy}.
 *
 * <p>
 * Resolved once per request and handed to whichever query seam the active
 * stack uses, so the blocking and the reactive stack narrow rows by the same
 * decision rather than each deriving one. The scope carries the owner the
 * subject matches and whether rows with no owner are included, which is the
 * pair every generated query needs and the only pair it needs.
 * </p>
 *
 * <p>
 * An absent owner with {@link #includesShared()} {@code false} is the closed
 * scope: it matches nothing. That is the correct resolution for an anonymous
 * request on an owned entity — returning every row because no subject was
 * bound is the failure this whole capability exists to prevent.
 * </p>
 *
 * {@snippet :
 * OwnershipScope scope = ownershipResolver.resolve(policy);
 *
 * if (scope.matchesNothing()) {
 *
 *     return Page.empty();
 * }
 * }
 *
 * @param  owner             the owner the subject matches, or {@code null} when
 *                           none is bound.
 * @param  includesShared    whether rows with no owner are in scope.
 * @param  mayWriteShared    whether the subject may write a row with no owner.
 * @param  includesPublished whether rows other subjects published are in
 *                           scope for reading.
 * @param  includesParty     whether rows naming the subject in the entity's
 *                           second-subject property ({@code alsoReadableBy})
 *                           are in scope.
 * @param  excludesOwner     whether the rows owned by the subject are left out,
 *                           which narrows a transition to the second subject.
 * @param  grantedIds        the identifiers of the rows other subjects granted
 *                           the subject read access to, resolved per request.
 * @author                   Malcolm Rozé
 * @see                      SecurityContextAccessor
 * @since                    0.9.0
 */
public record OwnershipScope(
    @Nullable Object owner, boolean includesShared, boolean mayWriteShared, boolean includesPublished,
    boolean includesParty, boolean excludesOwner, List<Object> grantedIds) {

    /** The owner argument's name, for the null check the three owning factories share. */
    private static final String OWNER_ARG = "owner";

    /** Matches nothing at all, for an anonymous request on an owned entity. */
    private static final OwnershipScope CLOSED = new OwnershipScope(null, false, false, false);

    /**
     * Canonical constructor defensively copying the granted identifiers.
     *
     * @param owner             the owner the subject matches.
     * @param includesShared    whether unowned rows are in scope.
     * @param mayWriteShared    whether unowned rows are writable.
     * @param includesPublished whether published rows are in scope.
     * @param includesParty     whether second-subject rows are in scope.
     * @param excludesOwner     whether the subject's own rows are left out.
     * @param grantedIds        the identifiers of the rows granted to the subject.
     */
    public OwnershipScope {

        grantedIds = List.copyOf(grantedIds);
    }

    /**
     * Creates a scope with neither a second-subject condition nor granted rows.
     *
     * @param owner             the owner the subject matches.
     * @param includesShared    whether unowned rows are in scope.
     * @param mayWriteShared    whether unowned rows are writable.
     * @param includesPublished whether published rows are in scope.
     */
    public OwnershipScope(
        final @Nullable Object owner, final boolean includesShared, final boolean mayWriteShared,
        final boolean includesPublished) {

        this(owner, includesShared, mayWriteShared, includesPublished, false, false, List.of());
    }

    /**
     * Returns the scope matching no row at all.
     *
     * @return the closed scope.
     */
    public static OwnershipScope closed() {

        return CLOSED;
    }

    /**
     * Returns the scope holding only the rows the subject owns.
     *
     * <p>
     * Shared rows are excluded, which is what an entity declaring
     * {@code sharedReadable = false} means: there a row with no owner is a
     * defect rather than a common one.
     * </p>
     *
     * @param  owner the owner value the subject matches.
     * @return       the scope.
     */
    public static OwnershipScope ownedOnly(final Object owner) {

        Objects.requireNonNull(owner, OWNER_ARG);

        return new OwnershipScope(owner, false, false, false);
    }

    /**
     * Returns the scope holding the subject's own rows and the shared ones,
     * with the shared ones read-only.
     *
     * @param  owner the owner value the subject matches.
     * @return       the scope.
     */
    public static OwnershipScope ownedAndShared(final Object owner) {

        Objects.requireNonNull(owner, OWNER_ARG);

        return new OwnershipScope(owner, true, false, false);
    }

    /**
     * Returns the scope holding the subject's own rows and the shared ones,
     * with the shared ones writable too.
     *
     * <p>
     * The administrator's scope on an entity holding both a curated common set
     * and each subject's own rows: they curate the shared set and keep their
     * own rows, without reaching anybody else's.
     * </p>
     *
     * @param  owner the owner value the subject matches.
     * @return       the scope.
     */
    public static OwnershipScope ownedAndSharedWritable(final Object owner) {

        Objects.requireNonNull(owner, OWNER_ARG);

        return new OwnershipScope(owner, true, true, false);
    }

    /**
     * Returns the read-only scope holding just the shared rows, for a subject
     * that owns none.
     *
     * @return the scope.
     */
    public static OwnershipScope sharedOnly() {

        return new OwnershipScope(null, true, false, false);
    }

    /**
     * Returns the scope holding just the shared rows, writable.
     *
     * @return the scope.
     */
    public static OwnershipScope sharedOnlyWritable() {

        return new OwnershipScope(null, true, true, false);
    }

    /**
     * Returns this scope additionally reading the rows other subjects
     * published.
     *
     * <p>
     * Publishing is read-only access: {@link #writable()} drops it again, so
     * an update, patch or delete never reaches a row merely because its owner
     * published it.
     * </p>
     *
     * {@snippet :
     *
     * OwnershipScope scope = OwnershipScope.ownedOnly("alice").withPublished();
     * }
     *
     * @return the scope reading published rows too.
     */
    public OwnershipScope withPublished() {

        return new OwnershipScope(owner, includesShared, mayWriteShared, true, includesParty, excludesOwner,
            grantedIds);
    }

    /**
     * Returns the owner the subject matches.
     *
     * @return the owner, or {@link Optional#empty()} when none is bound.
     */
    public Optional<Object> boundOwner() {

        return Optional.ofNullable(owner);
    }

    /**
     * Whether the scope admits no row at all, so a query need not run.
     *
     * @return {@code true} when neither an owner, the shared rows nor the
     *         published rows are in scope.
     */
    public boolean matchesNothing() {

        return owner == null && !includesShared && !includesPublished && !includesParty && grantedIds.isEmpty();
    }

    /**
     * Whether the subject may store a row carrying that owner.
     *
     * <p>
     * The write-side peer of the read narrowing, and it has to be asked separately.
     * Narrowing a read keeps a caller from <em>seeing</em> another subject's rows; it
     * says nothing about whether they may <em>create</em> one. Without this check a
     * caller could name somebody else as the owner and plant a row in a scope they
     * cannot read — invisible to them and unexplained to the owner — or omit the
     * owner entirely and publish to everyone the shared rows reach.
     * </p>
     *
     * <p>
     * An absent owner is a shared row, which only {@link #mayWriteShared()} permits.
     * A present one must be the subject's own: matching it against
     * {@link #boundOwner()} is what makes "store this as mine" the only writable
     * value, rather than trusting whatever the body carried.
     * </p>
     *
     * {@snippet :
     *
     * if (!scope.permitsWrite(model.owner())) {
     *
     *     throw new RowOwnershipViolationException("Playlist");
     * }
     * }
     *
     * @param  candidate the owner the row would carry, {@code null} for a shared row.
     * @return           {@code true} when the write is permitted.
     */
    public boolean permitsWrite(final @Nullable Object candidate) {

        if (candidate == null) {

            return mayWriteShared;
        }

        return candidate.equals(owner);
    }

    /**
     * The owner a row the subject writes carries.
     *
     * <p>
     * A row that names an owner keeps it, and {@link #permitsWrite(Object)} then
     * decides whether the subject may store it. A row that names none is the
     * subject's own unless they may write shared rows: for them an absent owner
     * plausibly means "shared", for everybody else it can only mean "mine".
     * </p>
     *
     * {@snippet :
     *
     * Object owner = scope.ownerFor(model.owner());
     *
     * if (!scope.permitsWrite(owner)) {
     *
     *     throw new RowOwnershipViolationException("Playlist");
     * }
     * }
     *
     * @param  requested the owner the row names, {@code null} when it names none.
     * @return           the owner to store, {@code null} for a shared row.
     */
    public @Nullable Object ownerFor(final @Nullable Object requested) {

        if (requested != null || mayWriteShared) {

            return requested;
        }

        return owner;
    }

    /**
     * The rows the subject may change: their own, and the shared rows only when
     * they may write those. Rows another subject published are never among them.
     *
     * <p>
     * Reading a shared row and changing it are different permissions, so an
     * update, patch or delete narrows with this rather than with the read scope.
     * Narrowed by the read scope, a subject who may only read the shared set
     * would be able to rewrite or remove it for everybody.
     * </p>
     *
     * {@snippet :
     *
     * outputPort.deleteById(scope.writable(), id);
     * }
     *
     * @return this scope without the published rows, and without the shared
     *         rows when they are read-only to the subject.
     */
    public OwnershipScope writable() {

        if (!includesPublished && !includesParty && grantedIds.isEmpty() && (!includesShared || mayWriteShared)) {

            return this;
        }

        return new OwnershipScope(owner, includesShared && mayWriteShared, mayWriteShared, false);
    }

    /**
     * The rows a lifecycle transition may move: the subject's own, and the rows
     * naming the subject in the second-subject property.
     *
     * <p>
     * A transition is the one write the second subject of a two-party entity
     * may make: the invitee of a share accepts or declines it, while updating,
     * patching and deleting it stay with the owner. Granted and published rows
     * are read-only and never among them.
     * </p>
     *
     * {@snippet :
     *
     * outputPort.updateByIdIf(scope.transitionable(), id, expected, model);
     * }
     *
     * @return the writable rows plus the second-subject rows when this scope
     *         reads them.
     */
    public OwnershipScope transitionable() {

        final OwnershipScope own = writable();

        if (!includesParty) {

            return own;
        }

        return new OwnershipScope(owner, own.includesShared, own.mayWriteShared, false, true, false, List.of());
    }

    /**
     * Only the rows naming the subject in the second-subject property, for a
     * transition reserved to that subject.
     *
     * <p>
     * The owner's own rows are left out, so the owner of a share gets "not
     * found" when they try to accept their own invitation.
     * </p>
     *
     * @return the scope matching the second subject's rows only.
     */
    public OwnershipScope partyOnly() {

        if (!includesParty) {

            return closed();
        }

        return new OwnershipScope(owner, false, false, false, true, true, List.of());
    }

    /**
     * The rows only the owner reaches, for a transition reserved to the owner.
     *
     * @return the writable scope without the second subject.
     */
    public OwnershipScope ownerOnly() {

        return writable();
    }

    /**
     * This scope plus the rows naming the subject in the second-subject
     * property.
     *
     * @return the scope reading second-subject rows.
     */
    public OwnershipScope withParty() {

        return new OwnershipScope(owner, includesShared, mayWriteShared, includesPublished, true, excludesOwner,
            grantedIds);
    }

    /**
     * This scope plus the rows other subjects granted the subject read access
     * to.
     *
     * @param  granted the identifiers of the granted rows.
     * @return         the scope reading them.
     */
    public OwnershipScope withGranted(final List<Object> granted) {

        return new OwnershipScope(owner, includesShared, mayWriteShared, includesPublished, includesParty,
            excludesOwner, granted);
    }

    /**
     * The owner values this scope matches, for a query rendering them as an
     * {@code IN} list.
     *
     * @return the owner as a single-element list, or an empty list when none
     *         is bound.
     */
    public List<Object> owners() {

        if (owner == null) {

            return List.of();
        }

        return List.of(owner);
    }
}
