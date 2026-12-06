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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicBoolean;

import io.r2dbc.spi.Connection;
import io.r2dbc.spi.Wrapped;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * A pooled R2DBC connection routed to a tenant's schema, which puts the default schema back when it is closed.
 *
 * <p>
 * Closing the connection puts the default schema back, with the schema bound as a parameter of
 * {@code SELECT set_config('search_path', $1, false)}, and returns it to the pool; if putting it back fails, the
 * physical connection behind the pool is closed instead, so the pool never lends a connection still on one tenant's
 * schema. Every other method is forwarded to the pooled connection unchanged. Closing twice closes once.
 * </p>
 *
 * {@snippet :
 *
 * Mono<Connection> routed
 *     = RoutedConnection.selectSchema(pooled, "acme").thenReturn(RoutedConnection.around(pooled, "public"));
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantSchemaConnectionFactory
 * @since  0.9.0
 */
final class RoutedConnection implements InvocationHandler {

    /** Sets the session's schema search path from a bound parameter. */
    private static final String SET_SEARCH_PATH = "SELECT set_config('search_path', $1, false)";

    /** The name of the method returning the connection to the pool. */
    private static final String CLOSE_METHOD = "close";

    /** The name of the method exposing the wrapped connection. */
    private static final String UNWRAP_METHOD = "unwrap";

    /** The connection the pool lent. */
    private final Connection pooled;

    /** The schema it is put back on when closed. */
    private final String defaultSchema;

    /** Whether it has been closed. */
    private final AtomicBoolean closed = new AtomicBoolean();

    private RoutedConnection(final Connection pooledConnection, final String schema) {

        this.pooled = pooledConnection;
        this.defaultSchema = schema;
    }

    /**
     * Wraps a pooled connection already switched to a tenant's schema.
     *
     * @param  pooled        the connection the pool lent.
     * @param  defaultSchema the schema it is put back on when closed.
     * @return               the connection the application borrows.
     */
    // The proxy implements the R2DBC interface, which this module's loader sees together with the handler.
    @SuppressWarnings("PMD.UseProperClassLoader")
    static Connection around(final Connection pooled, final String defaultSchema) {

        return (Connection) Proxy.newProxyInstance(RoutedConnection.class.getClassLoader(), new Class<?>[] {
            Connection.class, Wrapped.class
        }, new RoutedConnection(pooled, defaultSchema));
    }

    /**
     * Selects the schema of a connection.
     *
     * @param  connection the connection.
     * @param  schema     the schema, bound as a parameter, never concatenated into the statement.
     * @return            a publisher completing when the schema is selected.
     */
    static Mono<Void> selectSchema(final Connection connection, final String schema) {

        return Flux.from(connection.createStatement(SET_SEARCH_PATH).bind(0, schema).execute())
            .flatMap(result -> result.map((row, metadata) -> 1))
            .then();
    }

    /**
     * Closes the physical connection behind a pooled one, so the pool never lends it again: a connection whose schema
     * cannot be selected or put back would carry one tenant's schema into the next checkout.
     *
     * @param  connection the pooled connection.
     * @return            a publisher completing when the connection is gone; a failure to close is swallowed.
     */
    static Mono<Void> discard(final Connection connection) {

        final Connection physical;
        final boolean wrapping;

        if (connection instanceof final Wrapped<?> wrapped && wrapped.unwrap() instanceof final Connection raw) {

            physical = raw;
            wrapping = true;
        } else {

            physical = connection;
            wrapping = false;
        }
        final Mono<Void> closePhysical = Mono.from(physical.close()).onErrorResume(ignored -> Mono.empty());

        if (!wrapping) {

            return closePhysical;
        }
        return closePhysical
            .then(Mono.defer(() -> Mono.from(connection.close()).onErrorResume(ignored -> Mono.empty())));
    }

    @Override
    public @Nullable Object invoke(final Object proxy, final Method method, final @Nullable Object[] arguments)
        throws Throwable {

        final String name = method.getName();
        final Object answer;

        if (CLOSE_METHOD.equals(name) && method.getParameterCount() == 0) {

            answer = closeOnce();
        } else if (UNWRAP_METHOD.equals(name)) {

            answer = unwrapped(method, arguments);
        } else {

            try {

                answer = method.invoke(pooled, arguments);
            } catch (final InvocationTargetException failure) {

                throw failure.getCause();
            }
        }
        return answer;
    }

    private Mono<Void> closeOnce() {

        if (closed.compareAndSet(false, true)) {

            return release();
        }
        return Mono.empty();
    }

    private Mono<Void> release() {

        return selectSchema(pooled, defaultSchema).then(Mono.defer(() -> Mono.from(pooled.close())))
            .onErrorResume(failure -> discard(pooled));
    }

    private Object unwrapped(final Method method, final @Nullable Object... arguments) {

        if (method.getParameterCount() == 0) {

            return pooled;
        }

        if (arguments != null && arguments[0] instanceof final Class<?> type && type.isInstance(pooled)) {

            return pooled;
        }
        throw new IllegalArgumentException("The connection cannot be unwrapped to the requested type");
    }
}
