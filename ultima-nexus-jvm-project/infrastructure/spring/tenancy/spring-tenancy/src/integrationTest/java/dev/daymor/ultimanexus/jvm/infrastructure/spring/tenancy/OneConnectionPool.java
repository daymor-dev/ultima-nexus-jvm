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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy;

import java.io.PrintWriter;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;

import javax.sql.DataSource;

import org.jspecify.annotations.Nullable;

/**
 * A pool of exactly one physical connection: closing a lent connection returns it instead of closing it, so the
 * next checkout is the same connection and any state one checkout left on it is seen by the next.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class OneConnectionPool implements DataSource, InvocationHandler {

    /** The methods that give the connection back instead of closing it. */
    private static final Set<String> RETURNING = Set.of("close", "abort");

    /** The only physical connection. */
    private final Connection connection;

    /** Whether the connection is currently lent. */
    private final AtomicBoolean lent = new AtomicBoolean();

    OneConnectionPool(final Connection physicalConnection) {

        this.connection = physicalConnection;
    }

    Connection physical() {

        return connection;
    }

    boolean checkedOut() {

        return lent.get();
    }

    @Override
    @SuppressWarnings("PMD.UseProperClassLoader")
    public Connection getConnection() throws SQLException {

        if (!lent.compareAndSet(false, true)) {

            throw new SQLException("The pool of one connection is exhausted");
        }
        return (Connection) Proxy.newProxyInstance(OneConnectionPool.class.getClassLoader(), new Class<?>[] {
            Connection.class
        }, this);
    }

    @Override
    public Connection getConnection(final String username, final String password) throws SQLException {

        return getConnection();
    }

    @Override
    public @Nullable PrintWriter getLogWriter() {

        return null;
    }

    @Override
    public void setLogWriter(final PrintWriter out) {

        // Not used
    }

    @Override
    public void setLoginTimeout(final int seconds) {

        // Not used
    }

    @Override
    public int getLoginTimeout() {

        return 0;
    }

    @Override
    public Logger getParentLogger() {

        return Logger.getGlobal();
    }

    @Override
    public <T> T unwrap(final Class<T> type) throws SQLException {

        throw new SQLException("Not a wrapper");
    }

    @Override
    public boolean isWrapperFor(final Class<?> type) {

        return false;
    }

    @Override
    public @Nullable Object invoke(final Object proxy, final Method method, final @Nullable Object[] arguments)
        throws Throwable {

        if (RETURNING.contains(method.getName())) {

            lent.set(false);
            return null;
        }

        try {

            return method.invoke(connection, arguments);
        } catch (final InvocationTargetException failure) {

            throw failure.getCause();
        }
    }
}
