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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.enrichment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import javax.sql.DataSource;

import io.r2dbc.h2.H2ConnectionConfiguration;
import io.r2dbc.h2.H2ConnectionFactory;
import io.r2dbc.spi.ConnectionFactory;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.r2dbc.connection.R2dbcTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.reactive.TransactionalEventPublisher;
import org.springframework.transaction.reactive.TransactionalOperator;
import org.springframework.transaction.support.TransactionTemplate;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnqueueResult;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentTrigger;
import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentEngine;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

/**
 * The trigger listener against real transaction managers: a row is enqueued after its write commits, on the
 * servlet stack and on the reactive stack, never when the write rolls back, and at once with no transaction.
 *
 * <p>
 * The engine is mocked: this slice proves the delivery of the entity events, which the engine does not take part in.
 * </p>
 */
@DisplayName("EnrichmentTriggerListener with real transactions")
class EnrichmentTriggerIT {

    /** The source name. */
    private static final String SOURCE = "genres";

    /** The row of the created track. */
    private static final String ROW = "row-1";

    /** The event of a created track. */
    private static final Created CREATED = new Created(new Track(ROW));

    /** The engine, mocked. */
    private final EnrichmentEngine engine = mock(EnrichmentEngine.class);

    private ApplicationContextRunner runner() {

        given(engine.definition(SOURCE)).willReturn(Optional.of(EnrichmentDefinition.of(SOURCE, 1)));
        return new ApplicationContextRunner().withUserConfiguration(Transactions.class)
            .withBean(EnrichmentTriggerListener.class, () -> new EnrichmentTriggerListener(engine,
                List.of(EnrichmentTrigger.onCreate(SOURCE, Track.class, Track::id)), JobTenants.none()));
    }

    private void enqueueAnswers() {

        given(engine.enqueue(SOURCE, List.of(ROW))).willReturn(Mono.just(EnqueueResult.nothingPending(SOURCE, 1)));
    }

    @Test
    @DisplayName("should enqueue the row once the reactive transaction commits")
    void shouldEnqueueWhenTheReactiveTransactionCommits() {

        enqueueAnswers();

        runner().run(context -> {

            final TransactionalOperator operator
                = TransactionalOperator.create(context.getBean(R2dbcTransactionManager.class));

            operator.transactional(new TransactionalEventPublisher(context).publishEvent(CREATED)).block();
        });

        then(engine).should().enqueue(SOURCE, List.of(ROW));
    }

    @Test
    @DisplayName("should enqueue nothing when the reactive transaction rolls back")
    void shouldEnqueueNothingWhenTheReactiveTransactionRollsBack() {

        runner().run(context -> {

            final TransactionalOperator operator
                = TransactionalOperator.create(context.getBean(R2dbcTransactionManager.class));

            operator.transactional(new TransactionalEventPublisher(context).publishEvent(CREATED)
                .then(Mono.error(new IllegalStateException("the write failed")))).onErrorComplete().block();
        });

        then(engine).should(never()).enqueue(anyString(), anyCollection());
    }

    @Test
    @DisplayName("should enqueue the row only after the thread-bound transaction commits")
    void shouldEnqueueAfterTheServletTransactionCommits() {

        enqueueAnswers();

        runner().run(context -> {

            new TransactionTemplate(context.getBean(DataSourceTransactionManager.class))
                .executeWithoutResult(status -> {

                    context.publishEvent(CREATED);
                    then(engine).should(never()).enqueue(any(), any());
                });
        });

        then(engine).should().enqueue(SOURCE, List.of(ROW));
    }

    @Test
    @DisplayName("should enqueue nothing when the thread-bound transaction rolls back")
    void shouldEnqueueNothingWhenTheServletTransactionRollsBack() {

        runner().run(context -> new TransactionTemplate(context.getBean(DataSourceTransactionManager.class))
            .executeWithoutResult(status -> {

                context.publishEvent(CREATED);
                status.setRollbackOnly();
            }));

        then(engine).should(never()).enqueue(anyString(), anyCollection());
    }

    @Test
    @DisplayName("should enqueue the row at once when the event is published with no transaction")
    void shouldEnqueueAtOnceWhenThereIsNoTransaction() {

        enqueueAnswers();

        runner().run(context -> context.publishEvent(CREATED));

        then(engine).should().enqueue(SOURCE, List.of(ROW));
    }

    /**
     * The two transaction managers of the two stacks, with the transactional event support Spring Boot enables.
     */
    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    static class Transactions {

        @Bean
        ConnectionFactory connectionFactory() {

            return new H2ConnectionFactory(H2ConnectionConfiguration.builder()
                .inMemory(UUID.randomUUID().toString())
                .username("sa")
                .password("")
                .build());
        }

        @Bean
        R2dbcTransactionManager reactiveTransactions(final ConnectionFactory connectionFactory) {

            return new R2dbcTransactionManager(connectionFactory);
        }

        @Bean
        DataSource dataSource() {

            final JdbcDataSource dataSource = new JdbcDataSource();

            dataSource.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
            dataSource.setUser("sa");
            return dataSource;
        }

        @Bean
        DataSourceTransactionManager servletTransactions(final DataSource dataSource) {

            return new DataSourceTransactionManager(dataSource);
        }
    }

    /**
     * An entity.
     *
     * @param id the identifier.
     */
    record Track(String id) {}

    /**
     * The event a generated service publishes when it created a track.
     *
     * @param entity the track.
     */
    record Created(Track entity) implements EntityEvent<Track> {

        @Override
        public EventType type() {

            return EventType.CREATED;
        }
    }
}
