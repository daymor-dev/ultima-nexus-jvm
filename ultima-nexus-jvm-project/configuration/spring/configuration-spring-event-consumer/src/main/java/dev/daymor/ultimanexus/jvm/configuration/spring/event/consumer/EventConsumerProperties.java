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

package dev.daymor.ultimanexus.jvm.configuration.spring.event.consumer;

import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import dev.daymor.ultimanexus.jvm.application.contract.event.MessagingPrincipal;

/**
 * Configuration of the generated message consumers, bound from
 * {@code ultima-nexus.messaging.consumer.*}.
 *
 * <p>
 * A broker message carries no principal the consumer could trust, so the
 * consumers act for one service principal named here. Its roles decide which
 * restricted fields an inbound command may write; the default holds no role,
 * so a deployment that configures nothing writes no restricted field.
 * </p>
 *
 * {@snippet lang="properties" :
 * ultima-nexus.messaging.consumer.principal.name = payroll-importer
 * ultima-nexus.messaging.consumer.principal.roles = PAYROLL
 * }
 *
 * @param  principal the service principal the consumers act for.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@ConfigurationProperties("ultima-nexus.messaging.consumer")
public record EventConsumerProperties(@DefaultValue Principal principal) {

    /**
     * The service principal inbound commands are written as.
     *
     * @param  name  the name the principal is known by.
     * @param  roles the roles it holds; empty by default.
     * @author       Malcolm Rozé
     * @since        0.9.0
     */
    public record Principal(
        @DefaultValue(MessagingPrincipal.ANONYMOUS_NAME) String name, @DefaultValue Set<String> roles) {

        /**
         * Canonical constructor copying the roles, so the configured set cannot
         * be changed through this record.
         *
         * @param name  the name the principal is known by.
         * @param roles the roles it holds.
         */
        public Principal {

            roles = Set.copyOf(roles);
        }

        /**
         * Returns the configured principal as the consumers use it.
         *
         * @return the messaging principal.
         */
        public MessagingPrincipal toMessagingPrincipal() {

            return new MessagingPrincipal(name, roles);
        }
    }
}
