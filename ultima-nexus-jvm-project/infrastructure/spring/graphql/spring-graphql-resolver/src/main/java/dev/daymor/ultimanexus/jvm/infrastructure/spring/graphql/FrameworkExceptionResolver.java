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

import graphql.ErrorClassification;
import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import org.jspecify.annotations.Nullable;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.graphql.execution.ErrorType;

import dev.daymor.ultimanexus.jvm.application.contract.graphql.GraphQlError;
import dev.daymor.ultimanexus.jvm.application.contract.graphql.GraphQlErrorType;

/**
 * Reports a framework exception raised inside a resolver as a
 * classified GraphQL error.
 *
 * <p>
 * Without this, every framework exception surfaces as the engine's
 * default {@code INTERNAL_ERROR} with a generic message, so a client
 * cannot tell a missing entity from a genuine server fault. Registering
 * one resolver for the whole application means each generated resolver
 * stays free of error-handling code.
 * </p>
 *
 * <p>
 * This covers exceptions thrown while fetching a field. A failure
 * signalled after a subscription's publisher has been handed to the
 * transport is outside a data fetcher and is reported by
 * {@link SubscriptionErrorResolver} instead.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * DataFetcherExceptionResolver frameworkExceptionResolver() {
 *
 *     return new FrameworkExceptionResolver();
 * }
 * }
 *
 * <p>
 * Sanitizing happens in {@link GraphQlErrorMapper}: only a recognised
 * framework exception keeps its own message, so an unexpected throwable
 * can never carry internal detail into the response.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    GraphQlErrorMapper
 * @since  0.9.0
 */
public class FrameworkExceptionResolver extends DataFetcherExceptionResolverAdapter {

    @Override
    protected @Nullable
        GraphQLError resolveToSingleError(final Throwable exception, final DataFetchingEnvironment environment) {

        final GraphQlError error = GraphQlErrorMapper.toError(exception);
        return GraphqlErrorBuilder.newError(environment)
            .errorType(errorTypeOf(error.type()))
            .message(error.message())
            .extensions(error.extensions())
            .build();
    }

    /**
     * Maps the neutral classification onto the engine's own error
     * classification.
     *
     * <p>
     * A conflict and an unavailable dependency have no counterpart among
     * the engine's built-in types. Each is reported under its own name
     * rather than folded into {@code INTERNAL_ERROR}: a stale version or a
     * rejected transition is something the caller can correct and retry, a
     * failed dependency something it can retry unchanged, whereas an
     * internal error is neither.
     * </p>
     *
     * @param  type the neutral classification.
     * @return      the engine error classification to report.
     */
    protected static ErrorClassification errorTypeOf(final GraphQlErrorType type) {

        return switch (type) {

            case BAD_REQUEST -> ErrorType.BAD_REQUEST;
            case UNAUTHORIZED -> ErrorType.UNAUTHORIZED;
            case FORBIDDEN -> ErrorType.FORBIDDEN;
            case NOT_FOUND -> ErrorType.NOT_FOUND;
            case CONFLICT -> FrameworkErrorType.CONFLICT;
            case UNAVAILABLE -> FrameworkErrorType.UNAVAILABLE;
            case INTERNAL_ERROR -> ErrorType.INTERNAL_ERROR;
        };
    }

    /**
     * The engine classifications the framework reports beyond the built-in
     * set.
     *
     * <p>
     * Spring for GraphQL's {@code ErrorType} offers neither a conflict nor
     * an unavailable-dependency constant, and {@code ErrorClassification} is
     * the documented extension point for a category an application needs
     * beyond the built-in set.
     * </p>
     *
     * {@snippet :
     *
     * ErrorClassification type = FrameworkErrorType.UNAVAILABLE;
     * }
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum FrameworkErrorType implements ErrorClassification {

        /** The write conflicted with the entity's current state. */
        CONFLICT,

        /** A service the request depends on failed; the request may be retried unchanged. */
        UNAVAILABLE
    }
}
