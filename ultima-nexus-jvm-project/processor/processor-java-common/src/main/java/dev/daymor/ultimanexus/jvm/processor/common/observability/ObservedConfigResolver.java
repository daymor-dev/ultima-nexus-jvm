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

package dev.daymor.ultimanexus.jvm.processor.common.observability;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves {@link ObservedConfig} from the {@code @Observed}
 * annotation on a CRUD-enabled type element.
 *
 * <p>
 * Returns {@link ObservedConfig#disabled()} when {@code @Observed}
 * is absent — the generated service carries no observation
 * annotation. When present, the resolver reads the
 * {@code spanName} prefix override; an empty prefix instructs the
 * generator to derive the name from the entity itself.
 * </p>
 *
 * {@snippet :
 * ObservedConfig config = ObservedConfigResolver.resolve(typeElement);
 *
 * if (config.enabled()) {
 *
 *     // emit @Observed on the generated service
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ObservedConfig
 * @see    dev.daymor.ultimanexus.jvm.annotation.Observed
 * @since  0.9.0
 */
public final class ObservedConfigResolver {

    /** The {@code @Observed} annotation FQN. */
    private static final String OBSERVED_FQN = "dev.daymor.ultimanexus.jvm.annotation.Observed";

    /** The {@code @Observed.spanName} attribute name. */
    private static final String SPAN_NAME_ATTR = "spanName";

    /** The {@code @Observed.operations} attribute name. */
    private static final String OPERATIONS_ATTR = "operations";

    /** Maps {@code ObservedOperation} enum constant names to generated service method names. */
    private static final Map<String,
        String> OPERATION_METHODS = Map.ofEntries(Map.entry("SAVE", "save"), Map.entry("FIND_BY_ID", "findById"),
            Map.entry("FIND_ALL", "findAll"), Map.entry("COUNT", "count"), Map.entry("AGGREGATE", "aggregate"),
            Map.entry("EXISTS_BY_ID", "existsById"), Map.entry("UPDATE_BY_ID", "updateById"),
            Map.entry("PATCH_BY_ID", "applyPatchById"), Map.entry("DELETE_BY_ID", "deleteById"),
            Map.entry("SAVE_ALL", "saveAll"), Map.entry("UPDATE_ALL", "updateAll"), Map.entry("PATCH_ALL", "patchAll"),
            Map.entry("DELETE_ALL_BY_ID", "deleteAllById"), Map.entry("UPDATE_FILTERED", "updateAllFiltered"),
            Map.entry("PATCH_FILTERED", "patchAllFiltered"), Map.entry("DELETE_FILTERED", "deleteAllFiltered"));

    private ObservedConfigResolver() {

        // Not instantiable
    }

    /**
     * Resolves the observability configuration from a language-neutral
     * declaration.
     *
     * {@snippet :
     *
     * ObservedConfig config = ObservedConfigResolver.resolve(sourceType);
     * }
     *
     * @param  sourceType the annotated declaration.
     * @return            the resolved configuration — never {@code null}.
     */
    public static ObservedConfig resolve(final SourceType sourceType) {

        final Optional<SourceAnnotation> observed = sourceType.annotation(OBSERVED_FQN);

        if (observed.isEmpty()) {

            return ObservedConfig.disabled();
        }
        final SourceAnnotation annotation = observed.get();
        return new ObservedConfig(true, annotation.stringValue(SPAN_NAME_ATTR).orElse(""),
            methodNamesOf(annotation.enumArrayValue(OPERATIONS_ATTR)));
    }

    /**
     * Maps the declared operation constants onto the names of the generated
     * methods they instrument.
     *
     * <p>
     * The generated method name is what the observability weave matches on, so
     * a constant that does not name a generated operation is dropped rather
     * than carried through as an instrumentation target nothing will ever hit.
     * </p>
     *
     * @param  constants the declared operation constants.
     * @return           the generated method names, in declaration order.
     */
    private static Set<String> methodNamesOf(final List<String> constants) {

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
