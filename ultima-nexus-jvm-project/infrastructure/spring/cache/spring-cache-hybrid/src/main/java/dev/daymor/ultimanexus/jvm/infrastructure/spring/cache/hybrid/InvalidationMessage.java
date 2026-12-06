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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid;

import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * On-the-wire payload published over Redis pub/sub to invalidate
 * a near-cache entry on every other JVM that subscribes to the
 * framework's hybrid invalidation channel.
 *
 * <p>
 * The {@code key} component is the cache key stringified via
 * {@link Object#toString()} — sufficient for the framework's
 * generated services where keys are always strongly-typed IDs
 * (UUID / Long / String / record-wrapper) whose {@code toString}
 * is stable and self-describing. A {@code null} key signals
 * region-wide eviction (the {@code clear()} operation).
 * </p>
 *
 * <p>
 * The {@code origin} component is the publishing JVM's instance
 * identifier (a UUID generated at startup). Listeners drop
 * messages whose {@code origin} matches their own instance —
 * preventing a write on JVM A from triggering a redundant
 * local-near eviction on JVM A.
 * </p>
 *
 * <p>
 * The {@code region} component is the cache region name (e.g.
 * {@code "company"}, {@code "company-all"}). The on-the-wire
 * format is {@code "<origin>|<region>|<key>"}; a {@code "*"} in
 * the key position encodes a region-wide eviction.
 * </p>
 *
 * @param  origin the publishing JVM's instance identifier.
 * @param  region the cache region to invalidate.
 * @param  key    the specific key to invalidate, or {@code null}
 *                for region-wide eviction.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record InvalidationMessage(UUID origin, String region, @Nullable String key) {

    /** Separator between fields on the wire. */
    private static final String SEPARATOR = "|";

    /** Sentinel encoding region-wide eviction (when key is null). */
    private static final String CLEAR_SENTINEL = "*";

    /** Expected number of fields on the wire — origin + region + key. */
    private static final int EXPECTED_PARTS = 3;

    /**
     * Canonical constructor enforcing non-null required fields.
     *
     * @param origin see record components.
     * @param region see record components.
     * @param key    see record components.
     */
    public InvalidationMessage {

        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(region, "region");
    }

    /**
     * Encodes this message in the on-the-wire format
     * {@code "<origin>|<region>|<key|*>"} for publishing on the
     * Redis pub/sub channel.
     *
     * @return the wire-format string representation.
     */
    public String encode() {

        final String keyPart;

        if (key == null) {

            keyPart = CLEAR_SENTINEL;
        } else {

            keyPart = key;
        }
        return origin.toString() + SEPARATOR + region + SEPARATOR + keyPart;
    }

    /**
     * Decodes a wire-format string back into a message instance.
     *
     * @param  wire                     the wire-format string (as
     *                                  produced by {@link #encode()}).
     * @return                          the decoded message.
     * @throws IllegalArgumentException if the input is not a
     *                                  valid wire-format string.
     */
    public static InvalidationMessage decode(final String wire) {

        Objects.requireNonNull(wire, "wire");
        final String[] parts = wire.split("\\" + SEPARATOR, EXPECTED_PARTS);

        if (parts.length != EXPECTED_PARTS) {

            throw new IllegalArgumentException("invalid invalidation message wire format: " + wire);
        }
        final String keyPart = parts[2];
        final String key;

        if (CLEAR_SENTINEL.equals(keyPart)) {

            key = null;
        } else {

            key = keyPart;
        }
        return new InvalidationMessage(UUID.fromString(parts[0]), parts[1], key);
    }
}
