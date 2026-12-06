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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPreviewRow;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveGrantLookup;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveOwnershipPreviews;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactivePreviewLookup;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.AuthenticationPrincipals;

/**
 * Finds the rows the authenticated caller may preview on a reactive stack.
 *
 * <p>
 * The reactive peer of {@code PrincipalOwnershipPreviews}: a row is previewed when a grant of the policy is in a
 * preview state for the caller and no grant of the policy opens the row in full. The grants are asked on every
 * call, and a caller who is not signed in previews nothing.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveOwnershipPreviews previews = new ReactiveOwnershipPreviewSource(() -> grants, () -> fields);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveOwnershipPreviews
 * @since  0.9.0
 */
public class ReactiveOwnershipPreviewSource implements ReactiveOwnershipPreviews {

    /** The policy argument's name. */
    private static final String POLICY = "policy";

    /** Finds the identifiers the grants open. */
    private final Supplier<@Nullable ReactiveGrantLookup> grantLookup;

    /** Reads the preview fields of those rows. */
    private final Supplier<@Nullable ReactivePreviewLookup> previewLookup;

    /**
     * Creates the previews of the authenticated caller.
     *
     * @param grants   the grant lookup, when the store provides one.
     * @param previews the preview-field lookup, when the store provides one.
     */
    public ReactiveOwnershipPreviewSource(
        final Supplier<@Nullable ReactiveGrantLookup> grants,
        final Supplier<@Nullable ReactivePreviewLookup> previews) {

        this.grantLookup = Objects.requireNonNull(grants, "grants");
        this.previewLookup = Objects.requireNonNull(previews, "previews");
    }

    @Override
    public Flow.Publisher<OwnershipPreviewRow> list(final OwnershipPolicy policy) {

        return ReactorFlow.toFlow(previews(policy, null));
    }

    @Override
    public Flow.Publisher<OwnershipPreviewRow> find(final OwnershipPolicy policy, final Object id) {

        Objects.requireNonNull(id, "id");

        return ReactorFlow.toFlow(previews(policy, id).take(1));
    }

    private Flux<OwnershipPreviewRow> previews(final OwnershipPolicy policy, final @Nullable Object only) {

        Objects.requireNonNull(policy, POLICY);

        if (policy.previewGrants().isEmpty()) {

            return Flux.empty();
        }
        return ReactiveSecurityContextHolder.getContext()
            .map(context -> AuthenticationPrincipals.toPrincipal(context.getAuthentication()))
            .filter(Optional::isPresent)
            .map(principal -> principal.get().name())
            .flatMapMany(subject -> previews(policy, subject, only));
    }

    private Flux<OwnershipPreviewRow> previews(
        final OwnershipPolicy policy, final Object subject, final @Nullable Object only) {

        final ReactiveGrantLookup grants = grantLookup.get();
        final ReactivePreviewLookup fields = previewLookup.get();

        if (grants == null || fields == null) {

            return Flux.error(new IllegalStateException("The entity declares a @ReadGrant preview but no "
                + "ReactiveGrantLookup and ReactivePreviewLookup are available: the previews cannot be resolved, "
                + "and serving the caller without them would hide rows they were granted"));
        }
        return Flux.fromIterable(policy.grants())
            .concatMap(grant -> ReactorFlow.<Object>toFlux(grants.grantedTargets(grant, subject)))
            .collectList()
            .flatMapMany(open -> Flux.fromIterable(policy.previewGrants())
                .concatMap(grant -> preview(grants, fields, grant, subject, open, only)));
    }

    private static Flux<OwnershipPreviewRow> preview(
        final ReactiveGrantLookup grants, final ReactivePreviewLookup fields, final OwnershipPolicy.ReadGrant grant,
        final Object subject, final List<Object> open, final @Nullable Object only) {

        final OwnershipPolicy.ReadGrant preview = grant.asPreview();

        return ReactorFlow.<Object>toFlux(grants.grantedTargets(preview, subject))
            .filter(id -> !open.contains(id) && (only == null || only.equals(id)))
            .distinct()
            .collectList()
            .flatMapMany(ids -> previewRows(fields, preview, new ArrayList<>(ids)));
    }

    private static Flux<OwnershipPreviewRow> previewRows(
        final ReactivePreviewLookup fields, final OwnershipPolicy.ReadGrant preview, final List<Object> ids) {

        if (ids.isEmpty()) {

            return Flux.empty();
        }
        return Flux.defer(() -> ReactorFlow.toFlux(fields.targetFields(preview, ids)));
    }
}
