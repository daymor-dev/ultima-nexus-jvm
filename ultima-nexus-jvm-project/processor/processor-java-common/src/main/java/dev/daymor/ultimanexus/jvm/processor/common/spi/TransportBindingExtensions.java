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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.ServiceLoader;

import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

/**
 * Registry of discovered {@link TransportBindingExtension} instances.
 *
 * <p>
 * Loaded once per processor initialisation via {@link ServiceLoader}.
 * Bindings are sorted by {@link TransportBindingExtension#order()}
 * ascending, with a stable alphabetical tiebreaker on fully qualified
 * class name so generated-source output is deterministic.
 * </p>
 *
 * {@snippet :
 *
 * TransportBindingExtensions bindings = TransportBindingExtensions.load(getClass().getClassLoader());
 *
 * bindings.bindEndpoint(serviceBuilder, TransportKind.GRPC);
 * }
 *
 * @author Malcolm Rozé
 * @see    TransportBindingExtension
 * @since  0.9.0
 */
public final class TransportBindingExtensions {

    /** Shared empty-registry instance returned by {@link #empty()}. */
    private static final TransportBindingExtensions EMPTY_INSTANCE = new TransportBindingExtensions(List.of());

    /** The sorted, immutable list of registered bindings. */
    private final List<TransportBindingExtension> bindings;

    private TransportBindingExtensions(final List<TransportBindingExtension> bindings) {

        this.bindings = List.copyOf(bindings);
    }

    /**
     * Loads all {@link TransportBindingExtension} services visible to
     * the given classloader.
     *
     * @param  classLoader the classloader to search; may be
     *                     {@code null} to use the system classloader
     * @return             a sorted registry, never {@code null}
     */
    public static TransportBindingExtensions load(final @Nullable ClassLoader classLoader) {

        final ServiceLoader<TransportBindingExtension> loader
            = ServiceLoader.load(TransportBindingExtension.class, classLoader);
        final List<TransportBindingExtension> collected = new ArrayList<>();

        for (final TransportBindingExtension binding: loader) {

            collected.add(binding);
        }
        return of(collected);
    }

    /**
     * Returns an empty registry with no registered bindings.
     *
     * @return the canonical empty registry
     */
    public static TransportBindingExtensions empty() {

        return EMPTY_INSTANCE;
    }

    /**
     * Creates a registry from an explicit list of bindings — primarily
     * for testing. The list is sorted by the same policy as
     * {@link #load(ClassLoader)}.
     *
     * @param  bindings the bindings to register
     * @return          the sorted registry
     */
    public static TransportBindingExtensions of(final List<TransportBindingExtension> bindings) {

        final List<TransportBindingExtension> copy = new ArrayList<>(bindings);
        copy.sort(Comparator.comparingInt(TransportBindingExtension::order)
            .thenComparing(binding -> binding.getClass().getName()));
        return new TransportBindingExtensions(copy);
    }

    /**
     * Returns whether the registry has no registered bindings.
     *
     * @return {@code true} if empty
     */
    public boolean isEmpty() {

        return bindings.isEmpty();
    }

    /**
     * Applies every registered binding to a generated transport
     * endpoint.
     *
     * @param endpoint  the endpoint type under construction
     * @param transport the transport the endpoint serves
     */
    public void bindEndpoint(final TypeSpec.Builder endpoint, final TransportKind transport) {

        for (final TransportBindingExtension binding: bindings) {

            binding.bindEndpoint(endpoint, transport);
        }
    }
}
