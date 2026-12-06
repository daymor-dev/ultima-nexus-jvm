/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.configuration.spring.account;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.account.BootstrapAdministrator;

/**
 * The account policy an operator sets in properties, used when the application declares no {@link AccountPolicy}.
 *
 * {@snippet :
 *
 * AccountPolicy policy = new PropertiesAccountPolicy(properties);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PropertiesAccountPolicy implements AccountPolicy {

    /** The configured policy. */
    private final AccountProperties.Policy policy;

    /** The configured administrator. */
    private final AccountProperties.Bootstrap bootstrap;

    /**
     * Creates the policy.
     *
     * @param properties the module's properties.
     */
    PropertiesAccountPolicy(final AccountProperties properties) {

        this.policy = Objects.requireNonNull(properties, "properties").policy();
        this.bootstrap = properties.bootstrap();
    }

    @Override
    public Set<String> defaultRoles() {

        return policy.defaultRoles();
    }

    @Override
    public boolean registrationOpen() {

        return policy.registrationOpen();
    }

    @Override
    public boolean emaillessFederatedAllowed() {

        return policy.emaillessFederated();
    }

    @Override
    public Optional<BootstrapAdministrator> bootstrapAdministrator() {

        if (bootstrap.username() == null || bootstrap.username().isBlank()) {

            return Optional.empty();
        }
        return Optional.of(new BootstrapAdministrator(bootstrap.username(), bootstrap.email(),
            Objects.requireNonNullElse(bootstrap.password(), ""), bootstrap.roles()));
    }
}
