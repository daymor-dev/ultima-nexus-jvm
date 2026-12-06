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

package dev.daymor.ultimanexus.jvm.configuration.spring.webflux.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.ReactiveTransactionManager;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service.ReactiveWriteTransaction;

/**
 * Spring Boot auto-configuration for the framework's reactive services.
 *
 * <p>
 * Registers the {@link ReactiveWriteTransaction} every generated reactive
 * service injects. It is bound to the application's
 * {@link ReactiveTransactionManager} when there is one, and passes writes
 * through unchanged when there is not, so a reactive application with no
 * transactional store still starts. An application that needs different
 * transaction attributes declares its own {@code ReactiveWriteTransaction}.
 * </p>
 *
 * {@snippet :
 *
 * // Registered through AutoConfiguration.imports — no application code.
 * // Every generated reactive service then receives the seam:
 * public TrackService(final TrackOutputPort outputPort, final ReactiveWriteTransaction writeTransaction) {
 *
 *     // ...
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveWriteTransaction
 * @since  0.9.0
 */
@AutoConfiguration
public class ReactiveServiceAutoConfig {

    /**
     * Registers the seam that opens a transaction inside a reactive write's
     * own chain.
     *
     * <p>
     * The manager is looked up when the bean is created rather than through a
     * condition, so no ordering against the store's own auto-configuration is
     * needed: by the time beans are instantiated every definition is known.
     * </p>
     *
     * @param  transactionManagers the reactive transaction manager, absent in
     *                             a store-free reactive application.
     * @return                     the reactive write-transaction seam.
     */
    @Bean
    @ConditionalOnMissingBean
    public ReactiveWriteTransaction ultimaNexusReactiveWriteTransaction(
        final ObjectProvider<ReactiveTransactionManager> transactionManagers) {

        return new ReactiveWriteTransaction(transactionManagers.getIfAvailable());
    }
}
