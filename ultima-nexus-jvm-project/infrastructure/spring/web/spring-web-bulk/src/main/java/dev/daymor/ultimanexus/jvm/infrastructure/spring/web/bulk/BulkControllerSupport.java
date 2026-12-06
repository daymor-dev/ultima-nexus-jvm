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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResponseBody;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.FilteredWriteBounds;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;

/**
 * Shared collaborators every bulk and filtered-write controller
 * needs: the resolved {@link BulkProperties}, the
 * {@link BulkPreferHeaderParser} that turns the inbound
 * {@code Prefer:} header and bulk query parameters into a
 * {@link BulkPreferences}, and the {@link BulkSafetyValidator}
 * that enforces the request-level safety guards.
 *
 * <p>
 * Mixed into every {@code MvcControllerSaveAll} /
 * {@code MvcControllerUpdateAll} / {@code MvcControllerPatchAll}
 * / {@code MvcControllerDeleteAllById} (Camp A, the
 * {@code /bulk} sub-path) and every {@code MvcControllerUpdateFiltered}
 * / {@code MvcControllerPatchFiltered} /
 * {@code MvcControllerDeleteFiltered} (Camp B, the collection-path
 * filtered-write surface) so all seven controllers share a uniform
 * set of accessors and a common
 * {@link #resolveRequest(BulkOperation, List, BulkQueryParams)}
 * step that parses the preferences, runs the
 * {@code ?limit}-requires-{@code ?order} guard, narrows the
 * configured affected-row cap by {@code Prefer: max-affected=N},
 * and applies the unfiltered-write guard. The generated
 * {@code @RestController} supplies one implementation of each
 * accessor.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface BulkControllerSupport {

    /**
     * Returns the resolved bulk runtime configuration — the
     * application defaults plus any environment overrides.
     *
     * @return The configuration (never {@code null}).
     */
    BulkProperties getBulkProperties();

    /**
     * Returns the parser that turns the inbound {@code Prefer:}
     * header values and bulk query parameters into a
     * {@link BulkPreferences}.
     *
     * @return The parser (never {@code null}).
     */
    BulkPreferHeaderParser getBulkPreferHeaderParser();

    /**
     * Returns the validator that enforces the request-level safety
     * guards (unfiltered-write, idempotency-key, ordered-bound).
     *
     * @return The validator (never {@code null}).
     */
    BulkSafetyValidator getBulkSafetyValidator();

    /**
     * Returns the encoder that turns a {@code BulkResult} into the
     * {@code ResponseEntity} the controller returns — resolving the
     * HTTP status and shaping the body to the requested
     * {@code Prefer: return=…} representation.
     *
     * @return The encoder (never {@code null}).
     */
    BulkResponseEncoder getBulkResponseEncoder();

    /**
     * Resolves the per-request {@link BulkLimits} and
     * {@link BulkPreferences} for a body-driven bulk operation —
     * the {@code /bulk} sub-path verbs that carry no filter
     * predicate. Equivalent to
     * {@link #resolveRequest(BulkOperation, List, BulkQueryParams, FilterRequest)}
     * with a {@code null} filter.
     *
     * @param  operation     The bulk operation being attempted.
     * @param  preferHeaders The raw {@code Prefer:} header values,
     *                       or {@code null} when absent.
     * @param  queryParams   The raw bulk query-parameter values.
     * @return               The effective limits paired with the
     *                       parsed preferences.
     */
    default BulkRequestContext resolveRequest(
        final BulkOperation operation, @Nullable final List<String> preferHeaders, final BulkQueryParams queryParams) {

        return resolveRequest(operation, preferHeaders, queryParams, null);
    }

    /**
     * Resolves the per-request {@link BulkLimits} and
     * {@link BulkPreferences} for the given operation: parses the
     * inbound {@code Prefer:} header values and bulk query
     * parameters, runs the {@code ?limit}-requires-{@code ?order}
     * guard, narrows the configured affected-row cap by
     * {@code Prefer: max-affected=N} when present, and runs the
     * unfiltered-write guard against the resolved policy — skipped
     * when {@code filter} is non-empty (the {@code *_FILTERED} verbs
     * that carry a predicate), and otherwise escapable via the
     * {@code ?confirmEmpty=true} query parameter.
     *
     * @param  operation     The bulk operation being attempted.
     * @param  preferHeaders The raw {@code Prefer:} header values,
     *                       or {@code null} when absent.
     * @param  queryParams   The raw bulk query-parameter values.
     * @param  filter        The resolved request filter, or
     *                       {@code null} for a body-driven operation
     *                       that carries no filter.
     * @return               The effective limits paired with the
     *                       parsed preferences.
     */
    default BulkRequestContext resolveRequest(
        final BulkOperation operation, @Nullable final List<String> preferHeaders, final BulkQueryParams queryParams,
        @Nullable final FilterRequest filter) {

        final BulkPreferences preferences = getBulkPreferHeaderParser().parse(preferHeaders, queryParams);
        getBulkSafetyValidator().requireOrderWhenLimited(preferences);
        final BulkLimits configured = getBulkProperties().toBulkLimits();
        final int effectiveCap = getBulkSafetyValidator().resolveAffectedRowCap(configured, preferences);
        getBulkSafetyValidator().requireUnfilteredWriteAllowed(operation, configured, queryParams.confirmEmpty(),
            filter);
        final BulkLimits limits
            = new BulkLimits(configured.maxItems(), effectiveCap, configured.filterRequiredPolicyByOp(),
                configured.idempotencyRequiredPolicy(), toFilteredWriteBounds(preferences));
        return new BulkRequestContext(preferences, limits);
    }

    private static FilteredWriteBounds toFilteredWriteBounds(final BulkPreferences preferences) {

        final Integer limit = preferences.limit();
        @Nullable
        String orderBy = null;

        if (limit != null) {

            orderBy = preferences.order();
        }
        return new FilteredWriteBounds(preferences.dryRun(), limit, orderBy, preferences.missingAsDefault());
    }

    /**
     * Wraps a body-driven ({@code /bulk}) {@code BulkResponseBody}
     * — already shaped by the adapter per
     * {@code Prefer: return=…} — into the controller's
     * {@code ResponseEntity}: {@code 200 OK} when every item
     * succeeded, the configured multi-status code ({@code 207} or
     * {@code 200}) otherwise.
     *
     * @param  body        The shaped response body; never
     *                     {@code null}.
     * @param  preferences The parsed per-request preferences (its
     *                     {@code returnRepresentation()} decides
     *                     whether the body is emitted or projected
     *                     onto headers).
     * @return             The response entity.
     */
    default ResponseEntity<?> bodyDrivenResponse(final BulkResponseBody body, final BulkPreferences preferences) {

        return getBulkResponseEncoder().toBodyDrivenResponseEntity(body, preferences.returnRepresentation(),
            getBulkProperties().multiStatusCode());
    }

    /**
     * Wraps a predicate-driven ({@code *_FILTERED})
     * {@code BulkResponseBody} — already shaped by the adapter —
     * into the controller's {@code ResponseEntity}: always
     * {@code 200 OK}.
     *
     * @param  body        The shaped filtered-write body; never
     *                     {@code null}.
     * @param  preferences The parsed per-request preferences.
     * @return             The response entity.
     */
    default ResponseEntity<?> filteredResponse(final BulkResponseBody body, final BulkPreferences preferences) {

        return getBulkResponseEncoder().toFilteredResponseEntity(body, preferences.returnRepresentation());
    }
}
