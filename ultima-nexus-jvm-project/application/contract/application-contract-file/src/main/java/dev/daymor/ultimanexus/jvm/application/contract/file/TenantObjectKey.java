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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Names the part of a storage key that belongs to one tenant.
 *
 * <p>
 * The objects of a {@code @TenantScoped} entity's attachments are stored under a key that starts with their tenant,
 * so one bucket or directory holds every tenant's files and still tells them apart: a reconciliation sweeps one
 * tenant's prefix at a time, a deletion by prefix cannot reach another tenant's objects, and two tenants never
 * share an object. A tenant identifier is caller-influenced text, so it is never used as a path segment as it is:
 * every byte outside {@code A-Z a-z 0-9 - _} is written as {@code %XX} (a dot too, so a tenant named {@code ..}
 * climbs nowhere). The encoding is injective, so two different tenants never get the same prefix.
 * </p>
 *
 * {@snippet :
 *
 * String prefix = TenantObjectKey.prefixOf("acme"); // "acme/"
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class TenantObjectKey {

    /** The longest tenant identifier a key accepts, in characters. */
    public static final int MAX_TENANT_LENGTH = 255;

    /** Ends the tenant's segment. */
    private static final char SEPARATOR = '/';

    /** Opens an escaped byte. */
    private static final char ESCAPE = '%';

    /** The digits of an escaped byte. */
    private static final char[] HEX = "0123456789ABCDEF".toCharArray();

    /** The bits of a hexadecimal digit. */
    private static final int NIBBLE = 4;

    /** Masks a hexadecimal digit. */
    private static final int NIBBLE_MASK = 0xF;

    /** Masks an unsigned byte. */
    private static final int BYTE_MASK = 0xFF;

    private TenantObjectKey() {

        // Not instantiable
    }

    /**
     * Returns the tenant's own key segment, safe in any path or object key.
     *
     * @param  tenant                   the tenant identifier.
     * @return                          the encoded segment, never empty and without a separator or a dot.
     * @throws IllegalArgumentException when the tenant is blank or longer than {@value #MAX_TENANT_LENGTH}.
     */
    public static String segmentOf(final String tenant) {

        Objects.requireNonNull(tenant, "tenant");

        if (tenant.isBlank() || tenant.length() > MAX_TENANT_LENGTH) {

            throw new IllegalArgumentException(
                "A tenant names an object key segment only with 1 to " + MAX_TENANT_LENGTH + " characters");
        }
        final StringBuilder segment = new StringBuilder(tenant.length());

        for (final byte octet: tenant.getBytes(StandardCharsets.UTF_8)) {

            final int value = octet & BYTE_MASK;

            if (plain(value)) {

                segment.append((char) value);
            } else {

                segment.append(ESCAPE).append(HEX[value >> NIBBLE]).append(HEX[value & NIBBLE_MASK]);
            }
        }
        return segment.toString();
    }

    /**
     * Returns the prefix every object of the tenant's attachments is stored under.
     *
     * @param  tenant                   the tenant identifier.
     * @return                          the prefix: the tenant's segment and a separator.
     * @throws IllegalArgumentException when the tenant is blank or longer than {@value #MAX_TENANT_LENGTH}.
     */
    public static String prefixOf(final String tenant) {

        return segmentOf(tenant) + SEPARATOR;
    }

    /**
     * Tells whether a storage key belongs to the tenant.
     *
     * @param  key    the storage key.
     * @param  tenant the tenant identifier.
     * @return        {@code true} when the key starts with the tenant's prefix.
     */
    public static boolean owns(final String tenant, final String key) {

        return Objects.requireNonNull(key, "key").startsWith(prefixOf(tenant));
    }

    private static boolean plain(final int value) {

        return value >= 'a' && value <= 'z'
            || value >= 'A' && value <= 'Z'
            || value >= '0' && value <= '9'
            || value == '-'
            || value == '_';
    }
}
