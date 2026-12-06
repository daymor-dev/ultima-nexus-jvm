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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;

/**
 * The resolved safety caps and policies for the bulk surface,
 * grouped into a single value so {@link BulkProperties} stays a
 * compact record.
 *
 * <p>
 * Bundles the two numeric caps ({@link #maxItemsPerRequest()},
 * {@link #maxAffectedRows()}) and the two escalation policies (the
 * per-operation {@link #filterRequiredPolicyByOp()} and the
 * {@link #idempotencyRequiredPolicy()}) that the service and web
 * layers enforce. {@link #toBulkLimits()} projects this onto the
 * layer-neutral {@link BulkLimits} the service receives.
 * </p>
 *
 * {@snippet :
 *
 * BulkSafetyPolicies policies
 *     = new BulkSafetyPolicies(100, 10_000, Map.of(BulkOperation.DELETE_ALL, BulkSafety.ENFORCE), BulkSafety.OFF);
 *
 * BulkLimits limits = policies.toBulkLimits();
 * }
 *
 * @param  maxItemsPerRequest        the body-driven item-count
 *                                   cap; must be positive.
 * @param  maxAffectedRows           the filtered-write
 *                                   affected-row cap; must be
 *                                   positive.
 * @param  filterRequiredPolicyByOp  the per-operation
 *                                   filter-required policy;
 *                                   defensively copied; never
 *                                   {@code null}, may be empty.
 * @param  idempotencyRequiredPolicy whether an
 *                                   {@code Idempotency-Key} header
 *                                   is required; never
 *                                   {@code null}.
 * @author                           Malcolm Rozé
 * @see                              BulkProperties
 * @see                              BulkLimits
 * @since                            0.9.0
 */
public record BulkSafetyPolicies(
    int maxItemsPerRequest, int maxAffectedRows, Map<BulkOperation, BulkSafety> filterRequiredPolicyByOp,
    BulkSafety idempotencyRequiredPolicy) {

    /**
     * Canonical constructor validating the caps and defensively
     * copying the policy map (order-preserving, null-rejecting).
     *
     * @throws NullPointerException     when
     *                                  {@code filterRequiredPolicyByOp}
     *                                  or
     *                                  {@code idempotencyRequiredPolicy}
     *                                  is {@code null}, or when the
     *                                  map contains a {@code null}
     *                                  key or value.
     * @throws IllegalArgumentException when {@code maxItemsPerRequest}
     *                                  or {@code maxAffectedRows} is
     *                                  not positive.
     */
    public BulkSafetyPolicies {

        Objects.requireNonNull(filterRequiredPolicyByOp, "filterRequiredPolicyByOp");
        Objects.requireNonNull(idempotencyRequiredPolicy, "idempotencyRequiredPolicy");

        if (maxItemsPerRequest <= 0) {

            throw new IllegalArgumentException("maxItemsPerRequest must be positive, but was " + maxItemsPerRequest);
        }

        if (maxAffectedRows <= 0) {

            throw new IllegalArgumentException("maxAffectedRows must be positive, but was " + maxAffectedRows);
        }
        final Map<BulkOperation, BulkSafety> copy = new LinkedHashMap<>(filterRequiredPolicyByOp.size());

        for (final Map.Entry<BulkOperation, BulkSafety> entry: filterRequiredPolicyByOp.entrySet()) {

            copy.put(Objects.requireNonNull(entry.getKey(), "filterRequiredPolicyByOp key"),
                Objects.requireNonNull(entry.getValue(), "filterRequiredPolicyByOp value"));
        }
        filterRequiredPolicyByOp = Collections.unmodifiableMap(copy);
    }

    /**
     * Projects this onto the layer-neutral {@link BulkLimits} a
     * bulk service applies before executing an operation.
     *
     * @return the resolved {@code BulkLimits}.
     */
    public BulkLimits toBulkLimits() {

        return BulkLimits.of(maxItemsPerRequest, maxAffectedRows, filterRequiredPolicyByOp, idempotencyRequiredPolicy);
    }
}
