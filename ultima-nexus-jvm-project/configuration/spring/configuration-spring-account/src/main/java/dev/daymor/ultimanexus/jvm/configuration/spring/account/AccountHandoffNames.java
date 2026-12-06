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

package dev.daymor.ultimanexus.jvm.configuration.spring.account;

/**
 * The names the durable federated hand-off store is switched on and ordered by.
 *
 * <p>
 * The store has to be declared before the federated broker decides whether it needs its in-memory default, which
 * backs off for any store bean already declared; the broker's configurations are named, not linked, because the
 * module must load without the broker's classes on the class path.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class AccountHandoffNames {

    /** The property prefix of the federated settings. */
    static final String PREFIX = AccountProperties.PREFIX + ".federated";

    /** The property that picks where hand-off codes are kept. */
    static final String PROPERTY = "handoff-store";

    /** The value that keeps them in the account tables. */
    static final String DATABASE = "database";

    /** The servlet stack's broker configuration, which the store is declared before. */
    static final String SERVLET_BROKER
        = "dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.FederatedBrokerConfig";

    /** The reactive stack's broker configuration, which the store is declared before. */
    static final String REACTIVE_BROKER
        = "dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.ReactiveFederatedBrokerConfig";

    private AccountHandoffNames() {

        // Not instantiable
    }
}
