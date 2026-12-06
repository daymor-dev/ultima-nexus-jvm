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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FederatedBrokerPropertiesConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FederatedBrokerPropertiesConfigTest {

    /** The runner holding only the configuration under test: no provider is registered. */
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(FederatedBrokerPropertiesConfig.class));

    @Test
    @DisplayName("Should bind the broker's configuration in broker mode even when no provider is registered")
    void shouldBindBrokerConfigurationWhenBrokerModeIsSelectedWithoutProvider() {

        runner
            .withPropertyValues("ultima-nexus.security.federated.mode=broker",
                "ultima-nexus.security.federated.broker.clients.web.kind=browser",
                "ultima-nexus.security.federated.broker.clients.web.redirect-uris=http://localhost:8081/callback")
            .run(context -> assertThat(context.getBean(FederatedBrokerProperties.class).browserClientIds())
                .containsExactly("web"));
    }

    @Test
    @DisplayName("Should bind nothing when broker mode is not selected")
    void shouldBindNothingWhenBrokerModeIsNotSelected() {

        runner.run(context -> assertThat(context).doesNotHaveBean(FederatedBrokerProperties.class));
    }
}
