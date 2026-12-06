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

import org.springframework.core.MethodParameter;
import org.springframework.web.reactive.BindingContext;
import org.springframework.web.reactive.result.method.HandlerMethodArgumentResolver;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.pagination.PageQueryParameters;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.pagination.PageQueryParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.pagination.PaginationProperties;

/**
 * WebFlux {@link HandlerMethodArgumentResolver} that binds the framework's
 * pagination query parameters into a {@link FindAllQuery} for reactive
 * controller methods declared with a {@link FindAllQuery} parameter.
 *
 * <p>
 * The reactive peer of the servlet {@code PageRequestArgumentResolver}. It is
 * a separate class because WebFlux's resolver contract is a different
 * interface — it reads from a {@link ServerWebExchange} and returns a
 * {@link Mono} — but it is not a second implementation: the parameters and the
 * rules for reading them are the shared {@link PageQueryParser}'s, so
 * {@code ?page=&size=&sort=&total=&cursor=&after=&before=&expand=} means
 * exactly what it means on the blocking stack.
 * </p>
 *
 * <p>
 * The query parameters are already parsed and buffered on the exchange by the
 * time a handler argument is resolved, so reading them is a synchronous map
 * lookup wrapped in a {@code Mono} rather than a deferred read of the request
 * body.
 * </p>
 *
 * {@snippet :
 *
 * ReactivePageRequestArgumentResolver resolver = new ReactivePageRequestArgumentResolver(properties, cursorEncoder);
 * }
 *
 * @author Malcolm Rozé
 * @see    PageQueryParser
 * @see    FindAllQuery
 * @since  0.9.0
 */
public final class ReactivePageRequestArgumentResolver implements HandlerMethodArgumentResolver {

    /** The shared parameter-parsing rules. */
    private final PageQueryParser parser;

    /**
     * Creates a resolver using the given runtime configuration and cursor
     * encoder.
     *
     * @param properties    The pagination configuration.
     * @param cursorEncoder The cursor encoder.
     */
    public ReactivePageRequestArgumentResolver(
        final PaginationProperties properties, final CursorEncoder cursorEncoder) {

        this.parser = new PageQueryParser(properties, cursorEncoder);
    }

    @Override
    public boolean supportsParameter(final MethodParameter parameter) {

        return FindAllQuery.class.equals(parameter.getParameterType());
    }

    @Override
    public Mono<Object> resolveArgument(
        final MethodParameter parameter, final BindingContext bindingContext, final ServerWebExchange exchange) {

        final PageQueryParameters parameters
            = PageQueryParameters.ofMultiValueMap(exchange.getRequest().getQueryParams());

        return Mono.just(parser.parse(parameters));
    }
}
