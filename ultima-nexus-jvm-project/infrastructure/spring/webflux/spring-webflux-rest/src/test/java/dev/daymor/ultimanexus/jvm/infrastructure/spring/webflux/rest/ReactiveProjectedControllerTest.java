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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.input.projection.ReactiveInputPortFindAllFilteredProjected;
import dev.daymor.ultimanexus.jvm.application.port.input.projection.ReactiveInputPortFindByIdProjected;
import dev.daymor.ultimanexus.jvm.application.port.output.projection.ReactiveOutputPortFindAllFilteredProjected;
import dev.daymor.ultimanexus.jvm.application.port.output.projection.ReactiveOutputPortFindByIdProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the projected reactive controller mixins: the HTTP status mapping, and that the scope the request
 * resolves reaches the output port, so a controller that dropped it would fail here.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveProjectedControllerTest {

    /** A sample identity. */
    private static final Integer ID = 7;

    /** The owner the controller resolves for the request. */
    private static final String OWNER = "alice";

    /** The scopes the output port was asked in. */
    private final List<OwnershipScope> seenScopes = new ArrayList<>();

    @Test
    void shouldAskTheOutputPortInTheResolvedScopeWhenFindingOneProjection() {

        final OwnershipScope resolved = OwnershipScope.ownedOnly(OWNER);
        final ReactiveOutputPortFindByIdProjected<Integer, TestIdentifiable<Integer>, Summary> port
            = (scope, id) -> recordedFlow(scope, Mono.just(new Summary(id)));
        final ByIdController controller = new ByIdController(() -> port, resolved);

        StepVerifier.create(controller.findByIdProjected(ID)).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isEqualTo(new Summary(ID));
        }).verifyComplete();
        assertThat(seenScopes).containsExactly(resolved);
    }

    @Test
    void shouldReturnNotFoundWhenTheProjectionIsAbsentOrOutsideTheScope() {

        final ReactiveOutputPortFindByIdProjected<Integer, TestIdentifiable<Integer>, Summary> port
            = (scope, id) -> recordedFlow(scope, Mono.empty());
        final ByIdController controller = new ByIdController(() -> port, OwnershipScope.ownedOnly(OWNER));

        StepVerifier.create(controller.findByIdProjected(ID))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND))
            .verifyComplete();
    }

    @Test
    void shouldAskTheOutputPortInTheResolvedScopeWhenFindingFilteredPage() {

        final OwnershipScope resolved = OwnershipScope.ownedOnly(OWNER);
        final Page<Summary> page = OffsetPage.of(List.of(new Summary(ID)), new OffsetPageRequest(1, 1, false));
        final FilteredController controller
            = new FilteredController(() -> new FixedPagePort(page, seenScopes), resolved);
        final FindAllQuery<TestIdentifiable<Integer>> query
            = FindAllQuery.of(new OffsetPageRequest(1, 1, false), Order.unsorted());

        StepVerifier.create(controller.findAllProjected(FilterRequest.empty(), query)).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isEqualTo(page);
        }).verifyComplete();
        assertThat(seenScopes).containsExactly(resolved);
    }

    private <T> Flow.Publisher<T> recordedFlow(final OwnershipScope scope, final Mono<T> answer) {

        seenScopes.add(scope);
        return JdkFlowAdapter.publisherToFlowPublisher(answer);
    }

    /**
     * A by-id controller resolving a fixed scope, as an owner-resolving controller does from the request.
     */
    private static final class ByIdController
        implements ReactiveControllerFindByIdProjected<Integer, TestIdentifiable<Integer>, Summary> {

        /** The input port. */
        private final ReactiveInputPortFindByIdProjected<Integer, TestIdentifiable<Integer>, Summary> input;

        /** The scope every request resolves. */
        private final OwnershipScope resolved;

        ByIdController(
            final ReactiveInputPortFindByIdProjected<Integer, TestIdentifiable<Integer>, Summary> inputPort,
            final OwnershipScope scope) {

            this.input = inputPort;
            this.resolved = scope;
        }

        @Override
        public
            ReactiveInputPortFindByIdProjected<Integer, TestIdentifiable<Integer>, Summary>
            getReactiveInputPortFindByIdProjected() {

            return input;
        }

        @Override
        public <T> Flux<T> around(final Function<OwnershipScope, Flow.Publisher<T>> handler) {

            return Flux.from(JdkFlowAdapter.flowPublisherToFlux(handler.apply(resolved)));
        }
    }

    /**
     * A filtered page controller resolving a fixed scope.
     */
    private static final class FilteredController
        implements ReactiveControllerFindAllFilteredProjected<Integer, TestIdentifiable<Integer>, Summary> {

        /** The input port. */
        private final ReactiveInputPortFindAllFilteredProjected<Integer, TestIdentifiable<Integer>, Summary> input;

        /** The scope every request resolves. */
        private final OwnershipScope resolved;

        FilteredController(
            final ReactiveInputPortFindAllFilteredProjected<Integer, TestIdentifiable<Integer>, Summary> inputPort,
            final OwnershipScope scope) {

            this.input = inputPort;
            this.resolved = scope;
        }

        @Override
        public
            ReactiveInputPortFindAllFilteredProjected<Integer, TestIdentifiable<Integer>, Summary>
            getReactiveInputPortFindAllFilteredProjected() {

            return input;
        }

        @Override
        public <T> Flux<T> around(final Function<OwnershipScope, Flow.Publisher<T>> handler) {

            return Flux.from(JdkFlowAdapter.flowPublisherToFlux(handler.apply(resolved)));
        }
    }

    /**
     * An output port answering every page with one page and remembering the scopes it was asked in.
     *
     * @param page   the page every call answers.
     * @param scopes the list the scope of each call is appended to.
     */
    private record FixedPagePort(Page<Summary> page, List<OwnershipScope> scopes)
        implements ReactiveOutputPortFindAllFilteredProjected<Integer, TestIdentifiable<Integer>, Summary> {

        @Override
        public Flow.Publisher<Page<Summary>> findAllProjected(
            final OwnershipScope scope, final FindAllQuery<TestIdentifiable<Integer>> query) {

            scopes.add(scope);
            return JdkFlowAdapter.publisherToFlowPublisher(Mono.just(page));
        }

        @Override
        public Flow.Publisher<Page<Summary>> findAllProjected(
            final OwnershipScope scope, final FilterRequest filter,
            final FindAllQuery<TestIdentifiable<Integer>> query) {

            scopes.add(scope);
            return JdkFlowAdapter.publisherToFlowPublisher(Mono.just(page));
        }
    }

    /**
     * Minimal projection record.
     *
     * @param id The entity identifier.
     */
    private record Summary(Integer id) implements Projection<TestIdentifiable<Integer>> {

        // One-leaf scalar projection — no behaviour.
    }
}
