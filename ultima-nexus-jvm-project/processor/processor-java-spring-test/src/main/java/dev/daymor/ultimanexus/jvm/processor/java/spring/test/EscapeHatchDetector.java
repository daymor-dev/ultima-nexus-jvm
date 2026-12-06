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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Probes for the presence of a hand-authored test class so the
 * generator can quietly skip its own emission.
 *
 * <p>
 * Mirrors the production-side
 * {@code EntityCustomizationDetector} pattern: rather than failing
 * the build when the user supplies their own {@code CompanyFT},
 * the generator detects the override and emits a compiler note
 * explaining what it skipped. The user's hand-written class always wins.
 * </p>
 *
 * <p>
 * Detection probes the type pool of the active processing
 * environment via {@link SourceEnvironment#findType(String)}
 * — this finds both pre-existing test classes already on the
 * source path AND classes emitted by an earlier annotation
 * processor in the same round.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EscapeHatchDetector {

    private EscapeHatchDetector() {

        // Not instantiable
    }

    /**
     * Returns {@code true} when a class named
     * {@code {packageName}.{className}} is already visible, probed
     * through the language-neutral environment so both front ends
     * honour the same hand-written override.
     *
     * @param  packageName the package name to look in
     * @param  className   the simple class name to probe
     * @param  environment the source environment to probe
     * @return             {@code true} when the class exists
     */
    public static
        boolean exists(final String packageName, final String className, final SourceEnvironment environment) {

        return environment.findType(qualifiedName(packageName, className)).isPresent();
    }

    private static String qualifiedName(final String packageName, final String className) {

        final String fqn;

        if (packageName.isEmpty()) {

            fqn = className;
        } else {

            fqn = packageName + "." + className;
        }
        return fqn;
    }
}
