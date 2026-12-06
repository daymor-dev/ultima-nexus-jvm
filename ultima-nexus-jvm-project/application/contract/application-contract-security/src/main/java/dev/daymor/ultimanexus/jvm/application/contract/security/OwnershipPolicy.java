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

/**
 * What an entity declared through {@code @OwnedBy}, resolved at build time and
 * carried to runtime by a generated contribution.
 *
 * <p>
 * The generated stack emits one of these per owned entity. Keeping the
 * declaration as data rather than as generated branches means the runtime can
 * resolve a scope for an entity it was never compiled against — which is what
 * lets one resolver serve every owned entity on both stacks.
 * </p>
 *
 * <p>
 * An entity declared through {@code @OwnedThrough} carries its parent's policy:
 * the owner, shared and published members describe the <em>parent</em>, and
 * {@link #through()} names the child's own to-one property reaching it. The
 * scope a subject gets on such a child is therefore the scope it gets on the
 * parent, which is what makes a child readable and writable exactly when its
 * parent is.
 * </p>
 *
 * {@snippet :
 *
 * OwnershipPolicy policy = OwnershipPolicy.direct("account", "account.id", List.of("ADMIN"), true, "shared");
 *
 * boolean shared = policy.sharedReadable();
 * }
 *
 * @param  ownerProperty     the entity's own property holding the owner; for
 *                           an entity owned through a parent, the parent's.
 * @param  ownerPath         the full declared path, dotted when it reaches
 *                           through a relationship.
 * @param  sharedRoles       the roles permitted to write a row with no owner.
 * @param  sharedReadable    whether a row with no owner is readable.
 * @param  publishedProperty the entity's boolean property publishing a row to
 *                           other subjects, empty when rows cannot be published.
 * @param  through           the entity's own to-one property reaching the owned
 *                           parent, empty when the entity is owned directly.
 * @param  parent            the simple name of the owned parent, empty when
 *                           the entity is owned directly.
 * @param  partyColumn       the column of the entity's second-subject property
 *                           ({@code alsoReadableBy}), empty when it has none.
 * @param  partyProperty     the name of the entity's second-subject property, which the stores addressing rows
 *                           by property (JPA, JDBC) compare against; empty when it has none or the column
 *                           names it.
 * @param  grants            the read grants other entities' rows give subjects
 *                           ({@code readableVia}), empty when the entity has
 *                           none.
 * @author                   Malcolm Rozé
 * @see                      OwnershipScope
 * @since                    0.9.0
 */
@SuppressWarnings("checkstyle:RecordComponentNumber")
public record OwnershipPolicy(
    String ownerProperty, String ownerPath, List<String> sharedRoles, boolean sharedReadable, String publishedProperty,
    String through, String parent, String partyColumn, String partyProperty, List<ReadGrant> grants) {

    /**
     * Creates a policy with neither a second subject nor read grants.
     *
     * @param ownerProperty     the owning property's name.
     * @param ownerPath         the full declared path.
     * @param sharedRoles       the roles permitted to write an unowned row.
     * @param sharedReadable    whether an unowned row is readable.
     * @param publishedProperty the entity's published-flag property.
     * @param through           the entity's own property reaching its owned parent.
     * @param parent            the owned parent's simple name.
     */
    public OwnershipPolicy(
        final String ownerProperty, final String ownerPath, final List<String> sharedRoles,
        final boolean sharedReadable, final String publishedProperty, final String through, final String parent) {

        this(ownerProperty, ownerPath, sharedRoles, sharedReadable, publishedProperty, through, parent, "", "",
            List.of());
    }

    /**
     * Canonical constructor defensively copying the shared roles.
     *
     * @param ownerProperty     the owning property's name.
     * @param ownerPath         the full declared path.
     * @param sharedRoles       the roles permitted to write an unowned row.
     * @param sharedReadable    whether an unowned row is readable.
     * @param publishedProperty the entity's published-flag property, empty when
     *                          rows cannot be published.
     * @param through           the entity's own property reaching its owned
     *                          parent, empty when owned directly.
     * @param parent            the owned parent's simple name, empty when owned
     *                          directly.
     */
    public OwnershipPolicy {

        sharedRoles = List.copyOf(sharedRoles);
        Objects.requireNonNull(publishedProperty, "publishedProperty");
        Objects.requireNonNull(through, "through");
        Objects.requireNonNull(parent, "parent");
        Objects.requireNonNull(partyColumn, "partyColumn");
        Objects.requireNonNull(partyProperty, "partyProperty");
        grants = List.copyOf(grants);
    }

    /**
     * The policy of an entity that is owned directly.
     *
     * {@snippet :
     *
     * OwnershipPolicy policy = OwnershipPolicy.direct("owner", "owner", List.of("ADMIN"), true, "");
     * }
     *
     * @param  ownerProperty     the entity's own property holding the owner.
     * @param  ownerPath         the full declared path.
     * @param  sharedRoles       the roles permitted to write an unowned row.
     * @param  sharedReadable    whether an unowned row is readable.
     * @param  publishedProperty the published-flag property, empty when rows
     *                           cannot be published.
     * @return                   the policy.
     */
    public static OwnershipPolicy direct(
        final String ownerProperty, final String ownerPath, final List<String> sharedRoles,
        final boolean sharedReadable, final String publishedProperty) {

        return new OwnershipPolicy(ownerProperty, ownerPath, sharedRoles, sharedReadable, publishedProperty, "", "");
    }

    /**
     * The policy a generated contribution declares for an entity owned through
     * a parent, before the parent's own policy is known.
     *
     * <p>
     * An {@link OwnershipRegistry} replaces it with the parent's policy, so
     * the entity cannot be declared in a way that disagrees with its parent.
     * </p>
     *
     * {@snippet :
     *
     * OwnershipPolicy declared = OwnershipPolicy.throughParent("playlist", "Playlist");
     * }
     *
     * @param  through the entity's own to-one property reaching the parent.
     * @param  parent  the parent's simple name.
     * @return         the placeholder policy.
     */
    public static OwnershipPolicy throughParent(final String through, final String parent) {

        return new OwnershipPolicy("", "", List.of(), true, "", through, parent);
    }

    /**
     * Whether the entity is owned through a parent rather than directly.
     *
     * @return {@code true} when {@link #through()} names a parent property.
     */
    public boolean derived() {

        return !through.isEmpty();
    }

    /**
     * Whether this is a placeholder still waiting for its parent's policy.
     *
     * @return {@code true} when the entity is owned through a parent whose
     *         policy has not been substituted yet.
     */
    public boolean awaitsParent() {

        return derived() && ownerPath.isEmpty();
    }

    /**
     * The parent's own declaration, as it governs the parent's rows.
     *
     * <p>
     * For an entity owned through a parent this drops the reference to the
     * parent, leaving the policy to be applied to the parent's rows themselves;
     * for an entity owned directly it is this policy.
     * </p>
     *
     * {@snippet :
     *
     * OwnershipPolicy onParentRows = childPolicy.parentView();
     * }
     *
     * @return the policy governing the parent's rows.
     */
    public OwnershipPolicy parentView() {

        return new OwnershipPolicy(ownerProperty, ownerPath, sharedRoles, sharedReadable, publishedProperty, "", "",
            partyColumn, partyProperty, grants);
    }

    /**
     * This policy's declaration carried by a child owned through it.
     *
     * @param  property   the child's own to-one property reaching this entity.
     * @param  parentName this entity's simple name.
     * @return            the policy the child is governed by.
     */
    public OwnershipPolicy reachedThrough(final String property, final String parentName) {

        return new OwnershipPolicy(ownerProperty, ownerPath, sharedRoles, sharedReadable, publishedProperty, property,
            parentName, partyColumn, partyProperty, grants);
    }

    /**
     * This policy with a second subject whose rows the owner shares.
     *
     * @param  column the column of the second-subject property.
     * @return        the policy.
     */
    public OwnershipPolicy withParty(final String column) {

        return withParty(column, "");
    }

    /**
     * This policy with a second subject whose rows the owner shares, named both by its column and its property.
     *
     * <p>
     * The relational criteria of the R2DBC adapters compare the column; the JPA and JDBC adapters address a row
     * by its mapped property, which is not derivable from the column of a relationship.
     * </p>
     *
     * @param  column   the column of the second-subject property.
     * @param  property the second-subject property's name.
     * @return          the policy.
     */
    public OwnershipPolicy withParty(final String column, final String property) {

        return new OwnershipPolicy(ownerProperty, ownerPath, sharedRoles, sharedReadable, publishedProperty, through,
            parent, column, property, grants);
    }

    /**
     * The name of the second-subject property, as the stores addressing rows by property compare it.
     *
     * @return the property, empty when the entity has no second subject.
     */
    public String partyAttribute() {

        if (!partyProperty.isEmpty()) {

            return partyProperty;
        }
        return partyColumn.replace("\"", "");
    }

    /**
     * This policy with the read grants other entities' rows give subjects.
     *
     * @param  declared the grants.
     * @return          the policy.
     */
    public OwnershipPolicy withGrants(final List<ReadGrant> declared) {

        return new OwnershipPolicy(ownerProperty, ownerPath, sharedRoles, sharedReadable, publishedProperty, through,
            parent, partyColumn, partyProperty, declared);
    }

    /**
     * Whether the entity has a second subject besides its owner.
     *
     * @return {@code true} when {@code alsoReadableBy} is declared.
     */
    public boolean hasParty() {

        return !partyColumn.isEmpty();
    }

    /**
     * Whether rows of the given entity are grants of this entity through the given reference.
     *
     * <p>
     * A write of such a row names the owned row it opens, and only the owner of that row may do so: the
     * reference is checked against the writable scope, never the read scope a grantee or a reader of a
     * published row also holds.
     * </p>
     *
     * @param  entityType  the persistence type of the entity being written.
     * @param  keyProperty the persistence property of the reference being written.
     * @return             {@code true} when a declared grant is stored in that entity through that property.
     */
    public boolean grantedBy(final String entityType, final String keyProperty) {

        return grants.stream()
            .anyMatch(grant -> grant.entityType().equals(entityType) && grant.targetProperty().equals(keyProperty));
    }

    /**
     * The grants that open a preview of the row before they open it.
     *
     * @return the grants declaring preview values, empty when the entity has no preview.
     */
    public List<ReadGrant> previewGrants() {

        return grants.stream().filter(ReadGrant::previews).toList();
    }

    /**
     * Whether other entities' rows can grant a subject read access to this one.
     *
     * @return {@code true} when at least one read grant is declared.
     */
    public boolean hasGrants() {

        return !grants.isEmpty();
    }

    /**
     * Whether the entity lets an owner publish a row to other subjects.
     *
     * @return {@code true} when a published-flag property is declared.
     */
    public boolean publishable() {

        return !publishedProperty.isEmpty();
    }

    /**
     * Whether the named role may write a row with no owner.
     *
     * @param  roles the subject's granted roles.
     * @return       {@code true} when any granted role may write a shared row.
     */
    public boolean permitsSharedWrite(final Iterable<String> roles) {

        for (final String role: roles) {

            if (sharedRoles.contains(role)) {

                return true;
            }
        }
        return false;
    }

    /**
     * The scope an authenticated subject gets on an entity declaring this
     * policy.
     *
     * <p>
     * The one place the declaration turns into a scope, so the blocking and the
     * reactive resolver cannot disagree: the subject's own rows, the shared rows
     * when the policy admits them (writable when one of the subject's roles may
     * write them), and the rows other subjects published when the policy lets
     * an owner publish. Published rows are read-only whatever the roles.
     * </p>
     *
     * {@snippet :
     *
     * OwnershipScope scope = policy.scopeFor("alice", List.of("LISTENER"));
     * }
     *
     * @param  owner the owner value the subject matches.
     * @param  roles the subject's granted roles.
     * @return       the scope.
     */
    public OwnershipScope scopeFor(final String owner, final Iterable<String> roles) {

        OwnershipScope scope = ownScope(owner, roles);

        if (publishable()) {

            scope = scope.withPublished();
        }

        if (hasParty()) {

            scope = scope.withParty();
        }

        return scope;
    }

    /**
     * The scope a request with no authenticated subject gets: the shared rows
     * when the policy admits them and nothing otherwise, never an unrestricted
     * scope and never the rows owners published.
     *
     * {@snippet :
     *
     * OwnershipScope scope = policy.anonymousScope();
     * }
     *
     * @return the scope.
     */
    public OwnershipScope anonymousScope() {

        if (sharedReadable) {

            return OwnershipScope.sharedOnly();
        }

        return OwnershipScope.closed();
    }

    private OwnershipScope ownScope(final String owner, final Iterable<String> roles) {

        if (!sharedReadable) {

            return OwnershipScope.ownedOnly(owner);
        }

        if (permitsSharedWrite(roles)) {

            return OwnershipScope.ownedAndSharedWritable(owner);
        }

        return OwnershipScope.ownedAndShared(owner);
    }

    /**
     * A read grant: rows of another entity naming a subject make the row they
     * point at readable by that subject.
     *
     * <p>
     * Carried as data, like the rest of the policy, so the runtime can resolve
     * the granted rows of an entity it was never compiled against. The grant
     * entity is named by its persistence type and the three properties by name,
     * which the persistence layer's own mapping turns into table and columns.
     * </p>
     *
     * {@snippet :
     *
     * OwnershipPolicy.ReadGrant grant = new OwnershipPolicy.ReadGrant("com.acme.persistence.PlaylistShareEntity",
     *     "playlist", "invitee", "status", List.of("ACCEPTED"));
     * }
     *
     * @param  entityType      the fully qualified name of the grant entity's persistence type.
     * @param  targetProperty  the grant entity's property pointing at the owned row.
     * @param  subjectProperty the grant entity's property naming the subject.
     * @param  whenProperty    the grant entity's property a grant is conditional on, empty when unconditional.
     * @param  whenValues      the values of {@code whenProperty} under which the grant holds.
     * @param  issuerProperty  the grant entity's own owner property, which says who issued a grant row; empty
     *                         when the issuer is not verified.
     * @param  targetType      the fully qualified name of the owned entity's persistence type.
     * @param  targetOwner     the owned entity's owner property. A grant counts only when its issuer is the
     *                         owner of the row it points at.
     * @param  previewValues   the values of {@code whenProperty} under which the subject reads only the preview of
     *                         the row, empty when the grant has no preview.
     * @param  previewFields   the owned entity's persistence properties (columns on jOOQ) a preview exposes, in the
     *                         order of the generated preview record.
     * @author                 Malcolm Rozé
     * @since                  0.9.0
     */
    @SuppressWarnings("checkstyle:RecordComponentNumber")
    public record ReadGrant(
        String entityType, String targetProperty, String subjectProperty, String whenProperty, List<String> whenValues,
        String issuerProperty, String targetType, String targetOwner, List<String> previewValues,
        List<String> previewFields) {

        /**
         * Creates a grant whose issuer is not verified.
         *
         * @param entityType      the grant entity's persistence type.
         * @param targetProperty  the property pointing at the owned row.
         * @param subjectProperty the property naming the subject.
         * @param whenProperty    the condition property, empty when unconditional.
         * @param whenValues      the values under which the grant holds.
         */
        public ReadGrant(
            final String entityType, final String targetProperty, final String subjectProperty,
            final String whenProperty, final List<String> whenValues) {

            this(entityType, targetProperty, subjectProperty, whenProperty, whenValues, "", "", "", List.of(),
                List.of());
        }

        /**
         * Canonical constructor validating the grant and copying the values.
         *
         * @param entityType      the grant entity's persistence type.
         * @param targetProperty  the property pointing at the owned row.
         * @param subjectProperty the property naming the subject.
         * @param whenProperty    the condition property, empty when unconditional.
         * @param whenValues      the values under which the grant holds.
         * @param issuerProperty  the grant entity's owner property.
         * @param targetType      the owned entity's persistence type.
         * @param targetOwner     the owned entity's owner property.
         * @param previewValues   the values under which only the preview is readable.
         * @param previewFields   the properties a preview exposes.
         */
        public ReadGrant {

            Objects.requireNonNull(entityType, "entityType");
            Objects.requireNonNull(targetProperty, "targetProperty");
            Objects.requireNonNull(subjectProperty, "subjectProperty");
            Objects.requireNonNull(whenProperty, "whenProperty");
            Objects.requireNonNull(issuerProperty, "issuerProperty");
            Objects.requireNonNull(targetType, "targetType");
            Objects.requireNonNull(targetOwner, "targetOwner");
            whenValues = List.copyOf(whenValues);
            previewValues = List.copyOf(previewValues);
            previewFields = List.copyOf(previewFields);
        }

        /**
         * Whether the grant opens a preview of the row before it opens the row.
         *
         * @return {@code true} when preview values are declared.
         */
        public boolean previews() {

            return !previewValues.isEmpty();
        }

        /**
         * This grant as it holds while the grant row is in a preview state: the same grant entity, subject and
         * issuer checks, with the preview values as the states that open it.
         *
         * @return the grant that finds the rows a subject may preview.
         */
        public ReadGrant asPreview() {

            return new ReadGrant(entityType, targetProperty, subjectProperty, whenProperty, previewValues,
                issuerProperty, targetType, targetOwner, List.of(), previewFields);
        }

        /**
         * Whether a grant row counts only when its issuer owns the row it points at.
         *
         * @return {@code true} when the issuer and the owned entity's owner are declared.
         */
        public boolean verifiesIssuer() {

            return !issuerProperty.isEmpty() && !targetType.isEmpty() && !targetOwner.isEmpty();
        }

        /**
         * Whether the grant holds only under a status condition.
         *
         * @return {@code true} when {@link #whenProperty()} is declared.
         */
        public boolean conditional() {

            return !whenProperty.isEmpty();
        }
    }
}
