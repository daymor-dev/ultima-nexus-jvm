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

package dev.daymor.ultimanexus.jvm.configuration.spring.frontend;

import java.util.List;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceResolverPort;
import dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx.ServiceRegistryHtmxController;

/**
 * Spring Boot auto-configuration that serves the read-only service-registry
 * admin page.
 *
 * <p>
 * When a call to a logical service fails, the first question is whether that
 * service resolves at all. This page answers it: which services the
 * application knows about, whether each is currently reachable, and through
 * which instances.
 * </p>
 *
 * <p>
 * It is opt-in through {@code ultima-nexus.frontend.service-registry.services},
 * for two reasons. The page is an operator surface that exposes internal
 * addresses, so it should never appear merely because a frontend and a
 * resolver happen to be present; and a resolver can only be asked about names
 * it is given — neither static configuration nor a registry offers a reliable
 * "every service this application might call" listing.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.frontend.service-registry.services = billing,logistics
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendProperties
 * @since  0.9.0
 */
@AutoConfiguration(after = FrontendAutoConfig.class)
public class ServiceRegistryViewAutoConfig {

    /** The property listing the services the page reports on. */
    private static final String SERVICES_PROPERTY = "ultima-nexus.frontend.service-registry.services";

    /**
     * Wires the htmx registry page, active only when the htmx backend is on
     * the classpath and services are configured.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(ServiceRegistryHtmxController.class)
    @ConditionalOnProperty(name = SERVICES_PROPERTY)
    public static class HtmxServiceRegistryConfiguration {

        /**
         * Registers the controller serving the registry page.
         *
         * @param  resolver   the active service resolver.
         * @param  properties the bound {@code ultima-nexus.frontend.*}
         *                    properties.
         * @return            the htmx registry controller.
         */
        @Bean
        @ConditionalOnBean(ServiceResolverPort.class)
        @ConditionalOnMissingBean
        public ServiceRegistryHtmxController ultimaNexusServiceRegistryHtmxController(
            final ServiceResolverPort resolver, final FrontendProperties properties) {

            final List<String> services = properties.serviceRegistry().services();
            return new ServiceRegistryHtmxController(resolver, services);
        }
    }
}
