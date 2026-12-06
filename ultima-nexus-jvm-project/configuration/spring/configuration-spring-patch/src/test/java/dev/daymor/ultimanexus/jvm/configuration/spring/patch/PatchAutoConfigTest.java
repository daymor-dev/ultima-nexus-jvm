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

package dev.daymor.ultimanexus.jvm.configuration.spring.patch;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.annotation.PointerCheck;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.BodyDeserializer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.JsonPatchParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.MergePatchParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.PatchContentTypeNegotiator;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.PatchPayloadParser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link PatchAutoConfig} verifying bean wiring,
 * conditional-on-bean / conditional-on-missing-bean semantics, and
 * {@code ultima-nexus.patch.*} property binding.
 *
 * <p>
 * Uses Spring Boot's {@link ApplicationContextRunner} so each
 * scenario boots a tiny isolated context with only the
 * auto-configuration under test (and any user-supplied beans the
 * scenario provides).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PatchAutoConfigTest {

    /** Override value used by the property-binding tests. */
    private static final int CUSTOM_CAP = 25;

    /** The auto-context runner with the auto-config under test. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(PatchAutoConfig.class));

    @Test
    void shouldRegisterDefaultNegotiatorWhenNoUserBean() {

        runner.run(context -> assertThat(context).hasSingleBean(PatchContentTypeNegotiator.class));
    }

    @Test
    void shouldBackOffDefaultNegotiatorWhenUserBeanPresent() {

        runner.withUserConfiguration(UserNegotiatorConfig.class)
            .run(context -> assertThat(context).hasSingleBean(PatchContentTypeNegotiator.class)
                .getBean(PatchContentTypeNegotiator.class)
                .isSameAs(context.getBean("userNegotiator")));
    }

    @Test
    void shouldNotRegisterMergePatchParserWithoutBodyDeserializer() {

        runner.run(context -> assertThat(context).doesNotHaveBean(MergePatchParser.class));
    }

    @Test
    void shouldNotRegisterJsonPatchParserWithoutBodyDeserializer() {

        runner.run(context -> assertThat(context).doesNotHaveBean(JsonPatchParser.class));
    }

    @Test
    void shouldRegisterMergePatchParserWhenBodyDeserializerPresent() {

        runner.withUserConfiguration(BodyDeserializerConfig.class)
            .run(context -> assertThat(context).hasSingleBean(MergePatchParser.class));
    }

    @Test
    void shouldRegisterJsonPatchParserWhenBodyDeserializerPresent() {

        runner.withUserConfiguration(BodyDeserializerConfig.class)
            .run(context -> assertThat(context).hasSingleBean(JsonPatchParser.class));
    }

    @Test
    void shouldBackOffMergePatchParserWhenUserBeanPresent() {

        runner.withUserConfiguration(BodyDeserializerConfig.class, UserMergePatchParserConfig.class)
            .run(context -> assertThat(context).hasSingleBean(MergePatchParser.class)
                .getBean(MergePatchParser.class)
                .isSameAs(context.getBean("userMergePatchParser")));
    }

    @Test
    void shouldBackOffJsonPatchParserWhenUserBeanPresent() {

        runner.withUserConfiguration(BodyDeserializerConfig.class, UserJsonPatchParserConfig.class)
            .run(context -> assertThat(context).hasSingleBean(JsonPatchParser.class)
                .getBean(JsonPatchParser.class)
                .isSameAs(context.getBean("userJsonPatchParser")));
    }

    @Test
    void shouldNotRegisterPatchPayloadParserWithoutBodyDeserializer() {

        runner.run(context -> assertThat(context).doesNotHaveBean(PatchPayloadParser.class));
    }

    @Test
    void shouldRegisterPatchPayloadParserWhenAllDependenciesPresent() {

        runner.withUserConfiguration(BodyDeserializerConfig.class)
            .run(context -> assertThat(context).hasSingleBean(PatchPayloadParser.class));
    }

    @Test
    void shouldBackOffPatchPayloadParserWhenUserBeanPresent() {

        runner.withUserConfiguration(BodyDeserializerConfig.class, UserPatchPayloadParserConfig.class)
            .run(context -> assertThat(context).hasSingleBean(PatchPayloadParser.class)
                .getBean(PatchPayloadParser.class)
                .isSameAs(context.getBean("userPatchPayloadParser")));
    }

    @Test
    void shouldBindFrameworkDefaultsWhenNoPropertiesSet() {

        runner.run(context -> {

            final PatchConfigurationProperties properties = context.getBean(PatchConfigurationProperties.class);
            assertThat(properties.defaultStrategy()).isEqualTo(PatchStrategy.MERGE_DTO);
            assertThat(properties.mergeNullSemantic()).isEqualTo(MergeNullSemantic.DELETE);
            assertThat(properties.pointerCheck()).isEqualTo(PointerCheck.STRICT);
        });
    }

    @Test
    void shouldOverrideMaxOperationsFromProperties() {

        runner.withPropertyValues("ultima-nexus.patch.max-operations-per-request=" + CUSTOM_CAP).run(context -> {

            final PatchConfigurationProperties properties = context.getBean(PatchConfigurationProperties.class);
            assertThat(properties.maxOperationsPerRequest()).isEqualTo(CUSTOM_CAP);
        });
    }

    @Test
    void shouldOverrideMaxArrayGrowthFromProperties() {

        runner.withPropertyValues("ultima-nexus.patch.max-array-growth-per-request=" + CUSTOM_CAP).run(context -> {

            final PatchConfigurationProperties properties = context.getBean(PatchConfigurationProperties.class);
            assertThat(properties.maxArrayGrowthPerRequest()).isEqualTo(CUSTOM_CAP);
        });
    }

    @Test
    void shouldOverrideEnumPropertiesFromProperties() {

        runner
            .withPropertyValues("ultima-nexus.patch.default-strategy=JSON_PATCH",
                "ultima-nexus.patch.merge-null-semantic=DELETE", "ultima-nexus.patch.pointer-check=LENIENT")
            .run(context -> {

                final PatchConfigurationProperties properties = context.getBean(PatchConfigurationProperties.class);
                assertThat(properties.defaultStrategy()).isEqualTo(PatchStrategy.JSON_PATCH);
                assertThat(properties.mergeNullSemantic()).isEqualTo(MergeNullSemantic.DELETE);
                assertThat(properties.pointerCheck()).isEqualTo(PointerCheck.LENIENT);
            });
    }

    /** Supplies a user {@link PatchContentTypeNegotiator} that should back off the default. */
    @Configuration
    static class UserNegotiatorConfig {

        @Bean
        PatchContentTypeNegotiator userNegotiator() {

            return mock(PatchContentTypeNegotiator.class);
        }
    }

    /** Supplies a stub {@link BodyDeserializer} so the parser beans can register. */
    @Configuration
    static class BodyDeserializerConfig {

        @Bean
        BodyDeserializer bodyDeserializer() {

            return mock(BodyDeserializer.class);
        }
    }

    /** Supplies a user {@link MergePatchParser} bean to verify the back-off path. */
    @Configuration
    static class UserMergePatchParserConfig {

        @Bean
        MergePatchParser userMergePatchParser(final BodyDeserializer bodyDeserializer) {

            return new MergePatchParser(bodyDeserializer);
        }
    }

    /** Supplies a user {@link JsonPatchParser} bean to verify the back-off path. */
    @Configuration
    static class UserJsonPatchParserConfig {

        @Bean
        JsonPatchParser userJsonPatchParser(final BodyDeserializer bodyDeserializer) {

            return new JsonPatchParser(bodyDeserializer);
        }
    }

    /** Supplies a user {@link PatchPayloadParser} bean to verify the back-off path. */
    @Configuration
    static class UserPatchPayloadParserConfig {

        @Bean
        PatchPayloadParser userPatchPayloadParser(
            final PatchContentTypeNegotiator negotiator, final MergePatchParser mergePatchParser,
            final JsonPatchParser jsonPatchParser) {

            return new PatchPayloadParser(negotiator, mergePatchParser, jsonPatchParser);
        }
    }
}
