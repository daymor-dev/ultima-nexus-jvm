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

import org.springframework.beans.factory.ObjectProvider;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedBrokerHook;

/**
 * Resolves the collaborators broker mode cannot run without, failing startup
 * with a message naming the missing one.
 *
 * <p>
 * Selecting broker mode is a statement that federated sign-in should work. An
 * application that selected it and supplied no account link would otherwise
 * boot with no federated sign-in at all — neither mode installed — and find
 * out only when every sign-in failed.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FederatedBrokerRequirements {

    /** Names the property that selected broker mode, for every message. */
    private static final String SELECTED
        = "Federated broker mode is selected (ultima-nexus.security.federated.mode" + " = broker) but ";

    private FederatedBrokerRequirements() {

        // Not instantiable
    }

    /**
     * The blocking account link.
     *
     * @param  linker                The candidates.
     * @return                       The account link.
     * @throws IllegalStateException When the application supplies none.
     */
    static FederatedAccountLinker linker(final ObjectProvider<FederatedAccountLinker> linker) {

        final FederatedAccountLinker found = linker.getIfAvailable();

        if (found == null) {

            throw missingLinker();
        }

        return found;
    }

    /**
     * The blocking hook.
     *
     * @param  hook                  The candidates.
     * @return                       The hook.
     * @throws IllegalStateException When there is none.
     */
    static FederatedBrokerHook hook(final ObjectProvider<FederatedBrokerHook> hook) {

        final FederatedBrokerHook found = hook.getIfAvailable();

        if (found == null) {

            throw missingHook();
        }

        return found;
    }

    /**
     * The failure for a missing account link.
     *
     * @return The failure.
     */
    private static IllegalStateException missingLinker() {

        return new IllegalStateException(SELECTED
            + "no FederatedAccountLinker (or, on WebFlux, "
            + "ReactiveFederatedAccountLinker) bean says which account a provider identity opens.");
    }

    /**
     * The failure for a missing hook.
     *
     * @return The failure.
     */
    private static IllegalStateException missingHook() {

        return new IllegalStateException(SELECTED
            + "nothing issues the credential a redeemed sign-in receives: "
            + "supply a FederatedBrokerHook bean, or set ultima-nexus.security.filter-chain.jwt.signing-secret so "
            + "the framework issues its own signed tokens.");
    }
}
