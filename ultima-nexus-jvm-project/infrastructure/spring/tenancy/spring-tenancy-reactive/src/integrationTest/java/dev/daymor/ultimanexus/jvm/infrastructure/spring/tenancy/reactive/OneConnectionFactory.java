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
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryMetadata;
import org.jspecify.annotations.Nullable;
import org.reactivestreams.Publisher;
import reactor.core.publisher.Mono;

/**
 * A pool of exactly one physical connection: closing a lent connection returns it instead of closing it, so the next
 * checkout is the same connection and any state one checkout left on it is seen by the next.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class OneConnectionFactory implements ConnectionFactory, InvocationHandler {

    /** The methods that give the connection back instead of closing it. */
    private static final Set<String> RETURNING = Set.of("close");

    /** The factory opening the physical connection. */
    private final ConnectionFactory opener;

    /** The one physical connection, opened on first use. */
    private final AtomicReference<Connection> shared = new AtomicReference<>();

    OneConnectionFactory(final ConnectionFactory physicalFactory) {

        this.opener = physicalFactory;
    }

    @Override
    public Publisher<? extends Connection> create() {

        return Mono.defer(() -> {

            final Connection open = shared.get();

            if (open != null) {

                return Mono.just(lend());
            }
            return Mono.from(opener.create()).doOnNext(shared::set).map(connection -> lend());
        });
    }

    void closePhysical() {

        final Connection open = shared.get();

        if (open != null) {

            Mono.from(open.close()).block();
        }
    }

    @Override
    public ConnectionFactoryMetadata getMetadata() {

        return opener.getMetadata();
    }

    @Override
    public @Nullable Object invoke(final Object proxy, final Method method, final @Nullable Object[] arguments)
        throws Throwable {

        if (RETURNING.contains(method.getName())) {

            return Mono.empty();
        }

        try {

            return method.invoke(shared.get(), arguments);
        } catch (final InvocationTargetException failure) {

            throw failure.getCause();
        }
    }

    @SuppressWarnings("PMD.UseProperClassLoader")
    private Connection lend() {

        return (Connection) Proxy.newProxyInstance(OneConnectionFactory.class.getClassLoader(), new Class<?>[] {
            Connection.class
        }, this);
    }
}
