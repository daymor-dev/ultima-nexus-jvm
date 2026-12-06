/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.configuration.spring.admin;

import java.time.Duration;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The settings of the operator routes: where they live and which role may call each group.
 *
 * <p>
 * Default deny: a group whose {@code role} is not set has no routes at all, so a request to it is answered by the
 * application as any unknown path. A role that is set but blank fails the startup, never silently opens a group.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.admin.schedules.role=OPERATOR
 * ultima-nexus.admin.ai-quota.role=OPERATOR
 * ultima-nexus.admin.jobs.role=OPERATOR
 * }
 *
 * @param  path                  the route prefix, below the API prefix.
 * @param  schedules             the group listing the schedules and running one now.
 * @param  aiQuota               the group showing the AI quota status.
 * @param  jobs                  the group showing the background-job counts.
 * @param  runTimeout            how long a run-now request waits for the run before it answers {@code 202}; the run
 *                               itself goes on and blocks a second run of the same schedule until it ends.
 * @param  exposeFailureMessages whether the message of a failed run is returned; off by default because the message
 *                               is the exception's own and may name internals.
 * @param  runRetention          how long a run can be followed by its identifier after it started; an older
 *                               identifier is answered {@code 404}.
 * @author                       Malcolm Rozé
 * @since                        0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.admin")
public record AdminProperties(
    @DefaultValue("/admin") String path, @DefaultValue Group schedules, @DefaultValue Group aiQuota,
    @DefaultValue Group jobs, @DefaultValue("PT30S") Duration runTimeout,
    @DefaultValue("false") boolean exposeFailureMessages, @DefaultValue("PT24H") Duration runRetention) {

    /** The property naming the role of a route group. */
    static final String ROLE = "role";

    /** The longest a run-now request may be asked to wait. */
    private static final Duration LONGEST_WAIT = Duration.ofMinutes(5);

    /** The longest a run may be followed after it started. */
    private static final Duration LONGEST_RETENTION = Duration.ofDays(7);

    /** The prefix Spring Security gives a role authority. */
    private static final String ROLE_PREFIX = "ROLE_";

    /**
     * Validates the settings.
     *
     * @param path                  the route prefix, below the API prefix.
     * @param schedules             the schedules group.
     * @param aiQuota               the AI quota group.
     * @param jobs                  the background-job group.
     * @param runTimeout            how long a run-now request waits.
     * @param exposeFailureMessages whether a failed run's message is returned.
     * @param runRetention          how long a run can be followed by its identifier.
     */
    public AdminProperties {

        if (!path.startsWith("/") || path.length() > 1 && path.endsWith("/")) {

            throw new IllegalArgumentException(
                "ultima-nexus.admin.path must start with '/' and must not end with '/', but was '" + path + "'.");
        }

        if (runTimeout.isZero() || runTimeout.isNegative() || runTimeout.compareTo(LONGEST_WAIT) > 0) {

            throw new IllegalArgumentException(
                "ultima-nexus.admin.run-timeout must be positive and at most " + LONGEST_WAIT + ".");
        }

        if (runRetention.isZero() || runRetention.isNegative() || runRetention.compareTo(LONGEST_RETENTION) > 0) {

            throw new IllegalArgumentException(
                "ultima-nexus.admin.run-retention must be positive and at most " + LONGEST_RETENTION + ".");
        }
    }

    /**
     * One route group.
     *
     * @param role the role a caller needs, with or without the {@code ROLE_} prefix; unset means the group has no
     *             routes.
     */
    public record Group(@Nullable String role) {

        /**
         * Validates the role.
         *
         * @param role the role a caller needs, or {@code null}.
         */
        public Group {

            if (role != null && role.isBlank()) {

                throw new IllegalArgumentException(
                    "An ultima-nexus.admin.*.role must not be blank; leave it unset to keep the group closed.");
            }
        }

        /**
         * Returns the authority a caller must hold.
         *
         * @return the authority, or {@code null} when the group is closed.
         */
        public @Nullable String authority() {

            if (role == null) {

                return null;
            }
            final String trimmed = role.strip();

            if (trimmed.startsWith(ROLE_PREFIX)) {

                return trimmed;
            }
            return ROLE_PREFIX + trimmed;
        }
    }
}
