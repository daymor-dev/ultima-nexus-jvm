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

package dev.daymor.ultimanexus.jvm.configuration.spring.web.mvc.dsljson.serializer;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.http.converter.HttpMessageConverters;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import dev.daymor.ultimanexus.jvm.configuration.spring.web.dsljson.serializer.DslJsonHttpMessageConverterAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer.DslJsonHttpMessageConverter;

/**
 * Spring Boot auto-configuration that registers
 * {@link DslJsonHttpMessageConverter} as a Spring MVC message
 * converter.
 *
 * <p>
 * This {@link WebMvcConfigurer} activates after
 * {@link DslJsonHttpMessageConverterAutoConfig} and only when
 * {@link DslJsonHttpMessageConverter} is on the classpath. It
 * adds the converter to the MVC converter chain and registers
 * the default converters, replacing Jackson with DSL-JSON for
 * JSON payloads.
 * </p>
 *
 * {@snippet :
 * // Auto-configured by Spring Boot when DSL-JSON is on the
 * // classpath. Can also be imported manually:
 * @Import(DslJsonAutoConfiguration.class)
 * public class MyWebConfig {
 *
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    WebMvcConfigurer
 * @see    DslJsonHttpMessageConverter
 * @see    DslJsonHttpMessageConverterAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration(after = DslJsonHttpMessageConverterAutoConfig.class)
@RequiredArgsConstructor
@ConditionalOnClass(DslJsonHttpMessageConverter.class)
public class DslJsonAutoConfiguration implements WebMvcConfigurer {

    /**
     * The {@link DslJsonHttpMessageConverter}.
     */
    private final DslJsonHttpMessageConverter dslJsonHttpMessageConverter;

    @Override
    public void configureMessageConverters(final HttpMessageConverters.ServerBuilder builder) {

        builder.addCustomConverter(dslJsonHttpMessageConverter).registerDefaults();
    }
}
