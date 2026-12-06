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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.source.MetaAnnotationScope;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reports whether a declaration carries a generation trigger, directly or
 * through a bundling annotation.
 *
 * <p>
 * A bundle such as {@code @CrudApi} exists so one annotation declares a whole
 * stack. Asking a compiler for the declarations annotated with the trigger
 * finds only the direct uses: the bundle carries the trigger, so a type using
 * the bundle carries it only transitively. Resolving that here lets a front end
 * whose discovery is annotation-by-name still see the bundled uses.
 * </p>
 *
 * <p>
 * A bundle need not be the framework's: an application may declare its own in
 * its own package — {@code @TeamCrud} meta-annotated with
 * {@code @GenerateStack}, {@code @Secured} and {@code @PersistJpa} — and it
 * resolves the same way, as may a bundle composed of other bundles.
 * </p>
 *
 * {@snippet :
 *
 * if (SourceTriggerBundles.carries(type, STACK_ANNOTATION)) {
 *
 *     generateStackFor(type);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SourceTriggerBundles {

    /** The package every framework annotation is declared in. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    private SourceTriggerBundles() {

        // Not instantiable
    }

    /**
     * Reports whether the declaration carries the trigger, directly or through
     * a bundling annotation.
     *
     * <p>
     * Every annotation outside the language platform is walked, framework or
     * application-declared, and each is visited once, so a bundle composed of
     * another bundle resolves and a cycle terminates.
     * </p>
     *
     * @param  type       the declaration to inspect
     * @param  triggerFqn the fully qualified trigger name
     * @return            {@code true} when the trigger applies
     */
    public static boolean carries(final SourceType type, final String triggerFqn) {

        return type.hasAnnotation(triggerFqn) || carriedBy(type.annotations(), triggerFqn, new LinkedHashSet<>());
    }

    /**
     * Returns the framework's own annotations that bundle the given trigger.
     *
     * <p>
     * The bundles are discovered by reading the framework's annotation package
     * rather than from a hand-maintained list, so a new bundle is recognised as
     * soon as it is written — there is no registry a front end can forget to
     * update. A host that cannot enumerate the package yields an empty set, and
     * discovery then finds the direct uses only. An application's own bundles
     * live outside this package; {@link #bundlesOn(SourceType, String)} finds
     * them on the declarations that use them.
     * </p>
     *
     * {@snippet :
     *
     * Set<String> bundles = SourceTriggerBundles.carrying(environment, STACK_ANNOTATION);
     * }
     *
     * @param  environment the host compiler services
     * @param  triggerFqn  the fully qualified trigger name
     * @return             the bundling annotations, never {@code null}
     */
    public static Set<String> carrying(final SourceEnvironment environment, final String triggerFqn) {

        final Set<String> bundles = new LinkedHashSet<>();

        for (final SourceType candidate: environment.typesInPackage(ANNOTATION_PACKAGE)) {

            final String qualifiedName = candidate.qualifiedName();

            if (!triggerFqn.equals(qualifiedName) && carries(candidate, triggerFqn)) {

                bundles.add(qualifiedName);
            }
        }
        return Collections.unmodifiableSet(bundles);
    }

    /**
     * Returns the bundling annotations written directly on the declaration
     * that carry the trigger.
     *
     * <p>
     * A bundle may declare a member of its own that the trigger it carries
     * also declares — {@code @CrudApi(path = "/catalogue")} — and the reader of
     * that member needs the bundle as written on the declaration, not the
     * trigger it carries, whose member is left at its default. A declaration
     * carrying the trigger directly lists no bundle for it.
     * </p>
     *
     * {@snippet :
     *
     * List<SourceAnnotation> bundles = SourceTriggerBundles.bundlesOn(type, STACK_ANNOTATION); // [@CrudApi]
     * }
     *
     * @param  type       the declaration to inspect
     * @param  triggerFqn the fully qualified trigger name
     * @return            the bundles, in the order they are written
     */
    public static List<SourceAnnotation> bundlesOn(final SourceType type, final String triggerFqn) {

        final List<SourceAnnotation> bundles = new ArrayList<>();

        for (final SourceAnnotation annotation: type.annotations()) {

            if (!triggerFqn.equals(annotation.qualifiedName()) && isBundleOf(annotation, triggerFqn)) {

                bundles.add(annotation);
            }
        }
        return List.copyOf(bundles);
    }

    private static boolean isBundleOf(final SourceAnnotation annotation, final String triggerFqn) {

        return carriedBy(List.of(annotation), triggerFqn, new LinkedHashSet<>());
    }

    private static boolean carriedBy(
        final List<SourceAnnotation> annotations, final String triggerFqn, final Set<String> visited) {

        for (final SourceAnnotation annotation: annotations) {

            final String name = annotation.qualifiedName();

            if (!MetaAnnotationScope.composes(name) || !visited.add(name)) {

                continue;
            }
            final List<SourceAnnotation> metas = annotation.metaAnnotations();

            for (final SourceAnnotation meta: metas) {

                if (triggerFqn.equals(meta.qualifiedName())) {

                    return true;
                }
            }

            if (carriedBy(metas, triggerFqn, visited)) {

                return true;
            }
        }
        return false;
    }
}
