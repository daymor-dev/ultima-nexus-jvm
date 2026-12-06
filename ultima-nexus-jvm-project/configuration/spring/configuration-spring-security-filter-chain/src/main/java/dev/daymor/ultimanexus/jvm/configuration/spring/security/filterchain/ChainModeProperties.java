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

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * How the framework's chain treats requests, bound from {@code ultima-nexus.security.filter-chain.mode}.
 *
 * <p>
 * Kept apart from {@link SecurityFilterChainProperties}, which already carries as many components as the project's
 * record limit allows.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.security.filter-chain.mode = enforce
 * }
 *
 * @param  mode {@link ChainMode#ENFORCE} (the default) applies the entities' rules;
 *              {@link ChainMode#PERMIT_ALL} lets every request through, for a development or test application, and
 *              refuses to start under a {@code prod} or {@code production} profile. Data-layer security
 *              (ownership, field restriction) is unaffected.
 * @author      Malcolm Rozé
 * @since       0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.security.filter-chain")
public record ChainModeProperties(@Nullable ChainMode mode) {

    /** Normalises an absent mode to {@link ChainMode#ENFORCE}. */
    public ChainModeProperties {

        if (mode == null) {

            mode = ChainMode.ENFORCE;
        }
    }

    /**
     * How the framework's chain treats requests.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum ChainMode {

        /** Apply the entities' authorisation rules; anything unmatched needs authentication. */
        ENFORCE,

        /** Let every request through. Development and test only; refused under a production profile. */
        PERMIT_ALL
    }
}
