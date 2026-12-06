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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.ChainModeProperties.ChainMode;

/**
 * Decides whether the framework's chain runs in {@link ChainMode#PERMIT_ALL} and refuses that under a production
 * profile.
 *
 * <p>
 * A permit-all chain serves every request without authentication, which is what a development or test application
 * wants and what a production deployment must never do by accident, for example through a property file that was
 * promoted unchanged. The chain therefore fails the startup under the {@code prod} or {@code production} profile
 * rather than logging and carrying on.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PermitAllMode {

    /** Profiles under which a permit-all chain is refused. */
    private static final Profiles PRODUCTION = Profiles.of("prod", "production");

    /** Logger. */
    private static final Logger LOG = LoggerFactory.getLogger(PermitAllMode.class);

    /** Whether every request is permitted. */
    private final boolean permissive;

    private PermitAllMode(final boolean permitAll) {

        this.permissive = permitAll;
    }

    /**
     * Tells whether every request is to be permitted.
     *
     * @return {@code true} in permit-all mode.
     */
    boolean permitAll() {

        return permissive;
    }

    /**
     * Tells whether the chain is to permit every request, and refuses a production profile.
     *
     * @param  properties            the chain's properties.
     * @param  environment           the environment whose profiles are inspected.
     * @return                       {@code true} when every request is to be permitted.
     * @throws IllegalStateException when permit-all is selected under a production profile.
     */
    static PermitAllMode resolve(final ChainModeProperties properties, final Environment environment) {

        if (properties.mode() != ChainMode.PERMIT_ALL) {

            return new PermitAllMode(false);
        }

        if (environment.acceptsProfiles(PRODUCTION)) {

            throw new IllegalStateException("'ultima-nexus.security.filter-chain.mode = permit-all' serves every "
                + "request without authentication and is refused under a 'prod' or 'production' profile. Remove it, "
                + "or define a SecurityFilterChain bean of your own.");
        }
        LOG.warn("The security filter chain is in permit-all mode: every request is served without "
            + "authentication. Use it for development and tests only.");

        return new PermitAllMode(true);
    }
}
