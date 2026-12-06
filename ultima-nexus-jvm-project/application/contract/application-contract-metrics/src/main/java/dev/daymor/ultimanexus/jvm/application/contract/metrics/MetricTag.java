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

package dev.daymor.ultimanexus.jvm.application.contract.metrics;

import java.util.Objects;

/**
 * Vendor-neutral metric dimension: a single {@code key=value} pair
 * attached to a counter or timer recorded through
 * {@link MetricsRecorder}.
 *
 * <p>
 * The contract carries no Micrometer import. The Spring binding maps
 * each {@code MetricTag} onto a Micrometer {@code Tag}; a future
 * non-Spring base maps it onto its own metrics library. Keep tag
 * <strong>values</strong> low-cardinality (entity name, operation,
 * outcome) — never an entity id or free-form text — so the time
 * series count stays bounded.
 * </p>
 *
 * {@snippet :
 *
 * MetricTag entity = MetricTag.of("entity", "company");
 *
 * MetricTag outcome = MetricTag.of("outcome", "success");
 * }
 *
 * @param  key   the dimension name; never blank.
 * @param  value the dimension value; low-cardinality.
 * @author       Malcolm Rozé
 * @see          MetricsRecorder
 * @since        0.9.0
 */
public record MetricTag(String key, String value) {

    /**
     * Canonical constructor validating both components are present.
     *
     * @param key   the dimension name; never blank.
     * @param value the dimension value; never {@code null}.
     */
    public MetricTag {

        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");

        if (key.isBlank()) {

            throw new IllegalArgumentException("metric tag key must not be blank");
        }
    }

    /**
     * Creates a tag from a key and value.
     *
     * @param  key   the dimension name; never blank.
     * @param  value the dimension value; never {@code null}.
     * @return       the tag.
     */
    public static MetricTag of(final String key, final String value) {

        return new MetricTag(key, value);
    }
}
