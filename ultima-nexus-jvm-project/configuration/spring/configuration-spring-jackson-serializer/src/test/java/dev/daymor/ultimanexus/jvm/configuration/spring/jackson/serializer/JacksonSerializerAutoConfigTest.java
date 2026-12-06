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

package dev.daymor.ultimanexus.jvm.configuration.spring.jackson.serializer;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jdbc.core.mapping.AggregateReference;
import tools.jackson.databind.json.JsonMapper;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.infrastructure.jackson.serializer.JacksonSerializer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JacksonSerializerAutoConfig} verifying
 * the conditional-on-bean wiring against a Spring application
 * context backed by {@link ApplicationContextRunner}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JacksonSerializerAutoConfigTest {

    /** The JSON of a holder whose reference carries the id given to {@code formatted}. */
    private static final String HOLDER_JSON = "{\"reference\":{\"id\":\"%s\"}}";

    /** The auto-context runner with the auto-config under test. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(JacksonSerializerAutoConfig.class));

    @Test
    void shouldRegisterJacksonSerializerWhenJsonMapperPresent() {

        runner.withUserConfiguration(JsonMapperConfig.class)
            .run(context -> assertThat(context).hasSingleBean(BaseSerializer.class)
                .getBean(BaseSerializer.class)
                .isInstanceOf(JacksonSerializer.class));
    }

    @Test
    void shouldNotOverrideAnApplicationSuppliedSerializer() {

        runner.withUserConfiguration(JsonMapperConfig.class, CustomSerializerConfig.class)
            .run(context -> assertThat(context).getBean(BaseSerializer.class).isNotInstanceOf(JacksonSerializer.class));
    }

    @Test
    void shouldBindAggregateReferenceAsIdReferenceOnTheAutoConfiguredMapper() {

        final UUID id = UUID.randomUUID();

        new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class, JacksonSerializerAutoConfig.class))
            .run(context -> {

                final JsonMapper mapper = context.getBean(JsonMapper.class);
                final Holder read = mapper.readValue(HOLDER_JSON.formatted(id), Holder.class);

                assertThat(read.reference().getId()).isEqualTo(id);
                assertThat(mapper.writeValueAsString(read)).isEqualTo(HOLDER_JSON.formatted(id));
            });
    }

    /**
     * A bean holding a UUID reference.
     *
     * @param reference the reference.
     */
    record Holder(AggregateReference<Object, UUID> reference) {}

    /** Supplies a {@link JsonMapper} bean for the serializer tests. */
    @Configuration
    static class JsonMapperConfig {

        @Bean
        JsonMapper jsonMapper() {

            return JsonMapper.builder().build();
        }
    }

    /** Supplies an application-controlled serializer overriding the default. */
    @Configuration
    static class CustomSerializerConfig {

        @Bean
        BaseSerializer<String> customSerializer() {

            return new CustomSerializer();
        }
    }

    private static final class CustomSerializer implements BaseSerializer<String> {

        @Override
        public String serialize(final Object object) {

            return "";
        }

        @Override
        public <T> T deserialize(final String data, final Class<T> type) {

            throw new UnsupportedOperationException();
        }
    }
}
