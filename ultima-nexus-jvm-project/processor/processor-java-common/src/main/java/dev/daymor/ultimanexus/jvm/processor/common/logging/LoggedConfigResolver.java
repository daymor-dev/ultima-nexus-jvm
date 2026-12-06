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

package dev.daymor.ultimanexus.jvm.processor.common.logging;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.LogLevel;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves a {@link LoggedConfig} from the {@code @Logged}
 * annotation on a CRUD-enabled source type.
 *
 * <p>
 * Returns {@link LoggedConfig#disabled()} when the annotation is
 * absent. When present, the resolver tracks for each attribute
 * whether the user explicitly set it so the runtime handler can
 * decide between "annotation wins" and "fall through to the
 * {@code ultima-nexus.logging.*} runtime property".
 * </p>
 *
 * {@snippet :
 * LoggedConfig config = LoggedConfigResolver.resolve(typeElement);
 *
 * if (config.enabled()) {
 *
 *     // attach low-cardinality tags driven by `config`
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    LoggedConfig
 * @see    dev.daymor.ultimanexus.jvm.annotation.Logged
 * @since  0.9.0
 */
public final class LoggedConfigResolver {

    /** The {@code @Logged} annotation FQN. */
    private static final String LOGGED_FQN = "dev.daymor.ultimanexus.jvm.annotation.Logged";

    /** Level attribute name. */
    private static final String LEVEL_ATTR = "level";

    /** Arguments attribute name. */
    private static final String ARGUMENTS_ATTR = "arguments";

    /** Entry attribute name. */
    private static final String ENTRY_ATTR = "entry";

    /** Exit attribute name. */
    private static final String EXIT_ATTR = "exit";

    /** Operations attribute name. */
    private static final String OPERATIONS_ATTR = "operations";

    /** Maps {@code LoggedOperation} enum constants to generated method names. */
    private static final Map<String,
        String> OPERATION_METHODS = Map.ofEntries(Map.entry("SAVE", "save"), Map.entry("FIND_BY_ID", "findById"),
            Map.entry("FIND_ALL", "findAll"), Map.entry("COUNT", "count"), Map.entry("AGGREGATE", "aggregate"),
            Map.entry("EXISTS_BY_ID", "existsById"), Map.entry("UPDATE_BY_ID", "updateById"),
            Map.entry("PATCH_BY_ID", "applyPatchById"), Map.entry("DELETE_BY_ID", "deleteById"),
            Map.entry("SAVE_ALL", "saveAll"), Map.entry("UPDATE_ALL", "updateAll"), Map.entry("PATCH_ALL", "patchAll"),
            Map.entry("DELETE_ALL_BY_ID", "deleteAllById"), Map.entry("UPDATE_FILTERED", "updateAllFiltered"),
            Map.entry("PATCH_FILTERED", "patchAllFiltered"), Map.entry("DELETE_FILTERED", "deleteAllFiltered"));

    private LoggedConfigResolver() {

        // Not instantiable
    }

    /**
     * Resolves the logging configuration from a language-neutral declaration.
     *
     * {@snippet :
     *
     * LoggedConfig config = LoggedConfigResolver.resolve(sourceType);
     * }
     *
     * @param  sourceType the annotated declaration.
     * @return            the resolved {@link LoggedConfig} — never
     *                    {@code null}.
     */
    public static LoggedConfig resolve(final SourceType sourceType) {

        final Optional<SourceAnnotation> logged = sourceType.annotation(LOGGED_FQN);

        if (logged.isEmpty()) {

            return LoggedConfig.disabled();
        }
        final SourceAnnotation annotation = logged.get();
        final LoggedAttributes resolved = new LoggedAttributes(annotation.hasAttribute(LEVEL_ATTR),
            annotation.booleanValue(ARGUMENTS_ATTR).orElse(false), annotation.hasAttribute(ARGUMENTS_ATTR),
            annotation.booleanValue(ENTRY_ATTR).orElse(true), annotation.hasAttribute(ENTRY_ATTR),
            annotation.booleanValue(EXIT_ATTR).orElse(true), annotation.hasAttribute(EXIT_ATTR));
        return new LoggedConfig(true, level(annotation.enumValue(LEVEL_ATTR)), resolved,
            operationMethods(annotation.enumArrayValue(OPERATIONS_ATTR)), annotation.hasAttribute(OPERATIONS_ATTR));
    }

    private static LogLevel level(final Optional<String> constant) {

        if (constant.isEmpty()) {

            return LogLevel.DEBUG;
        }

        try {

            return LogLevel.valueOf(constant.get());
        } catch (final IllegalArgumentException ignored) {

            return LogLevel.DEBUG;
        }
    }

    private static Set<String> operationMethods(final List<String> constants) {

        final Set<String> methods = new LinkedHashSet<>();

        for (final String constant: constants) {

            final String method = OPERATION_METHODS.get(constant);

            if (method != null) {

                methods.add(method);
            }
        }
        return methods;
    }
}
