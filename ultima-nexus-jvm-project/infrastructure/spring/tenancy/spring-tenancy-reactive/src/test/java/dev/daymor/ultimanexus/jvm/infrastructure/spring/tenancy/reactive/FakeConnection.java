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
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import io.r2dbc.spi.Connection;
import io.r2dbc.spi.Result;
import io.r2dbc.spi.Statement;
import io.r2dbc.spi.Wrapped;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * A database connection for a unit test: it records the schemas it is switched to and how often it is closed, and can
 * be told to fail every schema change after the first.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FakeConnection implements InvocationHandler {

    /** The statement every schema change runs. */
    static final String SET_SEARCH_PATH = "SELECT set_config('search_path', $1, false)";

    /** The method of a result mapping its rows. */
    private static final String MAP = "map";

    /** The schemas the connection was set to, in order. */
    private final List<Object> boundSchemas = new ArrayList<>();

    /** How often the connection was closed. */
    private final AtomicInteger closeCount = new AtomicInteger();

    /** How many statements were created. */
    private final AtomicInteger statementCount = new AtomicInteger();

    /** Whether every schema change after the first fails. */
    private final boolean failingAfterFirstChange;

    /** The connection a wrapped one exposes, {@code null} for a plain connection. */
    private final @Nullable Connection physical;

    private FakeConnection(final boolean failAfterFirst, final @Nullable Connection physicalConnection) {

        this.failingAfterFirstChange = failAfterFirst;
        this.physical = physicalConnection;
    }

    /**
     * Creates a connection that accepts every schema change.
     *
     * @return the handler recording the connection's use.
     */
    static FakeConnection plain() {

        return new FakeConnection(false, null);
    }

    /**
     * Creates a pooled connection, wrapping a physical one, whose schema changes fail after the first.
     *
     * @param  physical the physical connection behind the pooled one.
     * @return          the handler recording the connection's use.
     */
    static FakeConnection pooledFailingAfterFirstChange(final Connection physical) {

        return new FakeConnection(true, physical);
    }

    /**
     * Returns the connection to hand to the code under test.
     *
     * @return a proxy implementing {@link Connection}, and {@link Wrapped} when it wraps a physical one.
     */
    @SuppressWarnings("PMD.UseProperClassLoader")
    Connection connection() {

        final Class<?>[] interfaces;

        if (physical == null) {

            interfaces = new Class<?>[] {
                Connection.class
            };
        } else {

            interfaces = new Class<?>[] {
                Connection.class, Wrapped.class
            };
        }
        return (Connection) Proxy.newProxyInstance(FakeConnection.class.getClassLoader(), interfaces, this);
    }

    List<Object> schemas() {

        return List.copyOf(boundSchemas);
    }

    int closes() {

        return closeCount.get();
    }

    int statements() {

        return statementCount.get();
    }

    @Override
    public @Nullable Object invoke(final Object proxy, final Method method, final @Nullable Object[] arguments) {

        return switch (method.getName()) {

            case "close" -> {

                closeCount.incrementAndGet();
                yield Mono.empty();
            }
            case "createStatement" -> {

                statementCount.incrementAndGet();
                yield statement();
            }
            case "unwrap" -> physical;
            default -> throw new UnsupportedOperationException(method.getName());
        };
    }

    @SuppressWarnings("PMD.UseProperClassLoader")
    private Statement statement() {

        final InvocationHandler handler = (statementProxy, method, arguments) -> switch (method.getName()) {

            case "bind" -> {

                boundSchemas.add(arguments[1]);
                yield statementProxy;
            }
            case "execute" -> executed();
            default -> throw new UnsupportedOperationException(method.getName());
        };
        return (Statement) Proxy.newProxyInstance(FakeConnection.class.getClassLoader(), new Class<?>[] {
            Statement.class
        }, handler);
    }

    private Flux<Result> executed() {

        if (failingAfterFirstChange && boundSchemas.size() > 1) {

            return Flux.error(new IllegalStateException("reset failed"));
        }
        return Flux.just(result());
    }

    @SuppressWarnings("PMD.UseProperClassLoader")
    private static Result result() {

        final InvocationHandler handler = (resultProxy, method, arguments) -> {

            if (MAP.equals(method.getName())) {

                return Flux.just(1);
            }
            throw new UnsupportedOperationException(method.getName());
        };
        return (Result) Proxy.newProxyInstance(FakeConnection.class.getClassLoader(), new Class<?>[] {
            Result.class
        }, handler);
    }
}
