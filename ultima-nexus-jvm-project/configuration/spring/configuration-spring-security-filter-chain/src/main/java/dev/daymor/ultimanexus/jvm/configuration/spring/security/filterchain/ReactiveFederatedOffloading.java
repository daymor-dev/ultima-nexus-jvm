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

import java.util.Objects;
import java.util.concurrent.Flow;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.security.ConnectedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedBrokerHook;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedConnector;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedDisconnectOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoff;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedBrokerHook;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedConnector;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedHandoffStore;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Adapts the blocking broker collaborators an application supplied to the
 * non-blocking contracts {@link ReactiveFederatedBroker} consumes.
 *
 * <p>
 * Every adapted call runs on Reactor's bounded-elastic scheduler, never on the
 * event loop, so a store, hook or connector backed by JDBC or another
 * blocking client stays safe on the reactive stack.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ReactiveFederatedBroker
 * @since  0.9.0
 */
final class ReactiveFederatedOffloading {

    /** Names the adapted collaborator when it is missing. */
    private static final String BLOCKING = "blocking";

    private ReactiveFederatedOffloading() {

        // Not instantiable
    }

    /**
     * A blocking store, run off the event loop.
     *
     * @param  blocking The blocking store.
     * @return          The non-blocking store.
     */
    static ReactiveFederatedHandoffStore store(final FederatedHandoffStore blocking) {

        Objects.requireNonNull(blocking, BLOCKING);

        return new ReactiveFederatedHandoffStore() {

            @Override
            public Flow.Publisher<FederatedHandoff> save(final String codeHash, final FederatedHandoff handoff) {

                return ReactorFlow.toFlow(Mono.fromRunnable(() -> blocking.save(codeHash, handoff))
                    .subscribeOn(Schedulers.boundedElastic())
                    .thenReturn(handoff));
            }

            @Override
            public Flow.Publisher<FederatedHandoff> take(final String codeHash) {

                return ReactorFlow
                    .toFlow(Mono.fromCallable(() -> blocking.take(codeHash)).subscribeOn(Schedulers.boundedElastic()));
            }
        };
    }

    /**
     * A blocking hook, run off the event loop.
     *
     * @param  blocking The blocking hook.
     * @return          The non-blocking hook.
     */
    static ReactiveFederatedBrokerHook hook(final FederatedBrokerHook blocking) {

        Objects.requireNonNull(blocking, BLOCKING);

        return (account, handoff) -> ReactorFlow.toFlow(
            Mono.fromCallable(() -> blocking.complete(account, handoff)).subscribeOn(Schedulers.boundedElastic()));
    }

    /**
     * A blocking connector, run off the event loop.
     *
     * @param  blocking The blocking connector.
     * @return          The non-blocking connector.
     */
    static ReactiveFederatedConnector connector(final FederatedConnector blocking) {

        Objects.requireNonNull(blocking, BLOCKING);

        return new ReactiveFederatedConnector() {

            @Override
            public Flow.Publisher<FederatedConnectOutcome> connect(
                final String accountId, final FederatedIdentity identity) {

                return ReactorFlow.toFlow(Mono.fromCallable(() -> blocking.connect(accountId, identity))
                    .subscribeOn(Schedulers.boundedElastic()));
            }

            @Override
            public Flow.Publisher<ConnectedIdentity> connected(final String accountId) {

                return ReactorFlow.toFlow(Mono.fromCallable(() -> blocking.connected(accountId))
                    .subscribeOn(Schedulers.boundedElastic())
                    .flatMapIterable(identities -> identities));
            }

            @Override
            public
                Flow.Publisher<FederatedDisconnectOutcome> disconnect(final String accountId, final String provider) {

                return ReactorFlow.toFlow(Mono.fromCallable(() -> blocking.disconnect(accountId, provider))
                    .subscribeOn(Schedulers.boundedElastic()));
            }
        };
    }
}
