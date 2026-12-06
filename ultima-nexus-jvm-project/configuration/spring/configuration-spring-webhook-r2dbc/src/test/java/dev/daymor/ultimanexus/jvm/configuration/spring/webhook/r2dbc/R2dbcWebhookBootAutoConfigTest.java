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

package dev.daymor.ultimanexus.jvm.configuration.spring.webhook.r2dbc;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.r2dbc.autoconfigure.R2dbcAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import tools.jackson.databind.ObjectMapper;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookDeliveryPort;
import dev.daymor.ultimanexus.jvm.application.contract.webhook.ReactiveWebhookSubscriptionPort;
import dev.daymor.ultimanexus.jvm.configuration.spring.webhook.WebhookSupportAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook.ReactiveWebhookDeliveryPipeline;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook.ReactiveWebhookSchemaInitializer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.mock;

/**
 * Boot-context test proving the reactive webhook wiring stands on Spring
 * Boot's real R2DBC auto-configuration alone.
 *
 * <p>
 * Only Boot's connection factory is present — no Spring Data R2DBC and so no
 * {@code DatabaseClient} bean. A configuration that required that bean would
 * be skipped here without a word, leaving an application's webhook registry
 * unwired; the stores and pipeline existing is what proves it does not.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcWebhookBootAutoConfigTest {

    /** Boot-context runner over an in-memory R2DBC database created by Boot's own auto-configuration. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withPropertyValues("spring.r2dbc.url=r2dbc:h2:mem:///webhooks")
            .withBean(ObjectMapper.class, ObjectMapper::new)
            .withBean(ReactiveWebhookSchemaInitializer.class, () -> mock(ReactiveWebhookSchemaInitializer.class))
            .withConfiguration(AutoConfigurations.of(R2dbcAutoConfiguration.class, WebhookSupportAutoConfig.class,
                R2dbcWebhookAutoConfig.class, ReactiveWebhookAutoConfig.class));

    @Test
    void shouldWireTheStoresAndPipelineWhenBootProvidesOnlyTheConnectionFactory() {

        runner.run(context -> assertThat(context).hasSingleBean(ReactiveWebhookSubscriptionPort.class)
            .hasSingleBean(ReactiveWebhookDeliveryPort.class)
            .hasSingleBean(ReactiveWebhookDeliveryPipeline.class));
    }
}
