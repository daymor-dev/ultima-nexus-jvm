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

package dev.daymor.ultimanexus.jvm.configuration.spring.bulk.core;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkSafetyPolicies;

/**
 * Spring-binding wrapper around the safety-policy components of the
 * bulk runtime configuration ({@code ultima-nexus.bulk.safety.*}),
 * split out from {@link BulkConfigurationProperties} so that record
 * stays within the framework's record-component cap.
 *
 * <p>
 * Bound from {@code ultima-nexus.bulk.safety.*} application
 * properties by Spring Boot constructor binding. Absent properties
 * fall back to the framework defaults ({@link BulkProperties#DEFAULT_MAX_ITEMS},
 * {@link BulkProperties#DEFAULT_MAX_AFFECTED_ROWS}, {@code DELETE_*}
 * filter-{@code ENFORCE} / {@code UPDATE_*}+{@code PATCH_*}
 * filter-{@code WARN} / no idempotency requirement).
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.bulk.safety.max-items-per-request    = 100
 * ultima-nexus.bulk.safety.max-affected-rows        = 10000
 * ultima-nexus.bulk.safety.idempotency-required     = OFF
 * ultima-nexus.bulk.safety.filter-required-by-op.delete-all = ENFORCE
 * ultima-nexus.bulk.safety.filter-required-by-op.patch-all  = WARN
 * }
 *
 * @param  maxItemsPerRequest  body-driven item-count cap;
 *                             defaults to
 *                             {@link BulkProperties#DEFAULT_MAX_ITEMS}
 *                             when zero or negative.
 * @param  maxAffectedRows     filtered-write affected-row cap;
 *                             defaults to
 *                             {@link BulkProperties#DEFAULT_MAX_AFFECTED_ROWS}
 *                             when zero or negative.
 * @param  filterRequiredByOp  per-operation filter-required
 *                             policy overrides; absent entries
 *                             inherit the framework defaults.
 *                             {@code null} bound from properties
 *                             is normalised to an empty map.
 * @param  idempotencyRequired whether an
 *                             {@code Idempotency-Key} header
 *                             is required for all body-driven
 *                             bulk requests; defaults to
 *                             {@link BulkSafety#OFF} when
 *                             absent.
 * @author                     Malcolm Rozé
 * @see                        BulkConfigurationProperties
 * @see                        BulkSafetyPolicies
 * @since                      0.9.0
 */
@SuppressFBWarnings(
    value = "EI_EXPOSE_REP",
    justification = "filterRequiredByOp is wrapped in Collections.unmodifiableMap(new LinkedHashMap<>(...)) by the "
        + "canonical constructor, so the auto-generated record accessor returns a JDK-immutable view; SpotBugs cannot "
        + "trace the wrapping through the inferred record component.")
public record BulkSafetyConfigurationProperties(
    int maxItemsPerRequest, int maxAffectedRows, Map<BulkOperation, BulkSafety> filterRequiredByOp,
    @Nullable BulkSafety idempotencyRequired) {

    /**
     * Compact constructor applying defaults when fields are absent
     * from the properties source and defensively copying the
     * supplied per-operation policy override map.
     */
    public BulkSafetyConfigurationProperties {

        if (maxItemsPerRequest <= 0) {

            maxItemsPerRequest = BulkProperties.DEFAULT_MAX_ITEMS;
        }

        if (maxAffectedRows <= 0) {

            maxAffectedRows = BulkProperties.DEFAULT_MAX_AFFECTED_ROWS;
        }

        if (filterRequiredByOp == null) {

            filterRequiredByOp = Map.of();
        } else {

            final Map<BulkOperation, BulkSafety> copy = new LinkedHashMap<>(filterRequiredByOp.size());

            for (final Map.Entry<BulkOperation, BulkSafety> entry: filterRequiredByOp.entrySet()) {

                copy.put(entry.getKey(), entry.getValue());
            }
            filterRequiredByOp = Collections.unmodifiableMap(copy);
        }
    }

    /**
     * Returns the configuration with all defaults applied.
     *
     * @return a {@code BulkSafetyConfigurationProperties} carrying
     *         the framework defaults.
     */
    public static BulkSafetyConfigurationProperties defaults() {

        return new BulkSafetyConfigurationProperties(BulkProperties.DEFAULT_MAX_ITEMS,
            BulkProperties.DEFAULT_MAX_AFFECTED_ROWS, Map.of(), null);
    }

    /**
     * Converts this Spring-binding wrapper into the immutable
     * infrastructure-layer {@link BulkSafetyPolicies}, merging the
     * supplied per-operation policy overrides with the framework
     * defaults so unspecified operations keep their conservative
     * defaults.
     *
     * @return the immutable safety-policies record.
     */
    public BulkSafetyPolicies toInfrastructurePolicies() {

        final Map<BulkOperation, BulkSafety> merged = mergeFilterRequiredPolicy(filterRequiredByOp);
        final BulkSafety effectiveIdempotencyPolicy = effectiveIdempotencyPolicy();
        return new BulkSafetyPolicies(maxItemsPerRequest, maxAffectedRows, merged, effectiveIdempotencyPolicy);
    }

    private BulkSafety effectiveIdempotencyPolicy() {

        if (idempotencyRequired == null) {

            return BulkSafety.OFF;
        }
        return idempotencyRequired;
    }

    private static
        Map<BulkOperation, BulkSafety> mergeFilterRequiredPolicy(final Map<BulkOperation, BulkSafety> overrides) {

        final Map<BulkOperation, BulkSafety> merged = new LinkedHashMap<>(BulkOperation.values().length);
        merged.put(BulkOperation.SAVE_ALL, BulkSafety.OFF);
        merged.put(BulkOperation.UPDATE_ALL, BulkSafety.WARN);
        merged.put(BulkOperation.PATCH_ALL, BulkSafety.WARN);
        merged.put(BulkOperation.DELETE_ALL_BY_ID, BulkSafety.OFF);
        merged.put(BulkOperation.DELETE_ALL, BulkSafety.ENFORCE);
        merged.put(BulkOperation.UPDATE_FILTERED, BulkSafety.WARN);
        merged.put(BulkOperation.PATCH_FILTERED, BulkSafety.WARN);
        merged.put(BulkOperation.DELETE_FILTERED, BulkSafety.ENFORCE);
        merged.putAll(overrides);
        return merged;
    }
}
