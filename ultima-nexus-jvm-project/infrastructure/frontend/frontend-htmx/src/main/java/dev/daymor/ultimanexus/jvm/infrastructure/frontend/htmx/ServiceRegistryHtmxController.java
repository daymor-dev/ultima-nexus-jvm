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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.List;

import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceRegistryView;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceResolverPort;

/**
 * Serves the read-only service-registry admin page for the htmx frontend.
 *
 * <p>
 * The htmx peer of the Vaadin registry view, rendering the same neutral
 * {@link ServiceRegistryView} snapshot. When a call to a logical service
 * fails, the first question is whether that service resolves at all — this
 * page answers it without a debugger or a log dive.
 * </p>
 *
 * <p>
 * The snapshot is taken per request rather than cached: a page whose whole
 * purpose is showing what is reachable right now would be actively
 * misleading if it answered from a stale copy.
 * </p>
 *
 * {@snippet :
 * // GET /ui/service-registry renders the page for the configured services.
 * }
 *
 * @author Malcolm Rozé
 * @see    ServiceRegistryView
 * @since  0.9.0
 */
@HtmxView
public class ServiceRegistryHtmxController {

    /** The path the registry page is served at. */
    private static final String PATH = "/ui/service-registry";

    /** The Thymeleaf view rendering the snapshot. */
    private static final String TEMPLATE = "ultima-nexus-frontend/service-registry";

    /** The model attribute carrying the page title. */
    private static final String TITLE_ATTRIBUTE = "title";

    /** The model attribute carrying the per-service entries. */
    private static final String SERVICES_ATTRIBUTE = "unServices";

    /** The page title. */
    private static final String TITLE = "Service registry";

    /** Resolves each logical service to the instances currently serving it. */
    private final ServiceResolverPort resolver;

    /** The logical service names the page reports on. */
    private final List<String> services;

    /**
     * Creates the controller over the active resolver and the services to
     * report on.
     *
     * @param serviceResolver the active service resolver.
     * @param serviceNames    the logical service names to report on.
     */
    public ServiceRegistryHtmxController(final ServiceResolverPort serviceResolver, final List<String> serviceNames) {

        this.resolver = serviceResolver;
        this.services = List.copyOf(serviceNames);
    }

    /**
     * Renders which services are currently reachable and through which
     * instances.
     *
     * @param  model the view model the snapshot is placed into.
     * @return       the registry view name.
     */
    @GetMapping(PATH)
    public String registry(final Model model) {

        model.addAttribute(TITLE_ATTRIBUTE, TITLE);
        model.addAttribute(SERVICES_ATTRIBUTE, ServiceRegistryView.of(resolver, services).entries());
        return TEMPLATE;
    }
}
