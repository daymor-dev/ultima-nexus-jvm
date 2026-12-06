/*
 * Copyright (C) 2026 daymor.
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
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.NavigableSet;
import java.util.Objects;
import java.util.TreeSet;

import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Scaffolds the application's Compose theme once per build, however many
 * entities render Compose screens.
 *
 * <p>
 * A theme is an application's, not an entity's: every generated screen wraps
 * itself in the same {@code AppTheme}, so there must be exactly one. Emitting
 * it beside each entity's screens produced one per package the moment an
 * application declared frontends in two packages — two files, two brands to
 * keep in step, and a composition root importing whichever it saw first.
 * </p>
 *
 * <p>
 * Each entity that renders Compose screens is {@linkplain #note noted} as it
 * is generated; when the round ends the theme is written once, into the
 * package the noted entities share. An application whose frontend entities
 * sit in one package gets the theme where it always was; one whose entities
 * span packages gets it at their common root, which is where the composition
 * root that wraps them all lives anyway. The processor is not incremental, so
 * every build sees every entity and the shared package is the same each time.
 * </p>
 *
 * <p>
 * Because it is never regenerated, a theme scaffolded before a capability
 * existed never gains it. The one that matters is the in-app appearance
 * choice: a theme that still follows the system ignores the choice, and every
 * screen stays dark on a dark system whatever the person picked. Such a theme
 * is reported with a note naming the fix, as stale screen scaffolds are.
 * </p>
 *
 * {@snippet :
 * emitter.note("com.example.shop.catalog", "com.example.shop.catalog.Product");
 * emitter.note("com.example.shop.orders", "com.example.shop.orders.Order");
 * emitter.writeIfNotEmpty(environment); // com/example/shop/frontend/compose/AppTheme.kt
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeThemeGenerator
 * @since  0.9.0
 */
public final class ComposeThemeEmitter {

    /** The call that reads the in-app appearance choice, which a theme predating it lacks. */
    static final String APPEARANCE_HOOK = "isDarkAppearance(";

    /** The packages of the entities rendering Compose screens, in first-seen order. */
    private final List<String> packages = new ArrayList<>();

    /** The entities rendering Compose screens, in first-seen order, which a note about the theme is attached to. */
    private final List<String> entities = new ArrayList<>();

    /** The offline repositories of the round, whose bundle is written beside the theme when the round ends. */
    private final ComposeOfflineDataEmitter offlineData = new ComposeOfflineDataEmitter();

    /** The application shell of the round, written beside the theme when the round ends. */
    private final ComposeShellEmitter shell = new ComposeShellEmitter();

    /**
     * The collector of what the application shell is generated from.
     *
     * @return the collector.
     */
    ComposeShellEmitter shellEmitter() {

        return shell;
    }

    /**
     * Records an entity that renders Compose screens.
     *
     * @param packageName the entity's package.
     * @param entityType  the entity's qualified name, which a note about the theme is reported against.
     */
    public void note(final String packageName, final String entityType) {

        packages.add(Objects.requireNonNull(packageName, "packageName"));
        entities.add(Objects.requireNonNull(entityType, "entityType"));
    }

    /**
     * The collector of the round's offline repositories.
     *
     * <p>
     * Written by {@link #writeIfNotEmpty} at the same moment as the theme, because both are the application's own
     * files, written once everything the round generates has been seen.
     * </p>
     *
     * @return the collector the bundle of offline repositories is gathered in.
     */
    ComposeOfflineDataEmitter offlineDataEmitter() {

        return offlineData;
    }

    /**
     * Whether nothing rendering Compose screens has been noted.
     *
     * @return {@code true} when there is no theme to write.
     */
    public boolean isEmpty() {

        return packages.isEmpty();
    }

    /**
     * Writes the theme once, into the package the noted entities share.
     *
     * <p>
     * Written once and never regenerated, like the screens: the file is the
     * application's to restyle, and a later build must not undo that.
     * </p>
     *
     * <p>
     * The module's offline bundle is written first, from the same round: it needs no entity to render screens.
     * </p>
     *
     * @param environment the host compiler services carrying the output options.
     */
    public void writeIfNotEmpty(final SourceEnvironment environment) {

        offlineData.writeIfNotEmpty(environment);
        shell.writeIfRequested(environment, offlineData.bundlePackage());

        if (packages.isEmpty()) {

            return;
        }
        final KmpOutput output = KmpOutput.forOptions(environment.options());

        if (!output.isActive()) {

            return;
        }
        final ComposeThemeGenerator theme = new ComposeThemeGenerator(commonPackage(packages), Map.of());

        if (output.writeOnce(theme.packageName(), theme.fileName(), theme.generate()).isEmpty()) {

            reportMissingAppearance(theme, output, environment);
        }
    }

    /**
     * Notes a kept theme that predates the in-app appearance choice.
     *
     * <p>
     * A note rather than a warning, for the reason the stale screen scaffolds
     * give: the condition was not caused by this build, and a warning would fail
     * a {@code -Werror} consumer for something they did not do.
     * </p>
     *
     * @param theme       the theme that would have been written.
     * @param output      where the kept file is read back from.
     * @param environment the host compiler services the note is reported through.
     */
    private void reportMissingAppearance(
        final ComposeThemeGenerator theme, final KmpOutput output, final SourceEnvironment environment) {

        final boolean stale = output.read(theme.packageName(), theme.fileName())
            .filter(kept -> !kept.contains(APPEARANCE_HOOK))
            .isPresent();

        if (!stale) {

            return;
        }
        environment.findType(entities.getFirst())
            .ifPresent(source -> environment.note(theme.fileName()
                + " was written before the in-app light/dark choice existed, and is never regenerated, so the "
                + "choice cannot reach it: the screens follow the system whatever is picked. Default its "
                + "darkTheme parameter to isDarkAppearance() from dev.daymor.ultimanexus.kmp.frontend, or delete "
                + "the file to have it scaffolded again.", source));
    }

    /**
     * The longest package prefix the given packages share.
     *
     * <p>
     * Compared segment by segment rather than character by character, so
     * {@code com.example.shop} and {@code com.example.shopping} share
     * {@code com.example}, not {@code com.example.shop}. Packages with no
     * segment in common — an application assembled from unrelated roots —
     * fall back to the first in sorted order, so the answer is still one
     * package and still the same on every build.
     * </p>
     *
     * @param  packageNames the packages, at least one.
     * @return              the shared prefix, or the first package when there is none.
     */
    static String commonPackage(final Collection<String> packageNames) {

        final NavigableSet<String> sorted = new TreeSet<>(packageNames);
        final String[] first = sorted.first().split("\\.");
        final String[] last = sorted.last().split("\\.");
        int shared = 0;

        // Sorted lexicographically, the first and last entries bound every other: any segment those
        // two share is shared by everything between them, so one comparison settles the whole set.
        while (shared < first.length && shared < last.length && first[shared].equals(last[shared])) {

            shared++;
        }

        if (shared == 0) {

            return sorted.first();
        }

        return String.join(".", List.of(first).subList(0, shared));
    }
}
