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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Collects the offline repositories of a build and writes the module's one {@code OfflineData} bundle when the round
 * ends.
 *
 * <p>
 * Like the theme, the bundle belongs to the application and not to an entity: it lists every entity at once, so it can
 * only be written after all of them have been seen. Each entity that gets an offline repository is
 * {@linkplain #note noted} as it is generated; when the round ends the bundle is written once, into the compose package
 * of the packages the noted entities share. Unlike the theme it is regenerated on every build, because it holds
 * nothing the application edits.
 * </p>
 *
 * <p>
 * Two entities with the same simple name in different packages would need the same property, so that is an error
 * naming both, rather than a bundle that does not compile in another toolchain.
 * </p>
 *
 * {@snippet :
 * emitter.note(packageName, entityType, ComposeOfflineDataGenerator.Entry.of("Ticket", storeGenerator));
 * emitter.writeIfNotEmpty(environment); // com/example/shop/frontend/compose/OfflineData.kt
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeOfflineDataGenerator
 * @since  0.9.0
 */
public final class ComposeOfflineDataEmitter {

    /** The packages of the noted entities, in first-seen order. */
    private final List<String> packages = new ArrayList<>();

    /** The qualified source names of the noted entities, parallel to the packages. */
    private final List<String> sources = new ArrayList<>();

    /** The noted repositories, parallel to the packages. */
    private final List<ComposeOfflineDataGenerator.Entry> entries = new ArrayList<>();

    /**
     * Records an entity that has an offline repository.
     *
     * @param packageName the entity's package.
     * @param entityType  the entity's qualified name, which a diagnostic is reported against.
     * @param entry       the repository as the bundle wires it.
     */
    void note(final String packageName, final String entityType, final ComposeOfflineDataGenerator.Entry entry) {

        packages.add(Objects.requireNonNull(packageName, "packageName"));
        sources.add(Objects.requireNonNull(entityType, "entityType"));
        entries.add(Objects.requireNonNull(entry, "entry"));
    }

    /**
     * The package the bundle is written into.
     *
     * @return the compose package of the packages the noted entities share, or {@code null} when none is noted.
     */
    @Nullable
    String bundlePackage() {

        if (packages.isEmpty()) {

            return null;
        }
        return ComposeThemeEmitter.commonPackage(packages) + ComposeStateGenerator.COMPOSE_SUBPACKAGE;
    }

    /**
     * Whether nothing with an offline repository has been noted.
     *
     * @return {@code true} when there is no bundle to write.
     */
    public boolean isEmpty() {

        return entries.isEmpty();
    }

    /**
     * Writes the bundle, listing the repositories in the order of their entity names so the file is the same on every
     * build.
     *
     * @param environment the host compiler services carrying the output options.
     */
    public void writeIfNotEmpty(final SourceEnvironment environment) {

        final KmpOutput output = KmpOutput.forOptions(environment.options());

        if (entries.isEmpty() || !output.isActive() || reportDuplicates(environment)) {

            return;
        }
        final List<ComposeOfflineDataGenerator.Entry> sorted = entries.stream()
            .sorted(Comparator.comparing(ComposeOfflineDataGenerator.Entry::entity)
                .thenComparing(ComposeOfflineDataGenerator.Entry::repositoryType))
            .toList();
        final ComposeOfflineDataGenerator bundle = new ComposeOfflineDataGenerator(
            ComposeThemeEmitter.commonPackage(packages) + ComposeStateGenerator.COMPOSE_SUBPACKAGE, sorted);

        output.write(bundle.packageName(), bundle.fileName(), bundle.generate());
    }

    private boolean reportDuplicates(final SourceEnvironment environment) {

        final Set<String> seen = new HashSet<>();
        boolean duplicated = false;

        for (int index = 0; index < entries.size(); index++) {

            final String property = entries.get(index).property();

            if (!seen.add(property)) {

                final String entity = entries.get(index).entity();
                duplicated = true;
                environment.findType(sources.get(index))
                    .ifPresent(source -> environment.error("Two entities named "
                        + entity
                        + " have offline repositories, and the module's "
                        + ComposeOfflineDataGenerator.BUNDLE_NAME
                        + " would expose both as `"
                        + property
                        + "`. Rename one of them.", source));
            }
        }
        return duplicated;
    }
}
