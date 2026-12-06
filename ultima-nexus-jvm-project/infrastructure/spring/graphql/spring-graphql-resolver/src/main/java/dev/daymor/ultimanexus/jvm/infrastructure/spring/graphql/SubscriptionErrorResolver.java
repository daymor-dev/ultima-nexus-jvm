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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.graphql;

import java.util.List;

import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import org.springframework.graphql.execution.SubscriptionExceptionResolver;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.graphql.GraphQlError;

/**
 * Reports a failure that ends a subscription stream.
 *
 * <p>
 * A subscription's failures arrive after the publisher has been handed
 * to the transport, which is past the point a
 * {@code DataFetcherExceptionResolver} can see. Without a resolver at
 * this seam, a stream that dies mid-flight closes with the engine's
 * opaque default and a subscribed client cannot tell whether its
 * subscription lapsed, was refused, or hit a server fault.
 * </p>
 *
 * <p>
 * The classification is the same one queries and mutations use, so the
 * same underlying failure reads identically whichever field raised it.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * SubscriptionExceptionResolver subscriptionErrorResolver() {
 *
 *     return new SubscriptionErrorResolver();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlErrorMapper
 * @since  0.9.0
 */
public class SubscriptionErrorResolver implements SubscriptionExceptionResolver {

    @Override
    public Mono<List<GraphQLError>> resolveException(final Throwable exception) {

        final GraphQlError error = GraphQlErrorMapper.toError(exception);
        return Mono.just(List.of(GraphqlErrorBuilder.newError()
            .errorType(FrameworkExceptionResolver.errorTypeOf(error.type()))
            .message(error.message())
            .extensions(error.extensions())
            .build()));
    }
}
