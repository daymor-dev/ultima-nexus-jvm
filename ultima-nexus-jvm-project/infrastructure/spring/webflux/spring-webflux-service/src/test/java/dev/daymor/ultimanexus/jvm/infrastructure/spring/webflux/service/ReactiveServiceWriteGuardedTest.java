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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.writable.ReactiveWriteGuard;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.exception.DomainInvariantException;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveServiceWriteGuarded} as the reactive write
 * services consult it: the write is subscribed only once every guard completed
 * empty, and never after a refusal.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveServiceWriteGuardedTest {

    /** The refusal message a guard raises. */
    private static final String REFUSED = "refused";

    /** The step the first guard records. */
    private static final String FIRST = "first";

    /** The step the second guard records. */
    private static final String SECOND = "second";

    /** The step the write records. */
    private static final String WRITE = "write";

    @Test
    void shouldSaveWhenEveryGuardCompletesEmpty() {

        // Arrange
        final List<String> order = new ArrayList<>();
        final Row row = new Row(null);
        final Row saved = new Row(1);
        final GuardedSave service = new GuardedSave(List.of(allowing(order, FIRST), allowing(order, SECOND)), model -> {

            order.add(WRITE);
            return ReactorFlow.toFlow(Mono.just(saved));
        });

        // Act / Assert
        StepVerifier.create(ReactorFlow.toMono(service.save(row))).expectNext(saved).verifyComplete();
        assertThat(order).containsExactly(FIRST, SECOND, WRITE);
    }

    @Test
    void shouldNeverSubscribeTheWriteWhenGuardRefuses() {

        // Arrange
        final AtomicBoolean written = new AtomicBoolean();
        final GuardedSave service
            = new GuardedSave(List.of(attempt -> ReactorFlow.toFlow(Mono.error(new DomainInvariantException(REFUSED)))),
                model -> ReactorFlow.toFlow(Mono.fromRunnable(() -> written.set(true))));

        // Act / Assert
        StepVerifier.create(ReactorFlow.toMono(service.save(new Row(null)))).expectErrorMessage(REFUSED).verify();
        assertThat(written).isFalse();
    }

    @Test
    void shouldHandBackTheWriteItselfWhenNoGuardIsDeclared() {

        // Arrange
        final Flow.Publisher<Row> write = ReactorFlow.toFlow(Mono.just(new Row(1)));
        final ReactiveServiceWriteGuarded<Integer, Row> service = new ReactiveServiceWriteGuarded<>() {
            // inherits the empty guard list
        };

        // Act
        final Flow.Publisher<Row> guarded = service.guarded(new WriteAttempt.Delete<>(1), () -> write);

        // Assert
        assertThat(guarded).isSameAs(write);
    }

    private static ReactiveWriteGuard<Integer, Row> allowing(final List<String> order, final String name) {

        return attempt -> ReactorFlow.toFlow(Mono.fromRunnable(() -> order.add(name)));
    }

    /**
     * A saving service with the given guards over the given store write.
     *
     * @param guards the guards the service consults.
     * @param port   the store write.
     */
    private record GuardedSave(List<ReactiveWriteGuard<Integer, Row>> guards, ReactiveOutputPortSave<Row> port)
        implements ReactiveServiceSave<Integer, Row> {

        @Override
        public List<ReactiveWriteGuard<Integer, Row>> getReactiveWriteGuards() {

            return guards;
        }

        @Override
        public ReactiveOutputPortSave<Row> getReactiveOutputPortSave() {

            return port;
        }

        @Override
        public ReactiveWriteTransaction getWriteTransaction() {

            return new ReactiveWriteTransaction(null);
        }
    }

    /**
     * A row with an identifier.
     *
     * @param id the identifier.
     */
    private record Row(@Nullable Integer id) implements Identifiable<Integer> {

        @Override
        public @Nullable Integer getId() {

            return id;
        }
    }
}
