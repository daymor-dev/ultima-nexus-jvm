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

package dev.daymor.ultimanexus.jvm.configuration.spring.webhook;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.ObjectMapper;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.StandardWebhookSigner;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRetryPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookSigner;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookCredentialFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookPayloadWriter;

/**
 * Publishes the beans both the stores and the pipeline depend on.
 *
 * <p>
 * Held apart from the pipeline's own configuration because of ordering: the
 * stores need these beans, and the pipeline needs the stores. Declaring all
 * of them together would require this configuration to run both before and
 * after the store ones, which cannot be satisfied.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    WebhookAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration
@EnableConfigurationProperties({
    WebhookProperties.class, WebhookEndpointProperties.class
})
public class WebhookSupportAutoConfig {

    /**
     * Publishes the factory minting subscription identifiers and secrets.
     *
     * @return the credential factory.
     */
    @Bean
    @ConditionalOnMissingBean(WebhookCredentialFactory.class)
    public WebhookCredentialFactory ultimaNexusWebhookCredentialFactory() {

        return new WebhookCredentialFactory();
    }

    /**
     * Publishes the Standard Webhooks signer.
     *
     * @return the signer every delivery is signed with.
     */
    @Bean
    @ConditionalOnMissingBean(WebhookSigner.class)
    public WebhookSigner ultimaNexusWebhookSigner() {

        return new StandardWebhookSigner();
    }

    /**
     * Publishes the writer rendering the delivered body.
     *
     * @param  objectMapper the mapper the entity is serialized through.
     * @return              the payload writer.
     */
    @Bean
    @ConditionalOnMissingBean(WebhookPayloadWriter.class)
    public WebhookPayloadWriter ultimaNexusWebhookPayloadWriter(final ObjectMapper objectMapper) {

        return new WebhookPayloadWriter(objectMapper);
    }

    /**
     * Publishes the configured retry schedule.
     *
     * @param  properties the per-environment values.
     * @return            the retry policy the pipeline applies.
     */
    @Bean
    @ConditionalOnMissingBean(WebhookRetryPolicy.class)
    public WebhookRetryPolicy ultimaNexusWebhookRetryPolicy(final WebhookProperties properties) {

        return properties.toRetryPolicy();
    }

    /**
     * Publishes the policy deciding which endpoints a subscription may name, built from
     * {@code ultima-nexus.webhook.endpoint.*}.
     *
     * <p>
     * Unconditional on the stores: the generated registration controllers, blocking and reactive, take it, and an
     * application that publishes its own bean replaces it for both the registration check and the delivery check.
     * </p>
     *
     * @param  properties the webhook settings.
     * @return            the endpoint policy.
     */
    @Bean
    @ConditionalOnMissingBean(WebhookEndpointPolicy.class)
    public WebhookEndpointPolicy ultimaNexusWebhookEndpointPolicy(final WebhookEndpointProperties properties) {

        return properties.toPolicy();
    }
}
