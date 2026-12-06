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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.history;

/**
 * The bean names distinguishing the two views of an audit trail.
 *
 * <p>
 * A trail is read in two different ways and the difference matters for
 * correctness, so the two views are separate beans rather than one:
 * {@link #RAW_READ_PORT} returns an entity's real recorded values and is
 * what the recording bridge consults to compute an honest diff, while the
 * primary read port applies the caller's field restrictions and is what
 * every request-facing surface resolves. Naming the raw one keeps a
 * persistence backend and the neutral wiring agreeing on which is which
 * without either repeating a string literal.
 * </p>
 *
 * {@snippet :
 *
 * @Bean(HistoryPortBeans.RAW_READ_PORT)
 * public HistoryPort rawHistoryPort(final JpaHistoryStore store) {
 *
 *     return store;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    DisclosingHistoryPort
 * @since  0.9.0
 */
public final class HistoryPortBeans {

    /**
     * The bean name of the unfiltered read port a persistence backend
     * registers.
     */
    public static final String RAW_READ_PORT = "ultimaNexusRawHistoryPort";

    /**
     * The bean name of the unfiltered reactive read port a reactive
     * persistence backend registers, the reactive peer of
     * {@link #RAW_READ_PORT}.
     */
    public static final String RAW_REACTIVE_READ_PORT = "ultimaNexusRawReactiveHistoryPort";

    private HistoryPortBeans() {

        // Not instantiable
    }
}
