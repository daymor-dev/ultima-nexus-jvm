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

package dev.daymor.ultimanexus.jvm.processor.common.featureflag;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * The flag names an application declares to the annotation processor.
 *
 * <p>
 * The processor cannot read the application's runtime configuration, so
 * a build that wants its flag names checked passes them as the
 * {@code ultimanexus.featureflags.declared} compiler argument — a
 * comma-separated list mirroring the keys under
 * {@code ultima-nexus.feature-flags.flags}. When the option is absent
 * the check is inactive and every name is accepted, so an application
 * that has not opted in still compiles.
 * </p>
 *
 * <p>
 * Names keep their declared order so a diagnostic listing the known
 * flags reads the way the build declared them rather than in a hash
 * order that shifts between compilations.
 * </p>
 *
 * {@snippet :
 * DeclaredFlags flags = DeclaredFlags.forOptions(processingEnv.getOptions());
 *
 * if (flags.isActive() && !flags.contains("new-checkout")) {
 *
 *     // report the undeclared flag
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FeatureFlagValidator
 * @since  0.9.0
 */
public final class DeclaredFlags {

    /** The compiler argument carrying the declared flag names. */
    public static final String OPTION = "ultimanexus.featureflags.declared";

    /** The separator between declared names. */
    private static final String SEPARATOR = ",";

    /** The declared names, in declaration order. */
    private final Set<String> declaredNames;

    /** Whether the build opted in to build-time flag-name checking. */
    private final boolean active;

    private DeclaredFlags(final Set<String> names, final boolean active) {

        this.declaredNames = Collections.unmodifiableSet(new LinkedHashSet<>(names));
        this.active = active;
    }

    /**
     * Reads the declared flag names from the compiler arguments.
     *
     * @param  options the annotation-processing options.
     * @return         the declared flags, inactive when the option is
     *                 absent or blank.
     */
    public static DeclaredFlags forOptions(final Map<String, String> options) {

        final String raw = options.get(OPTION);

        if (raw == null || raw.isBlank()) {

            return new DeclaredFlags(Set.of(), false);
        }
        final Set<String> parsed = new LinkedHashSet<>();

        for (final String entry: raw.split(SEPARATOR)) {

            final String trimmed = entry.trim();

            if (!trimmed.isEmpty()) {

                parsed.add(trimmed);
            }
        }
        return new DeclaredFlags(Collections.unmodifiableSet(parsed), !parsed.isEmpty());
    }

    /**
     * Indicates whether build-time flag-name checking is active.
     *
     * @return {@code true} when the build declared its flag names.
     */
    public boolean isActive() {

        return active;
    }

    /**
     * Indicates whether a flag name was declared.
     *
     * @param  flag the flag name.
     * @return      {@code true} when the name is known to the build.
     */
    public boolean contains(final String flag) {

        return declaredNames.contains(flag);
    }

    /**
     * Returns the declared names in declaration order.
     *
     * @return the declared flag names.
     */
    public Set<String> names() {

        return new LinkedHashSet<>(declaredNames);
    }
}
