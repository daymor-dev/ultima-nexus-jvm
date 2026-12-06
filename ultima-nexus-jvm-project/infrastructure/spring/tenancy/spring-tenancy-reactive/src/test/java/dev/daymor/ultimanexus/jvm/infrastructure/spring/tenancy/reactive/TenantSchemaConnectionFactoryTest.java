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

import java.util.concurrent.atomic.AtomicInteger;

import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryMetadata;
import org.junit.jupiter.api.Test;
import org.reactivestreams.Publisher;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidTenantException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link TenantSchemaConnectionFactory}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantSchemaConnectionFactoryTest {

    /** The schema a connection rests on. */
    private static final String DEFAULT_SCHEMA = "app";

    /** The product name PostgreSQL's driver reports. */
    private static final String POSTGRESQL = "PostgreSQL";

    /** The tenant of the pipeline's context. */
    private static final String ACME = "acme";

    /** The tenant of the calling thread. */
    private static final String GLOBEX = "globex";

    /** The connection the pool hands out. */
    private final FakeConnection pooled = FakeConnection.plain();

    /** How many connections were requested of the pool. */
    private final AtomicInteger requests = new AtomicInteger();

    /** The tenant a thread has bound, for the tests that do not use the context. */
    private String threadTenant = "";

    private TenantSchemaConnectionFactory routed(final Connection lent) {

        final ConnectionFactoryMetadata metadata = () -> POSTGRESQL;
        final ConnectionFactory pool = new ConnectionFactory() {

            @Override
            public Publisher<? extends Connection> create() {

                requests.incrementAndGet();
                return Mono.just(lent);
            }

            @Override
            public ConnectionFactoryMetadata getMetadata() {

                return metadata;
            }
        };
        return TenantSchemaConnectionFactory.of(pool, () -> threadTenant, DEFAULT_SCHEMA);
    }

    private Connection lend(final TenantSchemaConnectionFactory factory, final String tenant) {

        return Mono.from(factory.create())
            .contextWrite(context -> context.put(TenantPropagation.CONTEXT_KEY, tenant))
            .block();
    }

    @Test
    void shouldSelectContextTenantsSchemaThroughBoundParameter() {

        final Connection lent = lend(routed(pooled.connection()), ACME);

        assertThat(lent).isNotNull();
        assertThat(pooled.schemas()).containsExactly(ACME);
        assertThat(pooled.closes()).isZero();
    }

    @Test
    void shouldPutDefaultSchemaBackThenReturnConnectionOnceWhenClosedTwice() {

        final Connection lent = lend(routed(pooled.connection()), ACME);

        Mono.from(lent.close()).block();
        Mono.from(lent.close()).block();

        assertThat(pooled.schemas()).containsExactly(ACME, DEFAULT_SCHEMA);
        assertThat(pooled.closes()).isOne();
    }

    @Test
    void shouldUseThreadsTenantWhenContextCarriesNone() {

        threadTenant = GLOBEX;

        Mono.from(routed(pooled.connection()).create()).block();

        assertThat(pooled.schemas()).containsExactly(GLOBEX);
    }

    @Test
    void shouldLeaveDefaultSchemaAloneWhenNoTenantIsBound() {

        final Connection plain = pooled.connection();

        final Connection lent = Mono.from(routed(plain).create()).block();

        assertThat(lent).isSameAs(plain);
        assertThat(pooled.statements()).isZero();
    }

    @Test
    void shouldRefuseTenantNamingSharedSchemaBeforeConnectionIsRequested() {

        final Mono<? extends Connection> create = Mono.from(routed(pooled.connection()).create())
            .contextWrite(context -> context.put(TenantPropagation.CONTEXT_KEY, "public"));

        assertThatThrownBy(create::block).isInstanceOf(InvalidTenantException.class);
        assertThat(requests).hasValue(0);
    }

    @Test
    void shouldCloseConnectionThatCannotBeResetPhysicallyInsteadOfReturningIt() {

        final FakeConnection raw = FakeConnection.plain();
        final FakeConnection wrapped = FakeConnection.pooledFailingAfterFirstChange(raw.connection());
        final Connection lent = lend(routed(wrapped.connection()), ACME);

        Mono.from(lent.close()).block();

        assertThat(raw.closes()).as("the physical connection is closed, so the pool cannot lend it again").isOne();
    }

    @Test
    void shouldRefuseFactoryOfAnotherDatabaseWithClearMessage() {

        final ConnectionFactoryMetadata metadata = () -> "H2";
        final ConnectionFactory other = new ConnectionFactory() {

            @Override
            public Publisher<? extends Connection> create() {

                return Mono.empty();
            }

            @Override
            public ConnectionFactoryMetadata getMetadata() {

                return metadata;
            }
        };

        assertThatThrownBy(() -> TenantSchemaConnectionFactory.of(other, () -> null, DEFAULT_SCHEMA))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining(POSTGRESQL)
            .hasMessageContaining("H2");
    }
}
