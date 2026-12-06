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

package dev.daymor.ultimanexus.jvm.configuration.spring.bulk.core;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkPreferHeaderParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestParser;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkResponseEncoder;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkSafetyValidator;

/**
 * Registers the stack-neutral bulk helpers: the bound {@link BulkProperties} and the parsers, validator and
 * encoder a generated bulk controller resolves each request through.
 *
 * <p>
 * Neither the servlet nor the reactive stack is touched here, so one registration serves both: the blocking
 * auto-configuration adds its transaction executor and idempotency filter on top, the reactive one its
 * item-validation advice.
 * </p>
 *
 * {@snippet :
 *
 * // Registered through AutoConfiguration.imports - no application code.
 * // ultima-nexus.bulk.safety.max-items-per-request=250
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkProperties
 * @since  0.9.0
 */
@AutoConfiguration
@EnableConfigurationProperties(BulkConfigurationProperties.class)
public class BulkCoreAutoConfig {

    /**
     * Binds the {@code ultima-nexus.bulk.*} properties.
     *
     * @param  properties the bound configuration properties.
     * @return            the infrastructure-level bulk properties.
     */
    @Bean
    @ConditionalOnMissingBean
    public BulkProperties bulkProperties(final BulkConfigurationProperties properties) {

        return properties.toInfrastructureProperties();
    }

    /**
     * Registers the {@code Prefer:} header parser.
     *
     * @return the parser.
     */
    @Bean
    @ConditionalOnMissingBean
    public BulkPreferHeaderParser bulkPreferHeaderParser() {

        return new BulkPreferHeaderParser();
    }

    /**
     * Registers the safety validator.
     *
     * @return the validator.
     */
    @Bean
    @ConditionalOnMissingBean
    public BulkSafetyValidator bulkSafetyValidator() {

        return new BulkSafetyValidator();
    }

    /**
     * Registers the response encoder.
     *
     * @return the encoder.
     */
    @Bean
    @ConditionalOnMissingBean
    public BulkResponseEncoder bulkResponseEncoder() {

        return new BulkResponseEncoder();
    }

    /**
     * Registers the bulk request parser.
     *
     * @return the parser.
     */
    @Bean
    @ConditionalOnMissingBean
    public BulkRequestParser bulkRequestParser() {

        return new BulkRequestParser();
    }
}
