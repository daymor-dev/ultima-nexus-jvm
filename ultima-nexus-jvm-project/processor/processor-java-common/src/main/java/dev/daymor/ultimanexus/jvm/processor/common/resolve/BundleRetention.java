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

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.source.MetaAnnotationScope;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Detects an application-declared bundle whose composition would be erased
 * from its class file.
 *
 * <p>
 * A bundle is read through the annotations written on its own declaration.
 * Used from the module that declares it, those are read from source and are
 * always visible. Used from any other module, they are read from the bundle's
 * class file — and a bundle declared {@code @Retention(SOURCE)} that is itself
 * composed into another bundle leaves no trace there, so every type using the
 * outer bundle silently loses the constituents it carries. Nothing in the
 * consuming module can detect the loss, so the declaring module rejects the
 * shape: an application's bundle is {@code CLASS}- or {@code RUNTIME}-retained,
 * which is the default for both a Java {@code @interface} without a
 * {@code @Retention} and a Kotlin {@code annotation class}.
 * </p>
 *
 * <p>
 * Every framework annotation is itself retained in the class file, so the
 * framework annotations written directly on a bundle always reach the module
 * using it. Only the application's own retention choice can erase a
 * composition, which is why only application-declared bundles are judged.
 * </p>
 *
 * {@snippet :
 *
 * BundleRetention.report(roundAnnotationDeclarations, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class BundleRetention {

    /** The package prefix of the framework's own annotations. */
    private static final String FRAMEWORK_PREFIX = "dev.daymor.ultimanexus.jvm.annotation.";

    /** The retention meta-annotations of the two source languages. */
    private static final Set<String> RETENTION_ANNOTATIONS
        = Set.of("java.lang.annotation.Retention", "kotlin.annotation.Retention");

    /** The retention policy that discards an annotation from the class file. */
    private static final String SOURCE_POLICY = "SOURCE";

    private BundleRetention() {

        // Not instantiable
    }

    /**
     * Reports every erased bundle among the round's annotation declarations as
     * an error against its declaration.
     *
     * {@snippet :
     *
     * // @Retention(RetentionPolicy.SOURCE) @GenerateStack public @interface TeamCrud {}
     * BundleRetention.report(List.of(teamCrud), environment); // error: @TeamCrud bundles framework annotations ...
     * }
     *
     * @param declarations the annotation declarations of the current round
     * @param environment  the environment the errors are reported through
     */
    public static void report(final List<? extends SourceType> declarations, final SourceEnvironment environment) {

        for (final SourceType declaration: declarations) {

            if (isErased(declaration)) {

                final String message = message(declaration);
                environment.error(message, declaration);
            }
        }
    }

    /**
     * Reports whether the declaration is an application-declared bundle that
     * is retained in source only.
     *
     * <p>
     * A bundle is an annotation composing at least one framework annotation,
     * directly or through another bundle. The framework's own annotations are
     * not judged here: their retention is the framework's decision.
     * </p>
     *
     * {@snippet :
     *
     * // @Retention(RetentionPolicy.SOURCE) @GenerateStack public @interface TeamCrud {}
     * BundleRetention.isErased(teamCrud); // true
     * }
     *
     * @param  declaration an annotation declaration of the current round
     * @return             {@code true} when the bundle's composition would be
     *                     lost to other modules
     */
    public static boolean isErased(final SourceType declaration) {

        final List<SourceAnnotation> annotations = declaration.annotations();

        return !declaration.qualifiedName().startsWith(FRAMEWORK_PREFIX)
            && isSourceRetained(annotations)
            && composesFramework(annotations, new HashSet<>());
    }

    private static String message(final SourceType declaration) {

        return "@"
            + declaration.simpleName()
            + " bundles framework annotations but is declared @Retention(SOURCE): the annotations it carries"
            + " are erased from its class file, so a type in another module using it, or a bundle composing it,"
            + " silently loses them. Declare it @Retention(RetentionPolicy.CLASS) or RUNTIME.";
    }

    private static boolean isSourceRetained(final List<SourceAnnotation> annotations) {

        return annotations.stream()
            .filter(annotation -> RETENTION_ANNOTATIONS.contains(annotation.qualifiedName()))
            .anyMatch(retention -> retention.enumValue("value").filter(SOURCE_POLICY::equals).isPresent());
    }

    private static boolean composesFramework(final List<SourceAnnotation> annotations, final Set<String> visited) {

        for (final SourceAnnotation annotation: annotations) {

            final String name = annotation.qualifiedName();

            if (name.startsWith(FRAMEWORK_PREFIX)) {

                return true;
            }

            if (MetaAnnotationScope.composes(name)
                && visited.add(name)
                && composesFramework(annotation.metaAnnotations(), visited)) {

                return true;
            }
        }
        return false;
    }
}
