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

package dev.daymor.ultimanexus.jvm.processor.common.spi;

import com.squareup.javapoet.TypeSpec;

/**
 * Extension point contributed by an application-framework module to
 * bind a generated transport endpoint into that framework's component
 * model.
 *
 * <p>
 * A transport generator — the gRPC service, the GraphQL controller —
 * builds an endpoint class that is otherwise framework-neutral: it
 * calls the entity's input ports and speaks the transport's own
 * protocol types, neither of which belongs to any application
 * framework. The single thing it cannot know is how the host framework
 * is told "this class is a component, please register it". Spring
 * stamps {@code @Service} or {@code @Controller}; another framework
 * uses {@code @ApplicationScoped}, {@code @Singleton}, or a
 * registration call.
 * </p>
 *
 * <p>
 * That one decision is what this SPI carries, which is why the
 * interface is deliberately this small. It is the transport peer of
 * {@link EntityGenerationExtension}: where that SPI keeps a persistence
 * vendor out of the neutral entity emitters, this one keeps an
 * application framework out of the neutral transport emitters, so a
 * non-Spring backend implements the SPI rather than forking a
 * generator.
 * </p>
 *
 * <p>
 * Implementations are discovered via {@link java.util.ServiceLoader}
 * and applied in {@link #order()} order. The method has a no-op
 * default, so a binding that needs to contribute to only one transport
 * overrides only that case.
 * </p>
 *
 * {@snippet :
 *
 * public final class SpringTransportBindingExtension implements TransportBindingExtension {
 *
 *     @Override
 *     public void bindEndpoint(final TypeSpec.Builder endpoint, final TransportKind transport) {
 *
 *         endpoint.addAnnotation(switch (transport) {
 *
 *             case GRPC -> ClassName.get("org.springframework.stereotype", "Service");
 *             case GRAPHQL -> ClassName.get("org.springframework.stereotype", "Controller");
 *         });
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    TransportBindingExtensions
 * @see    TransportKind
 * @since  0.9.0
 */
public interface TransportBindingExtension {

    /** The default priority — bindings with a lower value run first. */
    int DEFAULT_ORDER = 100;

    /**
     * Returns the priority for ordering among other registered
     * bindings; lower values run first, with a stable alphabetical
     * tiebreaker on class name so emission stays deterministic.
     *
     * @return the priority, defaults to {@link #DEFAULT_ORDER}
     */
    default int order() {

        return DEFAULT_ORDER;
    }

    /**
     * Contributes the host framework's component-registration
     * annotations to a generated transport endpoint.
     *
     * <p>
     * Called once per generated endpoint class, before the type is
     * built. An implementation that does not bind the given transport
     * leaves the builder untouched.
     * </p>
     *
     * @param endpoint  the endpoint type under construction
     * @param transport the transport the endpoint serves
     */
    default void bindEndpoint(final TypeSpec.Builder endpoint, final TransportKind transport) {

        // No binding contributed by default
    }
}
