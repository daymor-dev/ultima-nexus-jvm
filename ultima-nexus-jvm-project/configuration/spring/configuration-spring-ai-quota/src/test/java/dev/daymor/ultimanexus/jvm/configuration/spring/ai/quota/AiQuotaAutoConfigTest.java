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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.quota;

import java.time.Duration;
import java.time.ZoneId;
import java.util.List;

import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryMetadata;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiCompletionPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiPrompt;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiStructuredPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiQuotaGovernor;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.AiUsageLedger;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.GovernedChatPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.GovernedEmbeddingPort;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.quota.InMemoryAiUsageLedger;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.aiquota.AiUsageSchemaInitializer;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.aiquota.R2dbcAiUsageLedger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.mock;

/**
 * Boot-context tests proving the governor is wired only when enabled, wraps the application's AI ports, and picks
 * its ledger from what the application has.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AiQuotaAutoConfigTest {

    /** The property switching the governor on. */
    private static final String ENABLED = "ultima-nexus.ai.quota.enabled=true";

    /** The model id of the single-model chain. */
    private static final String ONLY = "only";

    /** The runner over raw ports. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(AiQuotaAutoConfig.class))
            .withBean(RawClient.class, RawClient::new)
            .withBean(RawEmbedding.class, RawEmbedding::new);

    @Test
    void shouldWireNothingWhenTheGovernorIsNotEnabled() {

        runner.run(context -> {

            assertThat(context).doesNotHaveBean(AiQuotaGovernor.class);
            assertThat(context.getBean(AiCompletionPort.class)).isInstanceOf(RawClient.class);
        });
    }

    @Test
    void shouldGovernTheAiPortsWhenTheGovernorIsEnabled() {

        runner.withPropertyValues(ENABLED).run(context -> {

            assertThat(context).hasSingleBean(AiQuotaGovernor.class);
            assertThat(context.getBean(AiCompletionPort.class)).isInstanceOf(GovernedChatPort.class);
            assertThat(context.getBean(AiStructuredPort.class)).isInstanceOf(GovernedChatPort.class);
            assertThat(context.getBean(EmbeddingPort.class)).isInstanceOf(GovernedEmbeddingPort.class);
        });
    }

    @Test
    void shouldKeepTheLedgerInMemoryWhenTheApplicationHasNoConnectionFactory() {

        runner.withPropertyValues(ENABLED)
            .run(context -> assertThat(context.getBean(AiUsageLedger.class)).isInstanceOf(InMemoryAiUsageLedger.class));
    }

    @Test
    void shouldPersistTheLedgerWhenTheApplicationHasConnectionFactory() {

        runner.withPropertyValues(ENABLED)
            .withBean(ConnectionFactory.class, AiQuotaAutoConfigTest::connectionFactory)
            .withBean(AiUsageSchemaInitializer.class, () -> mock(AiUsageSchemaInitializer.class))
            .run(context -> assertThat(context.getBean(AiUsageLedger.class)).isInstanceOf(R2dbcAiUsageLedger.class));
    }

    @Test
    void shouldProvisionTheUsageTableByDefault() {

        lazy(runner.withPropertyValues(ENABLED)
            .withBean(ConnectionFactory.class, AiQuotaAutoConfigTest::connectionFactory))
            .run(context -> assertThat(context).hasSingleBean(AiUsageSchemaInitializer.class));
    }

    @Test
    void shouldLeaveTheUsageTableToTheMigrationsWhenSchemaInitializationIsOff() {

        lazy(runner.withPropertyValues(ENABLED, "ultima-nexus.ai.quota.initialize-schema=false")
            .withBean(ConnectionFactory.class, AiQuotaAutoConfigTest::connectionFactory))
            .run(context -> assertThat(context).hasNotFailed()
                .doesNotHaveBean(AiUsageSchemaInitializer.class)
                .hasSingleBean(AiUsageLedger.class));
    }

    @Test
    void shouldUseTheApplicationLedgerWhenOneIsDeclared() {

        final AiUsageLedger own = new InMemoryAiUsageLedger();

        runner.withPropertyValues(ENABLED)
            .withBean(AiUsageLedger.class, () -> own)
            .run(context -> assertThat(context.getBean(AiUsageLedger.class)).isSameAs(own));
    }

    @Test
    void shouldReadTheChainFromPropertiesWhenOneIsListed() {

        final AiQuotaProperties properties = new AiQuotaProperties(true,
            List.of(new AiQuotaProperties.ChatModel(ONLY, 5, 1000L, 7, true, true, false)),
            new AiQuotaProperties.EmbeddingModel("emb", 1, 2L, 3), 0.5, Duration.ofSeconds(1), Duration.ofSeconds(2),
            ZoneId.of("UTC"));

        assertThat(properties.toPolicy().chain()).extracting("id").containsExactly(ONLY);
        assertThat(properties.toPolicy().embedding().id()).isEqualTo("emb");
    }

    @Test
    void shouldFallBackToTheDefaultGeminiChainWhenNoneIsListed() {

        runner.withPropertyValues(ENABLED)
            .run(context -> assertThat(context.getBean(AiQuotaProperties.class).toPolicy().chain()).extracting("id")
                .startsWith("gemini-3.5-flash-lite")
                .contains("gemma-4-31b-it"));
    }

    private static ApplicationContextRunner lazy(final ApplicationContextRunner base) {

        // Every bean is lazy, which Boot's own lazy mode is not for a SmartInitializingSingleton: nothing runs its DDL
        // against the stand-in database, the initializer is only defined.
        return base.withInitializer(context -> context.addBeanFactoryPostProcessor(beans -> {

            for (final String name: beans.getBeanDefinitionNames()) {

                beans.getBeanDefinition(name).setLazyInit(true);
            }
        }));
    }

    private static ConnectionFactory connectionFactory() {

        final ConnectionFactoryMetadata metadata = mock(ConnectionFactoryMetadata.class);
        final ConnectionFactory factory = mock(ConnectionFactory.class);
        given(metadata.getName()).willReturn("PostgreSQL");
        given(factory.getMetadata()).willReturn(metadata);

        return factory;
    }

    static final class RawClient implements AiCompletionPort, AiStructuredPort {

        @Override
        public String complete(final AiPrompt prompt) {

            return "raw";
        }

        @Override
        public <T> T complete(final AiPrompt prompt, final Class<T> type) {

            throw new UnsupportedOperationException();
        }
    }

    static final class RawEmbedding implements EmbeddingPort {

        @Override
        public float[] embed(final String text) {

            return new float[0];
        }
    }
}
