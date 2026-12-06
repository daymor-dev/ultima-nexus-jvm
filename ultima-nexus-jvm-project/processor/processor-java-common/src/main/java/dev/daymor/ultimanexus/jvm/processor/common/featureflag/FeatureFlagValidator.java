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

import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Fails the build when {@code @FeatureFlag} names a flag the
 * application never declared.
 *
 * <p>
 * A misspelled flag name is otherwise invisible: the runtime finds no
 * rule for it, applies the fallback, and the capability is silently
 * stuck on or off with nothing in the logs pointing at the typo. Since
 * the whole point of gating a capability is to control it deliberately,
 * an unmatched name is reported at compile time against the offending
 * declaration.
 * </p>
 *
 * <p>
 * The check runs only when the build declares its flag names through
 * {@link DeclaredFlags#OPTION}, so it never blocks an application that
 * has not opted in.
 * </p>
 *
 * {@snippet :
 * FeatureFlagValidator.validate(config, declaredFlags, typeElement, messager);
 * }
 *
 * @author Malcolm Rozé
 * @see    DeclaredFlags
 * @since  0.9.0
 */
public final class FeatureFlagValidator {

    /** The diagnostic message body — kept off the method for line-length compliance. */
    private static final String ERROR_TEMPLATE
        = "@FeatureFlag(\"%s\") names a flag this application does not declare. The flag would never match a "
            + "rule at runtime, so the capability would silently stay %s and the mismatch would not appear in "
            + "any log. Declared flags: %s. Pick one of: (1) correct the name to a declared flag, (2) add "
            + "'%s' under ultima-nexus.feature-flags.flags in the application configuration and to the "
            + "'%s' compiler argument, or (3) remove @FeatureFlag from this declaration to leave the "
            + "capability ungated.";

    /** Rendered in the diagnostic when the build declared no names at all. */
    private static final String NONE = "(none)";

    private FeatureFlagValidator() {

        // Not instantiable
    }

    /**
     * Reports an undeclared flag name against the annotated element.
     *
     * @param config      the resolved feature-flag metadata.
     * @param declared    the flag names the build declared.
     * @param element     the annotated declaration — the diagnostic pin
     *                    point.
     * @param environment the host compiler services.
     */
    @SuppressWarnings("PMD.GuardLogStatement")
    public static void validate(
        final FeatureFlagConfig config, final DeclaredFlags declared, final SourceElement element,
        final SourceEnvironment environment) {

        if (!config.gated() || !declared.isActive() || declared.contains(config.flag())) {

            return;
        }
        environment.error(ERROR_TEMPLATE.formatted(config.flag(), renderFallback(config), renderDeclared(declared),
            config.flag(), DeclaredFlags.OPTION), element);
    }

    private static String renderFallback(final FeatureFlagConfig config) {

        if (config.fallback()) {

            return "on";
        }
        return "off";
    }

    private static String renderDeclared(final DeclaredFlags declared) {

        if (declared.names().isEmpty()) {

            return NONE;
        }
        return String.join(", ", declared.names());
    }
}
