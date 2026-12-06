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

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A pooled connection routed to a tenant's schema, which puts the default schema back when it is closed.
 *
 * <p>
 * Closing the connection puts the default schema back and returns it to the pool; if putting it back fails, the
 * physical connection is aborted instead, so the pool never lends a connection still on one tenant's schema. Every
 * other method is forwarded to the pooled connection unchanged. Closing twice closes once.
 * </p>
 *
 * {@snippet :
 *
 * Connection routed = RoutedConnection.around(pooled, "acme", "public");
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantSchemaDataSource
 * @since  0.9.0
 */
final class RoutedConnection implements InvocationHandler {

    /** The name of the method returning the connection to the pool. */
    private static final String CLOSE_METHOD = "close";

    /** The name of the method exposing the wrapped connection. */
    private static final String UNWRAP_METHOD = "unwrap";

    /** The connection the pool lent. */
    private final Connection pooled;

    /** Whether its schema was switched to a tenant's, and so must be put back. */
    private final boolean routed;

    /** The schema it rests on. */
    private final String defaultSchema;

    /** Whether it has been closed. */
    private final AtomicBoolean closed = new AtomicBoolean();

    private RoutedConnection(final Connection pooledConnection, final boolean routedToTenant, final String schema) {

        this.pooled = pooledConnection;
        this.routed = routedToTenant;
        this.defaultSchema = schema;
    }

    /**
     * Wraps a pooled connection.
     *
     * @param  pooled        the connection the pool lent.
     * @param  tenantSchema  the schema it was switched to, {@code null} when it stayed on the default schema.
     * @param  defaultSchema the schema it is put back on when closed.
     * @return               the connection the application borrows.
     */
    // The proxy implements the JDBC interface, which the JDBC driver's own loader sees: this class's loader is the
    // one that can see both it and the handler.
    @SuppressWarnings("PMD.UseProperClassLoader")
    static Connection around(final Connection pooled, final @Nullable String tenantSchema, final String defaultSchema) {

        return (Connection) Proxy.newProxyInstance(RoutedConnection.class.getClassLoader(), new Class<?>[] {
            Connection.class
        }, new RoutedConnection(pooled, tenantSchema != null, defaultSchema));
    }

    @Override
    public @Nullable Object invoke(final Object proxy, final Method method, final @Nullable Object[] arguments)
        throws Throwable {

        if (CLOSE_METHOD.equals(method.getName()) && method.getParameterCount() == 0) {

            if (closed.compareAndSet(false, true)) {

                release();
            }
            return null;
        }

        if (UNWRAP_METHOD.equals(method.getName()) && arguments != null && arguments[0] == Connection.class) {

            return proxy;
        }

        try {

            return method.invoke(pooled, arguments);
        } catch (final InvocationTargetException failure) {

            throw failure.getCause();
        }
    }

    private void release() throws SQLException {

        if (routed) {

            try {

                pooled.setSchema(defaultSchema);
            } catch (final SQLException failure) {

                discard(pooled, failure);
                return;
            }
        }
        pooled.close();
    }

    /**
     * Aborts a connection that must not return to the pool, because its schema cannot be selected or put back.
     *
     * @param connection the connection to abort.
     * @param cause      why it cannot be used again.
     */
    static void discard(final Connection connection, final SQLException cause) {

        try {

            connection.abort(Runnable::run);
        } catch (final SQLException abortFailure) {

            cause.addSuppressed(abortFailure);
        }
        final Logger log = LoggerFactory.getLogger(RoutedConnection.class);

        if (log.isWarnEnabled()) {

            log.warn("A connection could not be returned to the default schema and was discarded", cause);
        }
    }
}
