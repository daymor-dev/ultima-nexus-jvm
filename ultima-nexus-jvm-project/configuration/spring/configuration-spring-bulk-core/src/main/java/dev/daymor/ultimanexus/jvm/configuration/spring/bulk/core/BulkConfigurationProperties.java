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

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkProperties;

/**
 * Spring-binding wrapper around the infrastructure-layer
 * {@link BulkProperties} record.
 *
 * <p>
 * Bound from {@code ultima-nexus.bulk.*} application properties by
 * Spring Boot constructor binding. Absent properties fall back to
 * the framework defaults from {@link BulkProperties#defaults()};
 * supplied values take precedence. The nested {@code safety}
 * sub-record carries the caps and escalation policies — keeps this
 * record within the framework's record-component cap.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.bulk.default-strategy           = PARTIAL
 * ultima-nexus.bulk.default-strict-handling    = false
 * ultima-nexus.bulk.path-segment               = bulk
 * ultima-nexus.bulk.multi-status-code          = 207
 * ultima-nexus.bulk.dry-run-enabled            = true
 * ultima-nexus.bulk.safety.max-items-per-request    = 100
 * ultima-nexus.bulk.safety.max-affected-rows        = 10000
 * ultima-nexus.bulk.safety.idempotency-required     = OFF
 * ultima-nexus.bulk.safety.filter-required-by-op.delete-all = ENFORCE
 * }
 *
 * @param  defaultStrategy       the transaction strategy used when
 *                               neither the request nor
 *                               {@code @Bulk} overrides it; defaults
 *                               to {@link BulkStrategy#PARTIAL}.
 * @param  defaultStrictHandling whether validation handling is
 *                               strict when the request omits
 *                               {@code Prefer: handling=…}; defaults
 *                               to {@code false} (lenient).
 * @param  pathSegment           the body-driven sub-path segment;
 *                               defaults to
 *                               {@link BulkProperties#DEFAULT_PATH_SEGMENT}.
 * @param  multiStatusCode       the HTTP status for a body-driven
 *                               partial success; defaults to
 *                               {@link BulkProperties#DEFAULT_MULTI_STATUS_CODE}.
 * @param  dryRunEnabled         whether {@code ?dryRun} /
 *                               {@code Prefer: tx=rollback} is
 *                               honoured; defaults to {@code true}.
 * @param  safety                the resolved caps and escalation
 *                               policies; absent properties fall back
 *                               to defaults.
 * @author                       Malcolm Rozé
 * @see                          BulkProperties
 * @since                        0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.bulk")
public record BulkConfigurationProperties(
    @Nullable BulkStrategy defaultStrategy, boolean defaultStrictHandling, @Nullable String pathSegment,
    int multiStatusCode, @Nullable Boolean dryRunEnabled,
    @NestedConfigurationProperty @Nullable BulkSafetyConfigurationProperties safety) {

    /**
     * Compact constructor applying defaults when fields are absent
     * from the properties source.
     */
    public BulkConfigurationProperties {

        if (defaultStrategy == null) {

            defaultStrategy = BulkStrategy.PARTIAL;
        }

        if (pathSegment == null || pathSegment.isBlank()) {

            pathSegment = BulkProperties.DEFAULT_PATH_SEGMENT;
        }

        if (multiStatusCode == 0) {

            multiStatusCode = BulkProperties.DEFAULT_MULTI_STATUS_CODE;
        }

        if (safety == null) {

            safety = BulkSafetyConfigurationProperties.defaults();
        }
    }

    /**
     * Returns whether {@code ?dryRun} / {@code Prefer: tx=rollback}
     * is honoured (defaults to {@code true} when absent from the
     * properties source).
     *
     * @return {@code true} when dry-run is enabled.
     */
    public boolean isDryRunEnabled() {

        return dryRunEnabled == null || dryRunEnabled;
    }

    /**
     * Converts this Spring-binding wrapper into the immutable
     * infrastructure-layer {@link BulkProperties} record.
     *
     * @return the immutable infrastructure properties.
     */
    public BulkProperties toInfrastructureProperties() {

        return new BulkProperties(defaultStrategy, defaultStrictHandling, pathSegment, multiStatusCode,
            safety.toInfrastructurePolicies(), isDryRunEnabled());
    }
}
