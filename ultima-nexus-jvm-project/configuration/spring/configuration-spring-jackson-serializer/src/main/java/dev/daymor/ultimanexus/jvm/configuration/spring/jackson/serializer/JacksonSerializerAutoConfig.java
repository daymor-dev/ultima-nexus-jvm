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

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.module.SimpleModule;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.annotation.MaskApplier;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Base64CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.jackson.serializer.AggregateReferenceJacksonModule;
import dev.daymor.ultimanexus.jvm.infrastructure.jackson.serializer.CursorJacksonSerializer;
import dev.daymor.ultimanexus.jvm.infrastructure.jackson.serializer.JacksonSerializer;
import dev.daymor.ultimanexus.jvm.infrastructure.jackson.serializer.RestrictedFieldDeserializerModifier;
import dev.daymor.ultimanexus.jvm.infrastructure.jackson.serializer.RestrictedFieldSerializerModifier;

/**
 * Spring Boot auto-configuration that provides a
 * {@link JacksonSerializer} bean backed by an existing
 * {@link JsonMapper}.
 *
 * <p>
 * Activates when a {@link JsonMapper} bean is present (Spring
 * Boot 4's {@code JacksonAutoConfiguration} registers one named
 * {@code jacksonJsonMapper} by default — the Jackson 3 default
 * mapper). Because Jackson 3's {@link JsonMapper} extends the
 * Jackson 3 {@link ObjectMapper}, the resulting serializer works
 * against the same shared mapper the rest of the application
 * uses, exposed as a
 * {@link BaseSerializer BaseSerializer&lt;String&gt;} for
 * {@link String}-based JSON serialization and deserialization.
 * </p>
 *
 * {@snippet :
 *
 * // The JacksonSerializer bean is auto-configured and available
 * // for injection when a JsonMapper exists:
 * private final BaseSerializer<String> jacksonSerializer;
 *
 * String json = jacksonSerializer.serialize(myObject);
 * }
 *
 * @author Malcolm Rozé
 * @see    JacksonSerializer
 * @see    JsonMapper
 * @since  0.9.0
 */
@AutoConfiguration(before = JacksonAutoConfiguration.class)
public class JacksonSerializerAutoConfig {

    /**
     * Creates the default {@link BaseSerializer} bean, a
     * {@link JacksonSerializer} delegating to the application's
     * {@link JsonMapper}.
     *
     * <p>
     * The {@link JsonMapper} is resolved lazily via an
     * {@link ObjectProvider} so this bean can be declared even though
     * the enclosing configuration registers {@code before} Spring
     * Boot's {@code JacksonAutoConfiguration} (which builds the mapper).
     * The provider is consulted only when this serializer is actually
     * injected, by which point the mapper exists. The
     * {@link ConditionalOnMissingBean @ConditionalOnMissingBean} guard
     * makes it the framework's default serializer, transparently
     * overridden by an application-supplied {@link BaseSerializer}.
     * </p>
     *
     * @param  objectMapperProvider Lazy provider for the application's
     *                              Jackson {@link JsonMapper} (the
     *                              Jackson 3 default mapper Spring Boot
     *                              4 registers).
     * @return                      The configured
     *                              {@link JacksonSerializer}.
     */
    @Bean
    @ConditionalOnMissingBean(BaseSerializer.class)
    public BaseSerializer<String> jacksonSerializer(final ObjectProvider<JsonMapper> objectMapperProvider) {

        return new JacksonSerializer(objectMapperProvider.getObject());
    }

    /**
     * Registers a {@link JsonMapperBuilderCustomizer} that installs
     * the framework's {@code @RestrictedField} read- and write-side
     * Jackson modifiers when both the registry and a
     * security-context accessor are present on the context. Resolves
     * the dependencies via {@link ObjectProvider} so this auto-config
     * can register {@code before} Spring Boot's
     * {@code JacksonAutoConfiguration} without depending on bean
     * instantiation order — the customizer is a no-op when either
     * dependency is absent at the time the {@link JsonMapper} is
     * built.
     *
     * @param  registryProvider lazy provider for the per-DTO field
     *                          registry.
     * @param  accessorProvider lazy provider for the security-context
     *                          accessor.
     * @return                  the customizer.
     */
    @Bean
    @ConditionalOnMissingBean(name = "restrictedFieldJsonMapperBuilderCustomizer")
    public JsonMapperBuilderCustomizer restrictedFieldJsonMapperBuilderCustomizer(
        final ObjectProvider<RestrictedFieldRegistry> registryProvider,
        final ObjectProvider<SecurityContextAccessor> accessorProvider) {

        return builder -> {

            final RestrictedFieldRegistry registry = registryProvider.getIfAvailable();
            final SecurityContextAccessor accessor = accessorProvider.getIfAvailable();

            if (registry == null || accessor == null) {

                return;
            }
            final SimpleModule module = new SimpleModule("UltimaNexusRestrictedField");
            module.setSerializerModifier(new RestrictedFieldSerializerModifier(registry, accessor, MaskApplier::apply));
            module.setDeserializerModifier(new RestrictedFieldDeserializerModifier(registry, accessor));
            builder.addModule(module);
        };
    }

    /**
     * Registers a {@link JsonMapperBuilderCustomizer} that installs the
     * framework's cursor serializer so every {@code PageRequest.Cursor}
     * in a cursor-mode page body carries an opaque {@code token} (the
     * keyset encoded for the {@code ?after=} / {@code ?before=} wire)
     * alongside the raw {@code keyset}.
     *
     * <p>
     * The encoder is resolved via {@link ObjectProvider} so an
     * application that registers its own {@link CursorEncoder} bean
     * (for example an HMAC-signed encoder) controls the token format;
     * absent one, the default {@link Base64CursorEncoder} is used,
     * matching the decoder the request-side argument resolver applies.
     * </p>
     *
     * @param  encoderProvider lazy provider for the cursor encoder.
     * @return                 the customizer.
     */
    @Bean
    @ConditionalOnMissingBean(name = "cursorJsonMapperBuilderCustomizer")
    public JsonMapperBuilderCustomizer cursorJsonMapperBuilderCustomizer(
        final ObjectProvider<CursorEncoder> encoderProvider) {

        return builder -> {

            final CursorEncoder encoder = encoderProvider.getIfAvailable(Base64CursorEncoder::new);
            final SimpleModule module = new SimpleModule("UltimaNexusCursor");
            module.addSerializer(PageRequest.Cursor.class, new CursorJacksonSerializer(encoder));
            builder.addModule(module);
        };
    }

    /**
     * Registers the module that reads and writes a Spring Data JDBC
     * {@code AggregateReference} as an id reference.
     *
     * <p>
     * The module's type lives in this nested configuration so the enclosing
     * class never loads it: an application on another persistence stack has no
     * Spring Data JDBC on its classpath, and the {@link ConditionalOnClass}
     * gate keeps this configuration out of its context.
     * </p>
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = "org.springframework.data.jdbc.core.mapping.AggregateReference")
    static class AggregateReferenceConfiguration {

        /**
         * Adds {@link AggregateReferenceJacksonModule} to the
         * {@link JsonMapper.Builder} of Spring Boot's
         * {@code JacksonAutoConfiguration}.
         *
         * @return the customizer.
         */
        @Bean
        @ConditionalOnMissingBean(name = "aggregateReferenceJsonMapperBuilderCustomizer")
        JsonMapperBuilderCustomizer aggregateReferenceJsonMapperBuilderCustomizer() {

            return builder -> builder.addModule(new AggregateReferenceJacksonModule());
        }
    }
}
