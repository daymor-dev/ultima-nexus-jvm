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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import javax.lang.model.SourceVersion;

/**
 * The build options that switch on {@code @NullMarked} package generation and exclude packages from it.
 *
 * <p>
 * {@value #OPTION} is {@code true} or {@code false} and is off when absent. {@value #EXCLUDE_OPTION} is a comma
 * separated list of packages to leave alone; an entry ending in {@code .*} also excludes every package below it.
 * </p>
 *
 * {@snippet :
 *
 * // -Aultimanexus.nullmarked=true -Aultimanexus.nullmarked.exclude=com.example.legacy.*
 * NullMarkedOption option = NullMarkedOption.from(processingEnv.getOptions());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class NullMarkedOption {

    /** The option that switches the generation on. */
    public static final String OPTION = "ultimanexus.nullmarked";

    /** The option listing the packages the generation leaves alone. */
    public static final String EXCLUDE_OPTION = OPTION + ".exclude";

    /** The suffix that widens an entry to the sub-packages. */
    private static final String SUBTREE = ".*";

    /** The value that switches the generation on. */
    private static final String ON = "true";

    /** The value that switches the generation off. */
    private static final String OFF = "false";

    /** Whether the generation is on. */
    private final boolean on;

    /** The packages left alone, exactly. */
    private final List<String> exact;

    /** The packages left alone together with everything below them. */
    private final List<String> subtrees;

    private NullMarkedOption(final boolean on, final List<String> exact, final List<String> subtrees) {

        this.on = on;
        this.exact = Collections.unmodifiableList(new ArrayList<>(exact));
        this.subtrees = Collections.unmodifiableList(new ArrayList<>(subtrees));
    }

    /**
     * Reads the options of the compilation.
     *
     * @param  options                  the processor options.
     * @return                          the parsed options.
     * @throws IllegalArgumentException when the switch is not {@code true} or {@code false}, or an exclude entry is
     *                                  not a package name.
     */
    public static NullMarkedOption from(final Map<String, String> options) {

        final String switchValue = options.get(OPTION);

        if (switchValue != null && !ON.equals(switchValue) && !OFF.equals(switchValue)) {

            throw new IllegalArgumentException("-A" + OPTION + " must be true or false, but was '" + switchValue + "'");
        }
        final List<String> exact = new ArrayList<>();
        final List<String> subtrees = new ArrayList<>();

        for (final String raw: options.getOrDefault(EXCLUDE_OPTION, "").split(",")) {

            final String entry = raw.trim();

            if (entry.endsWith(SUBTREE)) {

                subtrees.add(packageName(entry.substring(0, entry.length() - SUBTREE.length()), entry));
            } else if (!entry.isEmpty()) {

                exact.add(packageName(entry, entry));
            }
        }
        return new NullMarkedOption(ON.equals(switchValue), exact, subtrees);
    }

    private static String packageName(final String name, final String entry) {

        if (!SourceVersion.isName(name)) {

            throw new IllegalArgumentException("-A"
                + EXCLUDE_OPTION
                + " entries must be package names, optionally ending in .*, but was '"
                + entry
                + "'");
        }
        return name;
    }

    /**
     * Tells whether the generation is on.
     *
     * @return {@code true} when the build asked for it.
     */
    public boolean enabled() {

        return on;
    }

    /**
     * Tells whether the build excludes a package.
     *
     * @param  packageName the package.
     * @return             {@code true} when it is listed, or below a listed {@code .*} entry.
     */
    public boolean excludes(final String packageName) {

        return exact.contains(packageName)
            || subtrees.stream().anyMatch(root -> packageName.equals(root) || packageName.startsWith(root + "."));
    }
}
