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

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.BodyDeserializer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.JsonPatchParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.MergePatchParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.PatchContentTypeNegotiator;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.PatchPayloadParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.PatchProperties;

/**
 * Spring Boot auto-configuration that wires the PATCH content-type
 * negotiator and the strategy-typed parsers into the Spring
 * application context.
 *
 * <p>
 * Registers a {@link PatchContentTypeNegotiator} backed by the
 * bound {@link PatchProperties}, plus a {@link MergePatchParser}
 * (RFC 7396) and a {@link JsonPatchParser} (RFC 6902) — both
 * conditional on a {@link BodyDeserializer} bean being present.
 * Sibling Jackson- or DSL-JSON-specific configuration modules
 * supply that {@link BodyDeserializer} adapter; the parsers light
 * up automatically once it appears on the context. The
 * partial-DTO {@code MergeDtoPatchParser<T>} is generic per-entity
 * and is wired by the code generator alongside each generated
 * controller — it is not a singleton bean.
 * </p>
 *
 * <p>
 * Each bean uses {@link ConditionalOnMissingBean} so applications
 * can override any element of the stack without disabling the
 * auto-configuration as a whole.
 * </p>
 *
 * {@snippet :
 * @Configuration
 * @Import(PatchAutoConfig.class)
 * public class MyWebConfig {
 *
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    PatchContentTypeNegotiator
 * @see    PatchConfigurationProperties
 * @since  0.9.0
 */
@AutoConfiguration
@EnableConfigurationProperties(PatchConfigurationProperties.class)
@ConditionalOnClass(PatchContentTypeNegotiator.class)
public class PatchAutoConfig {

    /**
     * Default {@link PatchContentTypeNegotiator} backed by the
     * bound {@link PatchProperties}. Backs off when an application
     * registers its own negotiator bean.
     *
     * @param  properties The bound configuration properties.
     * @return            The default negotiator.
     */
    @Bean
    @ConditionalOnMissingBean
    public PatchContentTypeNegotiator patchContentTypeNegotiator(final PatchConfigurationProperties properties) {

        return new PatchContentTypeNegotiator(properties.toInfrastructureProperties());
    }

    /**
     * Default RFC 7396 parser. Conditional on a
     * {@link BodyDeserializer} bean being available — sibling
     * serializer modules (Jackson, DSL-JSON, ...) supply that
     * adapter.
     *
     * @param  bodyDeserializer The serializer-agnostic body
     *                          deserializer.
     * @return                  The default parser.
     */
    @Bean
    @ConditionalOnBean(BodyDeserializer.class)
    @ConditionalOnMissingBean
    public MergePatchParser mergePatchParser(final BodyDeserializer bodyDeserializer) {

        return new MergePatchParser(bodyDeserializer);
    }

    /**
     * Default RFC 6902 parser, configured with the
     * {@code maxOperationsPerRequest} cap from the bound
     * properties. Conditional on a {@link BodyDeserializer} bean
     * being available.
     *
     * @param  bodyDeserializer The serializer-agnostic body
     *                          deserializer.
     * @param  properties       The bound configuration properties.
     * @return                  The default parser.
     */
    @Bean
    @ConditionalOnBean(BodyDeserializer.class)
    @ConditionalOnMissingBean
    public JsonPatchParser jsonPatchParser(
        final BodyDeserializer bodyDeserializer, final PatchConfigurationProperties properties) {

        return new JsonPatchParser(bodyDeserializer, properties.maxOperationsPerRequest());
    }

    /**
     * Default {@link PatchPayloadParser} façade — bundles the
     * negotiator with the two strategy-shared parsers so generated
     * controllers receive a single PATCH-dispatch collaborator
     * instead of four. Conditional on the negotiator and both
     * shared parsers being on the context.
     *
     * @param  negotiator       The content-type negotiator.
     * @param  mergePatchParser The RFC 7396 parser.
     * @param  jsonPatchParser  The RFC 6902 parser.
     * @return                  The default façade.
     */
    @Bean
    @ConditionalOnBean({
        PatchContentTypeNegotiator.class, MergePatchParser.class, JsonPatchParser.class
    })
    @ConditionalOnMissingBean
    public PatchPayloadParser patchPayloadParser(
        final PatchContentTypeNegotiator negotiator, final MergePatchParser mergePatchParser,
        final JsonPatchParser jsonPatchParser) {

        return new PatchPayloadParser(negotiator, mergePatchParser, jsonPatchParser);
    }
}
