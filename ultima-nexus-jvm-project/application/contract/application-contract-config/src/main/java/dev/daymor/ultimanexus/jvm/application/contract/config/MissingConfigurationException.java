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

package dev.daymor.ultimanexus.jvm.application.contract.config;

import java.io.Serial;

/**
 * Thrown when a configuration key the application requires is not set by any
 * active source.
 *
 * <p>
 * Raised only by {@link ConfigSourcePort#require(String)}, never by an
 * ordinary lookup — an absent optional key is a normal answer, while an
 * absent required key means the application cannot run correctly and should
 * say so at the read, naming the key, rather than continue on a default that
 * surfaces as wrong behaviour later.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     String url = config.require("ultima-nexus.http.services.billing.base-url");
 * } catch (MissingConfigurationException exception) {
 *
 *     // The key is set by no active configuration source.
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ConfigSourcePort
 * @since  0.9.0
 */
public class MissingConfigurationException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /** The configuration key that was not set. */
    private final String key;

    /**
     * Creates an exception naming the missing key.
     *
     * @param configurationKey the configuration key that was not set.
     */
    public MissingConfigurationException(final String configurationKey) {

        super("No value configured for '" + configurationKey + "' in any active configuration source");
        this.key = configurationKey;
    }

    /**
     * Returns the configuration key that was not set.
     *
     * @return the configuration key.
     */
    public String getKey() {

        return key;
    }
}
