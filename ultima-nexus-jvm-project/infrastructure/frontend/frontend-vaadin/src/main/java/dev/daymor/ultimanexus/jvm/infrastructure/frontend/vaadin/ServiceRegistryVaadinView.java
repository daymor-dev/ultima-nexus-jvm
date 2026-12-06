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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin;

import java.io.Serial;
import java.util.List;

import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceInstance;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceRegistryView;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiOpsText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiText;

/**
 * Read-only admin view listing which services the application can currently
 * reach and through how many instances.
 *
 * <p>
 * The Vaadin rendering of the neutral {@link ServiceRegistryView} snapshot.
 * When a call to a logical service fails, the first question is whether that
 * service resolves at all — this view answers it without a debugger or a log
 * dive.
 * </p>
 *
 * <p>
 * The snapshot is passed in rather than resolved here, so the view holds no
 * discovery logic and renders identically whether the names came from static
 * configuration or a live registry.
 * </p>
 *
 * {@snippet :
 *
 * ServiceRegistryView snapshot = ServiceRegistryView.of(resolver, List.of("billing"));
 *
 * ServiceRegistryVaadinView view = new ServiceRegistryVaadinView(snapshot);
 * }
 *
 * @author Malcolm Rozé
 * @see    ServiceRegistryView
 * @since  0.9.0
 */
public final class ServiceRegistryVaadinView extends VerticalLayout {

    /** The stable DOM id of the registry grid, for tests and styling. */
    public static final String GRID_ID = "un-service-registry";

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Builds the registry view over the given snapshot.
     *
     * @param snapshot the services and their current instances.
     */
    public ServiceRegistryVaadinView(final ServiceRegistryView snapshot) {

        super();
        add(new H2(VaadinText.of(UiOpsText.SERVICE_REGISTRY)));
        final Grid<ServiceRegistryView.Entry> grid = new Grid<>();
        grid.setId(GRID_ID);
        grid.addColumn(ServiceRegistryView.Entry::service).setHeader(VaadinText.of(UiOpsText.SERVICE));
        grid.addColumn(entry -> statusOf(entry.reachable())).setHeader(VaadinText.of(UiText.STATUS));
        grid.addColumn(ServiceRegistryView.Entry::instanceCount).setHeader(VaadinText.of(UiOpsText.INSTANCES));
        grid.addColumn(entry -> addressesOf(entry.instances())).setHeader(VaadinText.of(UiOpsText.ADDRESSES));
        grid.setItems(snapshot.entries());
        add(grid);
    }

    private static String statusOf(final boolean reachable) {

        if (reachable) {

            return "up";
        }
        return "unreachable";
    }

    private static String addressesOf(final List<ServiceInstance> instances) {

        return String.join(", ", instances.stream().map(ServiceInstance::baseUrl).toList());
    }
}
