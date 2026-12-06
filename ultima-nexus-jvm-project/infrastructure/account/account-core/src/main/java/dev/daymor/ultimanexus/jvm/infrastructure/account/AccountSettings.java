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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.time.Duration;
import java.util.Objects;

import lombok.Builder;

/**
 * The lifetimes and limits of the account services.
 *
 * <p>
 * The defaults are the module's recommendations: a 15 minute access token, a refresh token idle for at most 30
 * days inside a family that ends after 90 days whatever happens, a step-up window of 5 minutes and a 5 second
 * cache of the session generation.
 * </p>
 *
 * {@snippet :
 *
 * AccountSettings settings = AccountSettings.defaults().toBuilder().accessLifetime(Duration.ofMinutes(5)).build();
 * }
 *
 * @param  accessLifetime        how long an access token stays valid.
 * @param  refreshIdleLifetime   how long a refresh token stays valid without being used.
 * @param  refreshFamilyLifetime the absolute lifetime of a family of refresh tokens; no rotation extends it.
 * @param  stepUpMaxAge          how recent the authentication of a sensitive action must be.
 * @param  claimCacheTtl         how long a read session generation is believed, bounding the revocation delay of
 *                               an access token.
 * @param  backoff               the lock applied after repeated failures.
 * @author                       Malcolm Rozé
 * @since                        0.9.0
 */
@Builder(toBuilder = true)
public record AccountSettings(
    Duration accessLifetime, Duration refreshIdleLifetime, Duration refreshFamilyLifetime, Duration stepUpMaxAge,
    Duration claimCacheTtl, Backoff backoff) {

    /** The default lifetime of an access token, in minutes. */
    private static final long ACCESS_MINUTES = 15;

    /** The default idle lifetime of a refresh token, in days. */
    private static final long IDLE_DAYS = 30;

    /** The default lifetime of a family of refresh tokens, in days. */
    private static final long FAMILY_DAYS = 90;

    /** The default step-up window, in minutes. */
    private static final long STEP_UP_MINUTES = 5;

    /** The default cache of the session generation, in seconds. */
    private static final long CACHE_SECONDS = 5;

    /**
     * Canonical constructor enforcing positive lifetimes.
     *
     * @param accessLifetime        how long an access token stays valid.
     * @param refreshIdleLifetime   how long a refresh token stays valid without being used.
     * @param refreshFamilyLifetime the absolute lifetime of a family.
     * @param stepUpMaxAge          how recent a sensitive action's authentication must be.
     * @param claimCacheTtl         how long a read session generation is believed.
     * @param backoff               the lock applied after repeated failures.
     */
    public AccountSettings {

        requirePositive(accessLifetime, "accessLifetime");
        requirePositive(refreshIdleLifetime, "refreshIdleLifetime");
        requirePositive(refreshFamilyLifetime, "refreshFamilyLifetime");
        requirePositive(stepUpMaxAge, "stepUpMaxAge");
        Objects.requireNonNull(claimCacheTtl, "claimCacheTtl");
        Objects.requireNonNull(backoff, "backoff");

        if (claimCacheTtl.isNegative()) {

            throw new IllegalArgumentException("The claim cache lifetime cannot be negative.");
        }
    }

    /**
     * The module's recommended settings.
     *
     * {@snippet :
     *
     * AccountSettings settings = AccountSettings.defaults();
     * }
     *
     * @return the defaults.
     */
    public static AccountSettings defaults() {

        return new AccountSettings(Duration.ofMinutes(ACCESS_MINUTES), Duration.ofDays(IDLE_DAYS),
            Duration.ofDays(FAMILY_DAYS), Duration.ofMinutes(STEP_UP_MINUTES), Duration.ofSeconds(CACHE_SECONDS),
            Backoff.defaults());
    }

    private static void requirePositive(final Duration value, final String name) {

        Objects.requireNonNull(value, name);

        if (value.isZero() || value.isNegative()) {

            throw new IllegalArgumentException("The " + name + " must be longer than zero.");
        }
    }
}
