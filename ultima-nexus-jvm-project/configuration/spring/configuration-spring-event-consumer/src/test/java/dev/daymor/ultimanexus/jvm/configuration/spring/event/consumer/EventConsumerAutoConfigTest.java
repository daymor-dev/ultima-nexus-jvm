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

package dev.daymor.ultimanexus.jvm.configuration.spring.event.consumer;

import java.util.List;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper;
import dev.daymor.ultimanexus.jvm.application.contract.event.MessagingPrincipal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Context-runner tests for {@link EventConsumerAutoConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EventConsumerAutoConfigTest {

    /** The configured consumer principal's name. */
    private static final String IMPORTER = "payroll-importer";

    /** The mapper-bean assertion label reused across cases. */
    private static final String MAPPER_BEAN = "inbound mapper bean";

    /** Runner over the auto-configuration with a stub serializer present. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(EventConsumerAutoConfig.class))
            .withUserConfiguration(StubSerializerConfig.class);

    @Test
    void shouldRegisterInboundMapperWhenSerializerPresent() {

        runner.run(context -> assertThat(context).as(MAPPER_BEAN).hasSingleBean(InboundEventMessageMapper.class));
    }

    @Test
    void shouldActForRolelessPrincipalWhenDeploymentConfiguresNone() {

        runner
            .run(context -> assertThat(context.getBean(MessagingPrincipal.class)).as("unconfigured consumer principal")
                .isEqualTo(MessagingPrincipal.anonymous()));
    }

    @Test
    void shouldActForConfiguredPrincipalWhenDeploymentNamesOne() {

        runner
            .withPropertyValues("ultima-nexus.messaging.consumer.principal.name=" + IMPORTER,
                "ultima-nexus.messaging.consumer.principal.roles=PAYROLL,AUDIT")
            .run(context -> assertThat(context.getBean(MessagingPrincipal.class)).as("configured consumer principal")
                .isEqualTo(new MessagingPrincipal(IMPORTER, Set.of("PAYROLL", "AUDIT"))));
    }

    @Test
    void shouldBackOffWhenApplicationSuppliesItsOwnMapper() {

        runner.withUserConfiguration(CustomMapperConfig.class).run(context -> {

            assertThat(context).as(MAPPER_BEAN).hasSingleBean(InboundEventMessageMapper.class);
            assertThat(context.getBean(InboundEventMessageMapper.class)).as("application mapper wins")
                .isInstanceOf(CustomInboundMapper.class);
        });
    }

    @Test
    void shouldNotRegisterInboundMapperWhenSerializerIsByteBased() {

        new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(EventConsumerAutoConfig.class))
            .withUserConfiguration(ByteSerializerConfig.class)
            .run(context -> {

                assertThat(context).as("context starts").hasNotFailed();
                assertThat(context).as(MAPPER_BEAN).doesNotHaveBean(InboundEventMessageMapper.class);
            });
    }

    @Configuration(proxyBeanMethods = false)
    static class ByteSerializerConfig {

        @Bean
        BaseSerializer<byte[]> serializer() {

            return new ByteStubSerializer();
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class StubSerializerConfig {

        @Bean
        BaseSerializer<String> serializer() {

            return new StubSerializer();
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomMapperConfig {

        @Bean
        InboundEventMessageMapper customInboundMapper() {

            return new CustomInboundMapper();
        }
    }

    private static final class StubSerializer implements BaseSerializer<String> {

        @Override
        public String serialize(final @Nullable Object object) {

            return "";
        }

        @Override
        public <T> @Nullable T deserialize(final String data, final Class<T> type) {

            return null;
        }
    }

    private static final class ByteStubSerializer implements BaseSerializer<byte[]> {

        @Override
        public byte[] serialize(final @Nullable Object object) {

            return new byte[0];
        }

        @Override
        public <T> @Nullable T deserialize(final byte[] data, final Class<T> type) {

            return null;
        }
    }

    private static final class CustomInboundMapper implements InboundEventMessageMapper {

        /** The message thrown by both unused stub methods. */
        private static final String STUB = "test stub";

        @Override
        public <M> M toModel(final EventMessage message, final Class<M> modelClass) {

            throw new UnsupportedOperationException(STUB);
        }

        @Override
        public <M> List<M> toModels(final EventMessage message, final Class<M> modelClass) {

            throw new UnsupportedOperationException(STUB);
        }
    }
}
