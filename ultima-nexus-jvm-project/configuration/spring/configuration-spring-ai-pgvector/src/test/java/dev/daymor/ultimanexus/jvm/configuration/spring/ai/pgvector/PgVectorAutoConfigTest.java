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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.pgvector;

import java.util.List;

import javax.sql.DataSource;

import io.r2dbc.spi.ConnectionFactory;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorQuery;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorStorePort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.jdbc.JdbcPgVectorSchemaInitializer;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.jdbc.JdbcPgVectorStore;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.pgvector.R2dbcPgVectorSchemaInitializer;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.pgvector.R2dbcPgVectorStore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Boot-context tests of the opt-in pgvector auto-configuration.
 *
 * @author Malcolm Rozé
 */
class PgVectorAutoConfigTest {

    /** The properties every enabled context sets. */
    private static final String ENABLE = "ultima-nexus.ai.pgvector.enabled=true";

    /** The dimension property every enabled context sets. */
    private static final String DIMENSION = "ultima-nexus.ai.pgvector.dimension=3";

    /** The properties every enabled context sets. */
    private static final String[] ENABLED = {
        ENABLE, DIMENSION, "ultima-nexus.ai.pgvector.embedding-model=model-a",
        "ultima-nexus.ai.pgvector.initialize-schema=false"
    };

    /** Boot-context runner with the pgvector auto-config. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(PgVectorAutoConfig.class))
            .withBean(DataSource.class, () -> mock(DataSource.class))
            .withBean(ConnectionFactory.class, () -> mock(ConnectionFactory.class));

    @Test
    void shouldRegisterNothingWhenNotEnabled() {

        runner.run(context -> assertThat(context).doesNotHaveBean(VectorStorePort.class)
            .doesNotHaveBean(ReactiveVectorStorePort.class));
    }

    @Test
    void shouldRegisterBothStoresWhenEnabledWithBothDataAccesses() {

        runner.withPropertyValues(ENABLED)
            .run(context -> assertThat(context).hasSingleBean(JdbcPgVectorStore.class)
                .hasSingleBean(R2dbcPgVectorStore.class)
                .doesNotHaveBean(JdbcPgVectorSchemaInitializer.class)
                .doesNotHaveBean(R2dbcPgVectorSchemaInitializer.class));
    }

    @Test
    void shouldRegisterOnlyReactiveStoreWhenNoDataSource() {

        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(PgVectorAutoConfig.class))
            .withBean(ConnectionFactory.class, () -> mock(ConnectionFactory.class))
            .withPropertyValues(ENABLED)
            .run(context -> assertThat(context).hasSingleBean(R2dbcPgVectorStore.class)
                .doesNotHaveBean(VectorStorePort.class));
    }

    @Test
    void shouldFailWithActionableMessageWhenModelMissing() {

        runner.withPropertyValues(ENABLE, DIMENSION)
            .run(context -> assertThat(context).hasFailed()
                .getFailure()
                .hasRootCauseMessage(
                    "ultima-nexus.ai.pgvector.embedding-model is required: vectors of different models are not "
                        + "comparable, so the store is bound to exactly one model"));
    }

    @Test
    void shouldBackOffWhenApplicationDeclaresOwnPort() {

        final VectorStorePort own = new VectorStorePort() {

            @Override
            public void add(final List<VectorDocument> documents) {

                // stub
            }

            @Override
            public List<VectorDocument> search(final VectorQuery query) {

                return List.of();
            }

            @Override
            public void delete(final @Nullable String tenant, final List<String> ids) {

                // stub
            }
        };

        runner.withPropertyValues(ENABLED)
            .withBean("ownStore", VectorStorePort.class, () -> own)
            .run(context -> assertThat(context).hasSingleBean(VectorStorePort.class)
                .doesNotHaveBean(JdbcPgVectorStore.class));
    }
}
