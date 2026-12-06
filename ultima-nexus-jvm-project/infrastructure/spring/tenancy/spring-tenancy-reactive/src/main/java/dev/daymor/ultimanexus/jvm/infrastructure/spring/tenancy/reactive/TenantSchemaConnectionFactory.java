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

import java.util.Locale;
import java.util.Objects;
import java.util.function.Supplier;

import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryMetadata;
import io.r2dbc.spi.Wrapped;
import org.jspecify.annotations.Nullable;
import org.reactivestreams.Publisher;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;
import reactor.util.context.ContextView;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantSchemaName;

/**
 * A {@link ConnectionFactory} that routes each connection it hands out to the schema of the tenant the subscribing
 * pipeline carries: the schema-per-tenant isolation of the R2DBC stack.
 *
 * <p>
 * The tenant is read where the connection is requested: from the Reactor context under
 * {@link TenantPropagation#CONTEXT_KEY}, else from the thread-confined tenant seam. Before the connection is handed
 * out its {@code search_path} is set with {@code SELECT set_config('search_path', $1, false)}, the tenant bound as a
 * parameter, never concatenated into SQL, after {@link TenantSchemaName} validated it; when it is closed the
 * {@code search_path} is put back on the default schema. If putting it back fails, the physical connection behind
 * the pool is closed so the pool never lends it to another tenant. With no tenant bound the connection stays on the
 * default schema, where the migrations and the framework's own tables live.
 * </p>
 *
 * <p>
 * Only PostgreSQL is supported: schemas of other databases are not selected by a session setting this factory can
 * set, and {@link #of(ConnectionFactory, Supplier, String)} refuses them. The factory wraps the application's
 * connection factory <em>outside</em> its pool, so the schema is selected on every checkout, not once per physical
 * connection.
 * </p>
 *
 * {@snippet :
 *
 * ConnectionFactory routed = TenantSchemaConnectionFactory.of(pool, tenantContext::getCurrentTenantId, "public");
 *
 * Mono<String> schema = Mono.usingWhen(routed.create(), connection -> currentSchema(connection), Connection::close);
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantSchemaName
 * @since  0.9.0
 */
public final class TenantSchemaConnectionFactory implements ConnectionFactory, Wrapped<ConnectionFactory>, Disposable {

    /** The name PostgreSQL's driver reports as its product. */
    private static final String POSTGRESQL = "postgres";

    /** The wrapped, pooled connection factory. */
    private final ConnectionFactory delegate;

    /** Reads the tenant bound to the subscribing thread, when the pipeline's context carries none. */
    private final Supplier<@Nullable String> threadTenant;

    /** The schema a connection rests on. */
    private final String defaultSchema;

    private TenantSchemaConnectionFactory(
        final ConnectionFactory delegate, final Supplier<@Nullable String> threadTenant, final String defaultSchema) {

        this.delegate = delegate;
        this.threadTenant = threadTenant;
        this.defaultSchema = defaultSchema;
    }

    /**
     * Wraps a connection factory so each connection it hands out is routed to the tenant's schema.
     *
     * @param  delegate              the application's connection factory, normally its pool.
     * @param  threadTenant          reads the tenant bound to the subscribing thread.
     * @param  defaultSchema         the schema a connection is reset to on release, and the one no tenant may select.
     * @return                       the routing connection factory.
     * @throws IllegalStateException when the connection factory is not PostgreSQL's.
     */
    public static TenantSchemaConnectionFactory of(
        final ConnectionFactory delegate, final Supplier<@Nullable String> threadTenant, final String defaultSchema) {

        Objects.requireNonNull(delegate, "delegate");
        final ConnectionFactoryMetadata metadata = delegate.getMetadata();

        if (!metadata.getName().toLowerCase(Locale.ROOT).contains(POSTGRESQL)) {

            throw new IllegalStateException("ultima-nexus.tenancy.strategy=SCHEMA selects the tenant's schema "
                + "through PostgreSQL's search_path, but the R2DBC connection factory is "
                + metadata.getName()
                + ". Use PostgreSQL, or the ROW_LEVEL strategy.");
        }
        return new TenantSchemaConnectionFactory(delegate, Objects.requireNonNull(threadTenant, "threadTenant"),
            Objects.requireNonNull(defaultSchema, "defaultSchema"));
    }

    @Override
    public Publisher<? extends Connection> create() {

        return Mono.<Connection>deferContextual(context -> {

            final String schema = schemaOf(context);

            if (schema == null) {

                return Mono.from(delegate.create());
            }
            return Mono.from(delegate.create()).flatMap(connection -> select(connection, schema));
        });
    }

    @Override
    public ConnectionFactoryMetadata getMetadata() {

        return delegate.getMetadata();
    }

    @Override
    public ConnectionFactory unwrap() {

        return delegate;
    }

    // The application's pool is a bean with a destroy method (dispose): replacing it by this factory must keep the
    // pool closing with the context.
    @Override
    public void dispose() {

        if (delegate instanceof final Disposable disposable) {

            disposable.dispose();
        }
    }

    @Override
    public boolean isDisposed() {

        return delegate instanceof final Disposable disposable && disposable.isDisposed();
    }

    // Validated before a connection is requested, so a refused identifier costs the pool nothing.
    private @Nullable String schemaOf(final ContextView context) {

        final String carried
            = context.<Object>getOrEmpty(TenantPropagation.CONTEXT_KEY).map(Object::toString).orElse(null);
        final String bound;

        if (carried == null || carried.isBlank()) {

            bound = threadTenant.get();
        } else {

            bound = carried;
        }

        if (bound == null || bound.isBlank()) {

            return null;
        }
        return TenantSchemaName.of(bound, defaultSchema);
    }

    private Mono<Connection> select(final Connection connection, final String schema) {

        return RoutedConnection.selectSchema(connection, schema)
            .thenReturn(RoutedConnection.around(connection, defaultSchema))
            .onErrorResume(failure -> RoutedConnection.discard(connection).then(Mono.error(failure)));
    }
}
