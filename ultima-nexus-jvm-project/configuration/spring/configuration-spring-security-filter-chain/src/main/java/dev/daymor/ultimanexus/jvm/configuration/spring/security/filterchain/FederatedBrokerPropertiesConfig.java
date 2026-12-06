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

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * Binds the broker's configuration whenever broker mode is selected.
 *
 * <p>
 * The broker's routes need a provider registration and are installed only
 * when one exists, but its configuration does not: an application's broker
 * hook reads the configured clients, and a deployment — or a test — with no
 * provider set up must still be able to build that hook. The configuration is
 * therefore bound on the mode alone, on both web stacks.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.security.federated.mode = broker
 * ultima-nexus.security.federated.broker.clients.web.kind = browser
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@AutoConfiguration(before = {
    FederatedBrokerConfig.class, ReactiveFederatedBrokerConfig.class
})
@ConditionalOnProperty(
    prefix = FederatedBrokerProperties.MODE_PREFIX,
    name = FederatedBrokerProperties.MODE_NAME,
    havingValue = FederatedBrokerProperties.BROKER_MODE)
@EnableConfigurationProperties(FederatedBrokerProperties.class)
public class FederatedBrokerPropertiesConfig {
    // Registers the configuration properties only.
}
