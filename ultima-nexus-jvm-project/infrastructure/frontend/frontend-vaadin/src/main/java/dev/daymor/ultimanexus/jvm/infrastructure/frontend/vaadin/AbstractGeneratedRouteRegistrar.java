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
import java.util.Map;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.router.RouteConfiguration;
import com.vaadin.flow.server.ServiceInitEvent;
import com.vaadin.flow.server.SessionInitEvent;
import com.vaadin.flow.server.SessionInitListener;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.VaadinServiceInitListener;
import com.vaadin.flow.shared.Registration;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

/**
 * Registers a generated view's routes only when no hand-written route already
 * claims their paths — the Vaadin hand-written-page escape hatch.
 *
 * <p>
 * The generated views declare {@code @Route(registerAtStartup = false)}, so
 * Vaadin does not auto-register them and two routes never collide on one path at
 * startup. A generated per-entity registrar extends this base, supplying its view
 * classes and paths; this base then registers each path only when the
 * application-scope registry has none, so a hand-written {@code @Route("tickets")}
 * view transparently wins while every other generated view still registers. The
 * check is the documented Vaadin mechanism for letting an application route
 * override a framework one, so overriding a single view needs no change to the
 * generated code.
 * </p>
 *
 * <p>
 * That check is only meaningful once Vaadin's startup route scan has populated the
 * registry, and a service-init listener is not guaranteed to run after it: a
 * deployed application scans routes while building the servlet context and fires
 * service init afterwards, but a mocked Vaadin service — the one browserless UI
 * tests boot — initialises the service first and scans routes after. Registering
 * unconditionally at service init would therefore claim a path in the empty
 * registry of a mocked service and make the later scan fail on the hand-written
 * view that owns it. So an empty registry means the scan is still to come, and the
 * registration is deferred to the first session, which can only open once the
 * service is fully initialised. Either way the generated views register against a
 * registry the scan has already filled, and the same guard yields the path to a
 * hand-written view.
 * </p>
 *
 * {@snippet :
 * @Component
 * public final class TicketRouteRegistrar extends AbstractGeneratedRouteRegistrar {
 *
 *     public TicketRouteRegistrar() {
 *
 *         super(Map.of("tickets", TicketListView.class, "tickets/form", TicketFormView.class));
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public abstract class AbstractGeneratedRouteRegistrar implements VaadinServiceInitListener {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** FindBugs pattern for a transient field left null after deserialization. */
    private static final String TRANSIENT_FIELD = "SE_TRANSIENT_FIELD_NOT_RESTORED";

    /**
     * The generated routes to register, keyed by path. Transient because a service
     * listener is reconstructed rather than restored, and {@link Class} values are
     * not usefully serializable; the field is always supplied at construction.
     */
    @SuppressFBWarnings(
        value = TRANSIENT_FIELD,
        justification = "The route map is always supplied at construction; a service listener is never restored.")
    private final transient Map<String, Class<? extends Component>> routes;

    /**
     * Builds the registrar for the given path-to-view routes.
     *
     * @param generatedRoutes the generated routes to register, keyed by path
     */
    protected AbstractGeneratedRouteRegistrar(final Map<String, Class<? extends Component>> generatedRoutes) {

        this.routes = Map.copyOf(generatedRoutes);
    }

    @Override
    public final void serviceInit(final ServiceInitEvent event) {

        final RouteConfiguration configuration = RouteConfiguration.forApplicationScope();

        if (configuration.getAvailableRoutes().isEmpty()) {

            ScanCompletionListener.attach(event.getSource(), configuration, routes);
        } else {

            registerUnclaimedRoutes(configuration, routes);
        }
    }

    private static void registerUnclaimedRoutes(
        final RouteConfiguration configuration, final Map<String, Class<? extends Component>> generatedRoutes) {

        for (final Map.Entry<String, Class<? extends Component>> route: generatedRoutes.entrySet()) {

            if (configuration.getRoute(route.getKey(), List.of()).isEmpty()) {

                configuration.setAnnotatedRoute(route.getValue());
            }
        }
    }

    /**
     * Registers the generated routes when the first session opens, then detaches
     * itself.
     *
     * <p>
     * A session is only created once the service is fully initialised, so by then
     * the startup scan has run and committed whichever hand-written routes the
     * application declares — which is exactly the state the guard needs, and which
     * service init alone does not guarantee. The registry's own routes-changed
     * callback cannot be used instead: it fires from inside the update that is still
     * in progress, so a route registered from it lands in a configuration the
     * completing update then discards.
     * </p>
     *
     * <p>
     * A listener that removes its own registration cannot be a lambda, because the
     * registration only exists once the lambda has been handed to the service.
     * Holding it in a field makes the one-shot behaviour explicit, and keeping the
     * type static leaves it free of a reference to the registrar it was created
     * from.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class ScanCompletionListener implements SessionInitListener {

        /** Serialization version. */
        @Serial
        private static final long serialVersionUID = 1L;

        /** Justification for the transient state a session listener never restores. */
        private static final String NEVER_RESTORED
            = "The deferred registration state is always supplied when the listener is attached; a session listener "
                + "is never restored by deserialization.";

        /** The application-scope configuration the generated routes register into. */
        @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = NEVER_RESTORED)
        private final transient RouteConfiguration configuration;

        /** The generated routes to register once the scan has committed. */
        @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = NEVER_RESTORED)
        private final transient Map<String, Class<? extends Component>> routes;

        /** The registration this listener removes when it fires. */
        @SuppressFBWarnings(value = TRANSIENT_FIELD, justification = NEVER_RESTORED)
        private transient @Nullable Registration registration;

        private ScanCompletionListener(
            final RouteConfiguration routeConfiguration,
            final Map<String, Class<? extends Component>> generatedRoutes) {

            this.configuration = routeConfiguration;
            this.routes = generatedRoutes;
        }

        private static void attach(
            final VaadinService service, final RouteConfiguration configuration,
            final Map<String, Class<? extends Component>> generatedRoutes) {

            final ScanCompletionListener listener = new ScanCompletionListener(configuration, generatedRoutes);
            listener.registration = service.addSessionInitListener(listener);
        }

        @Override
        public void sessionInit(final SessionInitEvent event) {

            if (registration != null) {

                registration.remove();
            }
            registerUnclaimedRoutes(configuration, routes);
        }
    }
}
