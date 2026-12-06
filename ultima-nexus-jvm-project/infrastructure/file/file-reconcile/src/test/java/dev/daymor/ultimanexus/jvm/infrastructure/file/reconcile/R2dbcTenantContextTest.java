/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import io.r2dbc.h2.H2ConnectionConfiguration;
import io.r2dbc.h2.H2ConnectionFactory;
import io.r2dbc.h2.H2ConnectionOption;
import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryMetadata;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.reactivestreams.Publisher;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileKeyTable;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for how {@link R2dbcStoredFileReferences} hands the tenant bound to the calling thread to the pipeline
 * of each query: the connection factory below selects a tenant's schema from that pipeline's context.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcTenantContextTest {

    /** The table every probe reads. */
    private static final FileKeyTable FILES = new FileKeyTable("probe_file", "id", null, "storage_key");

    /** The tenant the probes run as. */
    private static final String ACME = "acme";

    /** The tenant the context of each connection request named. */
    private final List<@Nullable Object> seen = new ArrayList<>();

    /** The client whose connection factory records the context. */
    private DatabaseClient client;

    @BeforeEach
    void setUp() {

        final ConnectionFactory h2 = new H2ConnectionFactory(H2ConnectionConfiguration.builder()
            .inMemory(UUID.randomUUID().toString())
            .username("sa")
            .password("")
            .property(H2ConnectionOption.DB_CLOSE_DELAY, "-1")
            .build());
        final ConnectionFactory recording = new ConnectionFactory() {

            @Override
            public Publisher<? extends Connection> create() {

                return Mono.deferContextual(context -> {

                    seen.add(context.getOrDefault(TenantPropagation.CONTEXT_KEY, null));
                    return Mono.from(h2.create());
                });
            }

            @Override
            public ConnectionFactoryMetadata getMetadata() {

                return h2.getMetadata();
            }
        };
        client = DatabaseClient.create(recording);
        client.sql("CREATE TABLE probe_file (id VARCHAR(40) PRIMARY KEY, storage_key VARCHAR(500))")
            .fetch()
            .rowsUpdated()
            .block();
        seen.clear();
    }

    @Test
    void shouldPutTheBoundTenantInTheContextOfEveryQuery() {

        final AtomicReference<String> bound = new AtomicReference<>(ACME);
        final StoredFileReferences references = new R2dbcStoredFileReferences(client, bound::get);

        references.referenced(List.of(FILES), List.of(ACME + "/1-a.pdf"));
        references.recordsNoKey(List.of(FILES));
        references.forEachRow(FILES, row -> {

        });

        assertThat(seen).isNotEmpty().containsOnly(ACME);
    }

    @Test
    void shouldLeaveTheContextEmptyWhenNoTenantIsBound() {

        final StoredFileReferences references = new R2dbcStoredFileReferences(client, () -> null);

        references.recordsNoKey(List.of(FILES));

        assertThat(seen).isNotEmpty().containsOnlyNulls();
    }
}
