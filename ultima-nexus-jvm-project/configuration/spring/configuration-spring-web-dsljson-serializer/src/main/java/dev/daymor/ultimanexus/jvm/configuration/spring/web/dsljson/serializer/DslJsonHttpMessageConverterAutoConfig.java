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

package dev.daymor.ultimanexus.jvm.configuration.spring.web.dsljson.serializer;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.http.ProblemDetail;

import dev.daymor.ultimanexus.jvm.configuration.spring.dsljson.serializer.DslJsonSerializerAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonCustomizer;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer.DslJsonHttpMessageConverter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer.ProblemDetailDslJsonCustomizer;

/**
 * Spring Boot auto-configuration that provides a
 * {@link DslJsonHttpMessageConverter} and, optionally, a
 * {@link ProblemDetailDslJsonCustomizer} for RFC 9457
 * {@link ProblemDetail} support.
 *
 * <p>
 * This configuration activates after
 * {@link DslJsonSerializerAutoConfig} and only when
 * {@link DslJsonSerializer} is on the classpath. It creates a
 * {@link DslJsonHttpMessageConverter} backed by the
 * auto-configured serializer, enabling DSL-JSON as the HTTP
 * message converter for JSON payloads. A
 * {@link ProblemDetailDslJsonCustomizer} is also registered so
 * that error responses follow RFC 9457.
 * </p>
 *
 * {@snippet :
 *
 * // The DslJsonHttpMessageConverter is auto-configured and
 * // handles JSON serialization for HTTP requests and responses:
 * @Autowired
 * private DslJsonHttpMessageConverter converter;
 * }
 *
 * @author Malcolm Rozé
 * @see    DslJsonHttpMessageConverter
 * @see    DslJsonSerializerAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration(after = DslJsonSerializerAutoConfig.class)
@ConditionalOnClass(DslJsonSerializer.class)
public class DslJsonHttpMessageConverterAutoConfig {

    /**
     * Creates a {@link DslJsonHttpMessageConverter} bean backed by
     * the injected {@link DslJsonSerializer}.
     *
     * <p>
     * The serializer is injected as a method parameter (rather than
     * a constructor parameter on the configuration class) to avoid
     * a cycle: this configuration also exposes a
     * {@link DslJsonCustomizer}, and the upstream {@code DslJson}
     * factory pulls every customizer to apply during construction.
     * Constructor injection would force the customizer chain to
     * resolve before the configuration can finish initialising,
     * which Spring detects as a circular reference.
     * </p>
     *
     * @param  dslJsonSerializer The auto-configured
     *                           {@link DslJsonSerializer}.
     * @return                   The configured
     *                           {@link DslJsonHttpMessageConverter}.
     */
    @Bean
    @ConditionalOnMissingBean
    public DslJsonHttpMessageConverter dslJsonHttpMessageConverter(final DslJsonSerializer dslJsonSerializer) {

        return new DslJsonHttpMessageConverter(dslJsonSerializer);
    }

    /**
     * Creates a {@link ProblemDetailDslJsonCustomizer} bean that
     * registers {@link ProblemDetail} reader and writer with
     * DSL-JSON.
     *
     * <p>
     * {@code ProblemDetail} is a value type Spring instantiates per
     * response, never a bean, so gating this on its bean presence left
     * the customizer permanently inactive and every error body failing
     * to serialize on the DSL-JSON stack. The gate is the customizer's
     * own bean name instead, so an application can still replace it.
     * </p>
     *
     * @return The {@link ProblemDetailDslJsonCustomizer} for
     *         RFC 9457 support.
     */
    @Bean
    @ConditionalOnMissingBean(name = "problemDetailDslJsonCustomizer")
    public DslJsonCustomizer problemDetailDslJsonCustomizer() {

        return new ProblemDetailDslJsonCustomizer();
    }
}
