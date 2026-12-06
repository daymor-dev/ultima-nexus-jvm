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

package dev.daymor.ultimanexus.jvm.configuration.spring.webflux.dsljson.serializer;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.web.reactive.config.WebFluxConfigurer;

import dev.daymor.ultimanexus.jvm.configuration.spring.dsljson.serializer.DslJsonSerializerAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonCustomizer;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer.ProblemDetailDslJsonCustomizer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.dsljson.serializer.DslJsonDecoder;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.dsljson.serializer.DslJsonEncoder;

/**
 * Registers the DSL-JSON codecs with Spring WebFlux, so a non-blocking
 * application serialises JSON without reflection.
 *
 * <p>
 * WebFlux reads and writes bodies through {@code Encoder} /
 * {@code Decoder} codecs rather than the servlet stack's
 * {@code HttpMessageConverter}, so the reflection-free serializer is wired
 * in through a {@link WebFluxConfigurer} that registers both codecs as
 * <em>custom</em> codecs. Custom codecs are consulted ahead of the default
 * Jackson ones, so adding this module to a reactive application replaces
 * Jackson on the request and response path without any further
 * configuration — and the codecs decline what they should not claim, so
 * strings, byte arrays and resources still travel through their own
 * codecs.
 * </p>
 *
 * <p>
 * The whole configuration is conditional on WebFlux being on the
 * classpath, so the same starter can be added to a blocking application
 * without effect.
 * </p>
 *
 * {@snippet :
 *
 * // Adding the module is the whole configuration:
 * // implementation("dev.daymor.ultimanexus.jvm:configuration-spring-webflux-dsljson-serializer")
 * }
 *
 * @author Malcolm Rozé
 * @see    DslJsonEncoder
 * @since  0.9.0
 */
@AutoConfiguration(after = DslJsonSerializerAutoConfig.class)
@ConditionalOnClass({
    DslJsonSerializer.class, WebFluxConfigurer.class
})
public class DslJsonCodecAutoConfig {

    /**
     * Teaches DSL-JSON to write {@code ProblemDetail}, the body every
     * error response carries.
     *
     * <p>
     * DSL-JSON resolves converters at compile time and has none for a
     * Spring type, so without this an error response fails to serialise
     * and the client sees a 500 in place of the real status. The
     * customizer is the same one the servlet stack registers — the type is
     * a plain HTTP model, not a servlet one.
     * </p>
     *
     * @return the customizer registering the {@code ProblemDetail} writer.
     */
    @Bean
    @ConditionalOnMissingBean(name = "problemDetailDslJsonCustomizer")
    public DslJsonCustomizer problemDetailDslJsonCustomizer() {

        return new ProblemDetailDslJsonCustomizer();
    }

    /**
     * Registers the DSL-JSON encoder and decoder as WebFlux custom codecs.
     *
     * @param  dslJsonSerializer the reflection-free serializer both codecs
     *                           delegate to.
     * @return                   the configurer registering both codecs.
     */
    @Bean
    @ConditionalOnMissingBean(name = "dslJsonCodecConfigurer")
    public WebFluxConfigurer dslJsonCodecConfigurer(final DslJsonSerializer dslJsonSerializer) {

        return new WebFluxConfigurer() {

            @Override
            public void configureHttpMessageCodecs(final ServerCodecConfigurer configurer) {

                configurer.customCodecs().register(new DslJsonEncoder(dslJsonSerializer));
                configurer.customCodecs().register(new DslJsonDecoder(dslJsonSerializer));
            }
        };
    }
}
