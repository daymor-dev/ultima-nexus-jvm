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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import dev.daymor.ultimanexus.jvm.processor.common.spi.TransportBindingExtensions;

/**
 * The host framework's transport bindings, discovered once per
 * processor.
 *
 * <p>
 * Every generated transport endpoint needs the same registry, and a
 * lookup per entity would repeat the service scan for no benefit — so
 * the discovery happens here and both the gRPC and GraphQL emission
 * sites read this.
 * </p>
 *
 * {@snippet :
 *
 * StackTransportBindings.get().bindEndpoint(type, TransportKind.GRPC);
 * }
 *
 * @author Malcolm Rozé
 * @see    TransportBindingExtensions
 * @since  0.9.0
 */
final class StackTransportBindings {

    /**
     * The discovered bindings.
     *
     * <p>
     * Resolved from this module's own classloader rather than the
     * compilation classpath: the binding that applies is the one shipped
     * alongside the processor doing the generating, so the PMD advice
     * about a container's context classloader does not apply.
     * </p>
     */
    @SuppressWarnings("PMD.UseProperClassLoader")
    private static final TransportBindingExtensions BINDINGS
        = TransportBindingExtensions.load(StackTransportBindings.class.getClassLoader());

    private StackTransportBindings() {

        // Not instantiable
    }

    /**
     * Returns the discovered transport bindings.
     *
     * @return the registry, never {@code null}.
     */
    static TransportBindingExtensions get() {

        return BINDINGS;
    }
}
