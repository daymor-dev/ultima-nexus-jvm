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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.identity.AbstractIdentityMethodBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.migration.SpecialColumn;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Registry of discovered {@link EntityGenerationExtension} instances.
 *
 * <p>
 * Loaded once per processor initialisation via
 * {@link ServiceLoader}. Extensions are sorted by
 * {@link EntityGenerationExtension#order()} ascending (lower runs
 * first), with a stable alphabetical tiebreaker on fully qualified
 * class name so generated-source output is deterministic.
 * </p>
 *
 * {@snippet :
 *
 * EntityGenerationExtensions registry = EntityGenerationExtensions.load(getClass().getClassLoader());
 *
 * registry.forEach(ext -> ext.contributeClassAnnotations(typeBuilder, context));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EntityGenerationExtensions {

    /** Shared empty-registry instance returned by {@link #empty()}. */
    private static final EntityGenerationExtensions EMPTY_INSTANCE = new EntityGenerationExtensions(List.of());

    /** The sorted, immutable list of registered extensions. */
    private final List<EntityGenerationExtension> extensions;

    private EntityGenerationExtensions(final List<EntityGenerationExtension> extensions) {

        this.extensions = List.copyOf(extensions);
    }

    /**
     * Loads all {@link EntityGenerationExtension} services visible to
     * the given classloader.
     *
     * @param  classLoader the classloader to search; may be
     *                     {@code null} to use the system classloader
     * @return             a sorted registry, never {@code null}
     */
    public static EntityGenerationExtensions load(final @Nullable ClassLoader classLoader) {

        final ServiceLoader<EntityGenerationExtension> loader
            = ServiceLoader.load(EntityGenerationExtension.class, classLoader);
        final List<EntityGenerationExtension> collected = new ArrayList<>();

        for (final EntityGenerationExtension ext: loader) {

            collected.add(ext);
        }
        collected.sort(
            Comparator.comparingInt(EntityGenerationExtension::order).thenComparing(ext -> ext.getClass().getName()));
        return new EntityGenerationExtensions(collected);
    }

    /**
     * Returns an empty registry with no registered extensions.
     *
     * @return the canonical empty registry
     */
    public static EntityGenerationExtensions empty() {

        return EMPTY_INSTANCE;
    }

    /**
     * Creates a registry from an explicit list of extensions —
     * primarily for testing. The list is sorted by the same policy
     * as {@link #load(ClassLoader)}.
     *
     * @param  extensions the extensions to register
     * @return            the sorted registry
     */
    public static EntityGenerationExtensions of(final List<EntityGenerationExtension> extensions) {

        final List<EntityGenerationExtension> copy = new ArrayList<>(extensions);
        copy.sort(
            Comparator.comparingInt(EntityGenerationExtension::order).thenComparing(ext -> ext.getClass().getName()));
        return new EntityGenerationExtensions(copy);
    }

    /**
     * Returns whether the registry has no registered extensions.
     *
     * @return {@code true} if empty
     */
    public boolean isEmpty() {

        return extensions.isEmpty();
    }

    /**
     * Returns the number of registered extensions.
     *
     * @return the count
     */
    public int size() {

        return extensions.size();
    }

    /**
     * Returns the registered extensions as an unmodifiable list,
     * sorted by {@link EntityGenerationExtension#order()}.
     *
     * @return the extensions list
     */
    public List<EntityGenerationExtension> asList() {

        return extensions;
    }

    /**
     * Invokes the given action on every registered extension in
     * order.
     *
     * @param action the action to perform
     */
    public void forEach(final Consumer<? super EntityGenerationExtension> action) {

        for (final EntityGenerationExtension ext: extensions) {

            action.accept(ext);
        }
    }

    /**
     * Collects the framework-injected special columns every registered
     * extension contributes for the given entity, in extension order.
     *
     * <p>
     * A column two stores of the same entity both contribute, such as the
     * tenant discriminator every store names alike, is listed once: a table
     * holds a column once.
     * </p>
     *
     * @param  metadata the entity whose special columns are requested
     * @return          the aggregated special columns, never
     *                  {@code null}
     */
    public List<SpecialColumn> specialColumns(final EntityMetadata metadata) {

        final Set<SpecialColumn> columns = new LinkedHashSet<>();

        for (final EntityGenerationExtension ext: extensions) {

            columns.addAll(ext.specialColumns(metadata));
        }
        return List.copyOf(columns);
    }

    /**
     * Aggregates the source-aware special columns of every registered
     * extension, in registration order.
     *
     * {@snippet :
     *
     * List<SpecialColumn> columns = extensions.specialColumns(metadata, sourceType, environment);
     * }
     *
     * @param  metadata    the entity whose special columns are requested.
     * @param  sourceType  the entity's source declaration.
     * @param  environment the host compiler services.
     * @return             the aggregated special columns, never {@code null}.
     */
    public List<SpecialColumn> specialColumns(
        final EntityMetadata metadata, final SourceType sourceType, final SourceEnvironment environment) {

        final Set<SpecialColumn> columns = new LinkedHashSet<>();

        for (final EntityGenerationExtension ext: extensions) {

            columns.addAll(ext.specialColumns(metadata, sourceType, environment));
        }
        return List.copyOf(columns);
    }

    /**
     * Returns whether any registered extension satisfies the given
     * predicate.
     *
     * @param  predicate the predicate to test
     * @return           {@code true} if at least one extension
     *                   matches
     */
    public boolean anyMatch(final Predicate<? super EntityGenerationExtension> predicate) {

        for (final EntityGenerationExtension ext: extensions) {

            if (predicate.test(ext)) {

                return true;
            }
        }
        return false;
    }

    /**
     * Resolves the vendor-specific identity-method builder by
     * returning the first non-{@code null} value produced by a
     * registered extension's
     * {@link EntityGenerationExtension#identityMethodBuilder()}.
     *
     * @return the first matching builder, or {@code null} when no
     *         extension contributes one
     */
    public @Nullable AbstractIdentityMethodBuilder resolveIdentityMethodBuilder() {

        for (final EntityGenerationExtension ext: extensions) {

            final AbstractIdentityMethodBuilder builder = ext.identityMethodBuilder();

            if (builder != null) {

                return builder;
            }
        }
        return null;
    }
}
