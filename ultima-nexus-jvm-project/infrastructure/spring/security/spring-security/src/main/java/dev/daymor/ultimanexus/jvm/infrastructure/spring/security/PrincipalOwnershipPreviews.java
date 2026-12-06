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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.security;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipGrantLookup;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPreviewRow;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPreviews;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

/**
 * Finds the rows the authenticated caller may preview, from the grant rows the stores hold.
 *
 * <p>
 * A row is previewed when a grant of the policy is in one of its preview states for the caller and no grant of the
 * policy opens the row in full: once the grant is open the row is read through its ordinary endpoints and leaves
 * the preview. The grants are asked on every call, so moving a grant out of its preview state, or deleting it,
 * ends the preview on the next request. A caller who is not signed in previews nothing.
 * </p>
 *
 * {@snippet :
 *
 * OwnershipPreviews previews = new PrincipalOwnershipPreviews(accessor, () -> lookups);
 *
 * List<OwnershipPreviewRow> inbox = previews.list(policy);
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipPreviews
 * @since  0.9.0
 */
public class PrincipalOwnershipPreviews implements OwnershipPreviews {

    /** Names the caller. */
    private final SecurityContextAccessor accessor;

    /** The lookups reading the grant rows of each store. */
    private final Supplier<List<OwnershipGrantLookup>> grantLookups;

    /**
     * Creates the previews of the authenticated caller.
     *
     * @param accessor the accessor naming the caller.
     * @param lookups  the grant lookups, asked on every call.
     */
    public PrincipalOwnershipPreviews(
        final SecurityContextAccessor accessor, final Supplier<List<OwnershipGrantLookup>> lookups) {

        this.accessor = Objects.requireNonNull(accessor, "accessor");
        this.grantLookups = Objects.requireNonNull(lookups, "lookups");
    }

    @Override
    public List<OwnershipPreviewRow> list(final OwnershipPolicy policy) {

        return previews(policy, null);
    }

    @Override
    public Optional<OwnershipPreviewRow> find(final OwnershipPolicy policy, final Object id) {

        Objects.requireNonNull(id, "id");

        return previews(policy, id).stream().findFirst();
    }

    private List<OwnershipPreviewRow> previews(final OwnershipPolicy policy, final @Nullable Object only) {

        Objects.requireNonNull(policy, "policy");
        final Optional<Principal> principal = accessor.currentPrincipal();

        if (principal.isEmpty() || policy.previewGrants().isEmpty()) {

            return List.of();
        }
        final Object subject = principal.get().name();
        final List<OwnershipGrantLookup> lookups = grantLookups.get();
        final Set<Object> open = new LinkedHashSet<>();

        for (final OwnershipPolicy.ReadGrant grant: policy.grants()) {

            open.addAll(PrincipalOwnershipResolver.lookupFor(lookups, grant).grantedTargets(grant, subject));
        }
        final List<OwnershipPreviewRow> rows = new ArrayList<>();
        final Set<Object> seen = new LinkedHashSet<>();

        for (final OwnershipPolicy.ReadGrant grant: policy.previewGrants()) {

            rows.addAll(preview(PrincipalOwnershipResolver.lookupFor(lookups, grant), grant.asPreview(), subject,
                id -> !open.contains(id) && (only == null || only.equals(id)) && seen.add(id)));
        }
        return rows;
    }

    private static List<OwnershipPreviewRow> preview(
        final OwnershipGrantLookup lookup, final OwnershipPolicy.ReadGrant preview, final Object subject,
        final Predicate<Object> wanted) {

        final List<Object> ids = lookup.grantedTargets(preview, subject).stream().filter(wanted).toList();

        return lookup.targetFields(preview, ids);
    }
}
