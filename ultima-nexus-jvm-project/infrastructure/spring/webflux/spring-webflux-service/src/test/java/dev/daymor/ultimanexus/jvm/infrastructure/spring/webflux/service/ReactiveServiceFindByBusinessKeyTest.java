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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindByBusinessKey;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests pinning that the business-key lookup signals {@link NotFoundException} for a key no row holds, as the
 * by-id
 * lookup does for an identifier.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveServiceFindByBusinessKeyTest {

    /** The key a caller looks up. */
    private static final String KEY = "ACC-1";

    @Test
    void shouldEmitTheRowWhenTheKeyIsHeld() {

        StepVerifier.create(ReactorFlow.toFlux(service(Mono.just(KEY)).findByBusinessKey(KEY)))
            .expectNext(KEY)
            .verifyComplete();
    }

    @Test
    void shouldSignalNotFoundWhenNoRowHoldsTheKey() {

        StepVerifier.create(ReactorFlow.toFlux(service(Mono.empty()).findByBusinessKey(KEY)))
            .expectErrorSatisfies(error -> assertThat(error).isInstanceOf(NotFoundException.class))
            .verify();
    }

    private static ReactiveServiceFindByBusinessKey<String, String> service(final Mono<String> row) {

        final ReactiveOutputPortFindByBusinessKey<String, String> port = key -> ReactorFlow.toFlow(row);

        return new ReactiveServiceFindByBusinessKey<>() {

            @Override
            public ReactiveOutputPortFindByBusinessKey<String, String> getReactiveOutputPortFindByBusinessKey() {

                return port;
            }

            @Override
            public Class<String> getModelClass() {

                return String.class;
            }
        };
    }
}
