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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.pagination;

import java.lang.reflect.Method;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.Base64CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.pagination.PaginationProperties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactivePageRequestArgumentResolver}, the WebFlux peer
 * of the servlet page-request resolver.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactivePageRequestArgumentResolverTest {

    /** The largest page the configuration permits. */
    private static final int MAX_SIZE = 100;

    /** The page size a request that names none receives. */
    private static final int DEFAULT_SIZE = 10;

    /** The path every scenario requests. */
    private static final String PATH = "/items";

    /** The page number the offset scenario asks for. */
    private static final long REQUESTED_PAGE = 3L;

    /** The page size the offset scenario asks for. */
    private static final int REQUESTED_SIZE = 25;

    /** A page size far beyond the configured maximum. */
    private static final String OVERSIZED = "5000";

    /** The resolver under test. */
    private final ReactivePageRequestArgumentResolver resolver = new ReactivePageRequestArgumentResolver(
        new PaginationProperties(DEFAULT_SIZE, MAX_SIZE, true), new Base64CursorEncoder());

    @Test
    void shouldSupportOnlyTheFindAllQueryParameter() throws NoSuchMethodException {

        assertThat(resolver.supportsParameter(queryParameter())).isTrue();
    }

    @Test
    void shouldBindTheOffsetPageWhenPageAndSizeAreSupplied() throws NoSuchMethodException {

        // Arrange
        final MockServerWebExchange exchange = MockServerWebExchange
            .from(MockServerHttpRequest.get(PATH + "?page=" + REQUESTED_PAGE + "&size=" + REQUESTED_SIZE).build());

        // Act
        final FindAllQuery<?> query = resolve(exchange);

        // Assert
        assertThat(query.request()).isInstanceOfSatisfying(OffsetPageRequest.class, request -> {

            assertThat(request.page()).isEqualTo(REQUESTED_PAGE);
            assertThat(request.size()).isEqualTo(REQUESTED_SIZE);
        });
    }

    @Test
    void shouldClampTheSizeToTheConfiguredMaximum() throws NoSuchMethodException {

        // Arrange — a caller asking for more rows than the configuration permits.
        final MockServerWebExchange exchange
            = MockServerWebExchange.from(MockServerHttpRequest.get(PATH + "?size=" + OVERSIZED).build());

        // Act
        final FindAllQuery<?> query = resolve(exchange);

        // Assert
        assertThat(query.request().size()).as("an oversized page must be clamped, not honoured").isEqualTo(MAX_SIZE);
    }

    @Test
    void shouldBindCursorModeWhenTheCursorFlagIsSet() throws NoSuchMethodException {

        // Arrange
        final MockServerWebExchange exchange
            = MockServerWebExchange.from(MockServerHttpRequest.get(PATH + "?cursor=true").build());

        // Act
        final FindAllQuery<?> query = resolve(exchange);

        // Assert
        assertThat(query.request()).isInstanceOf(CursorPageRequest.class);
        assertThat(query.request().mode()).isEqualTo(PageRequest.Mode.CURSOR_NEXT);
    }

    @Test
    void shouldBindTheSortDirectivesFromRepeatedSortParameters() throws NoSuchMethodException {

        // Arrange
        final MockServerWebExchange exchange = MockServerWebExchange
            .from(MockServerHttpRequest.get(PATH + "?sort=name,asc&sort=createdAt,desc").build());

        // Act
        final FindAllQuery<?> query = resolve(exchange);

        // Assert
        assertThat(query.order().sorts()).as("both directives bind, in request order").hasSize(2);
        assertThat(query.order().sorts().get(0).property()).isEqualTo("name");
        assertThat(query.order().sorts().get(0).isAscending()).isTrue();
        assertThat(query.order().sorts().get(1).property()).isEqualTo("createdAt");
        assertThat(query.order().sorts().get(1).isAscending()).isFalse();
    }

    private FindAllQuery<?> resolve(final MockServerWebExchange exchange) throws NoSuchMethodException {

        final Mono<Object> resolved = resolver.resolveArgument(queryParameter(), null, exchange);
        StepVerifier.create(resolved).expectNextCount(1).verifyComplete();
        return (FindAllQuery<?>) resolved.block();
    }

    private static MethodParameter queryParameter() throws NoSuchMethodException {

        final Method handler = Handler.class.getDeclaredMethod("findAll", FindAllQuery.class);
        return new MethodParameter(handler, 0);
    }

    /** A stand-in controller whose one handler declares the parameter under test. */
    private static final class Handler {

        void findAll(final FindAllQuery<Object> query) {

            // The resolver is tested against this signature; the body is never run.
        }
    }
}
