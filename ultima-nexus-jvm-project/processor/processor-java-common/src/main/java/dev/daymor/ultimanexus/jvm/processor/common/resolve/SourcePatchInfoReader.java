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

import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.MergeNullSemantic;
import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.annotation.PointerCheck;
import dev.daymor.ultimanexus.jvm.annotation.RootPointerPolicy;
import dev.daymor.ultimanexus.jvm.processor.common.PatchInfo;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads the {@code @Patch} annotation off a language-neutral declaration into
 * a {@link PatchInfo}.
 *
 * <p>
 * Writing {@code value} alone narrows {@code allowed} to just that strategy,
 * so naming a default without listing the alternatives does not silently keep
 * the other two enabled. Writing {@code allowed} explicitly suppresses that
 * narrowing, and a {@code value} outside {@code allowed} is rejected rather
 * than quietly ignored.
 * </p>
 *
 * {@snippet :
 *
 * PatchInfo info = SourcePatchInfoReader.read(sourceType, patchFqn, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    PatchInfo
 * @since  0.9.0
 */
public final class SourcePatchInfoReader {

    /** The {@code @Patch.value} attribute name. */
    private static final String DEFAULT_STRATEGY_ATTR = "value";

    /** The {@code @Patch.allowed} attribute name. */
    private static final String ALLOWED_STRATEGIES_ATTR = "allowed";

    /** The {@code @Patch.mergeNullSemantic} attribute name. */
    private static final String MERGE_NULL_SEMANTIC_ATTR = "mergeNullSemantic";

    /** The {@code @Patch.pointerCheck} attribute name. */
    private static final String POINTER_CHECK_ATTR = "pointerCheck";

    /** The {@code @Patch.rootPointer} attribute name. */
    private static final String ROOT_POINTER_REPLACE_ATTR = "rootPointer";

    /** The {@code @Patch.maxOperationsPerRequest} attribute name. */
    private static final String MAX_OPS_ATTR = "maxOperationsPerRequest";

    /** The {@code @Patch.maxArrayGrowthPerRequest} attribute name. */
    private static final String MAX_ARRAY_GROWTH_ATTR = "maxArrayGrowthPerRequest";

    private SourcePatchInfoReader() {

        // Not instantiable
    }

    /**
     * Reads the patch configuration from a language-neutral declaration.
     *
     * {@snippet :
     *
     * PatchInfo info = SourcePatchInfoReader.read(sourceType, patchFqn, environment);
     * }
     *
     * @param  sourceType    the annotated declaration.
     * @param  annotationFqn the fully qualified {@code @Patch} annotation
     *                       name.
     * @param  environment   the diagnostic sink used for the cross-attribute
     *                       validation errors.
     * @return               the resolved {@link PatchInfo} — never
     *                       {@code null}.
     */
    public static
        PatchInfo read(final SourceType sourceType, final String annotationFqn, final SourceEnvironment environment) {

        final Optional<SourceAnnotation> patch = sourceType.annotation(annotationFqn);

        if (patch.isEmpty()) {

            return PatchInfo.defaults();
        }
        final SourceAnnotation annotation = patch.get();
        final boolean valueExplicit = annotation.hasAttribute(DEFAULT_STRATEGY_ATTR);
        final boolean allowedExplicit = annotation.hasAttribute(ALLOWED_STRATEGIES_ATTR);
        final PatchStrategy defaultStrategy
            = enumValue(annotation, DEFAULT_STRATEGY_ATTR, PatchStrategy.class, PatchStrategy.MERGE_DTO);
        final Set<PatchStrategy> rawAllowed = allowedStrategies(annotation);
        final Optional<Set<PatchStrategy>> allowed
            = validateAndNarrow(sourceType, environment, defaultStrategy, rawAllowed, valueExplicit, allowedExplicit);

        if (allowed.isEmpty()) {

            return PatchInfo.defaults();
        }
        return new PatchInfo(defaultStrategy, allowed.get(),
            enumValue(annotation, MERGE_NULL_SEMANTIC_ATTR, MergeNullSemantic.class, MergeNullSemantic.DELETE),
            enumValue(annotation, POINTER_CHECK_ATTR, PointerCheck.class, PointerCheck.STRICT),
            enumValue(annotation, ROOT_POINTER_REPLACE_ATTR, RootPointerPolicy.class, RootPointerPolicy.MERGE),
            annotation.intValue(MAX_OPS_ATTR).orElse(-1), annotation.intValue(MAX_ARRAY_GROWTH_ATTR).orElse(-1));
    }

    /**
     * Reports whether the declaration carries an explicit {@code @Patch}
     * annotation, for callers deciding whether the annotation is orphaned.
     *
     * {@snippet :
     *
     * boolean present = SourcePatchInfoReader.isAnnotationPresent(sourceType, patchFqn);
     * }
     *
     * @param  sourceType    the declaration to inspect.
     * @param  annotationFqn the fully qualified {@code @Patch} annotation
     *                       name.
     * @return               {@code true} when the declaration carries
     *                       {@code @Patch}.
     */
    public static boolean isAnnotationPresent(final SourceType sourceType, final String annotationFqn) {

        return sourceType.hasAnnotation(annotationFqn);
    }

    /**
     * Reports a {@code @Patch} annotation that cannot take effect because the
     * operation set omits {@code PATCH_BY_ID}.
     *
     * {@snippet :
     *
     * SourcePatchInfoReader.noteIfOrphaned(sourceType, patchFqn, environment, "@GenerateStack(operations)");
     * }
     *
     * @param sourceType      the declaration to inspect.
     * @param annotationFqn   the fully qualified {@code @Patch} annotation
     *                        name.
     * @param environment     the diagnostic sink.
     * @param operationsLabel the human-readable name of the operations
     *                        attribute on the enclosing annotation.
     */
    public static void noteIfOrphaned(
        final SourceType sourceType, final String annotationFqn, final SourceEnvironment environment,
        final String operationsLabel) {

        if (!isAnnotationPresent(sourceType, annotationFqn)) {

            return;
        }
        final String message = "@Patch is present but PATCH_BY_ID is not in "
            + operationsLabel
            + "; the annotation has no effect — add CrudOperation.PATCH_BY_ID or remove @Patch";
        environment.note(message, sourceType);
    }

    private static Set<PatchStrategy> allowedStrategies(final SourceAnnotation annotation) {

        final Set<PatchStrategy> defaultAllowed
            = EnumSet.of(PatchStrategy.MERGE_DTO, PatchStrategy.MERGE_PATCH, PatchStrategy.JSON_PATCH);

        if (!annotation.hasAttribute(ALLOWED_STRATEGIES_ATTR)) {

            return defaultAllowed;
        }
        final Set<PatchStrategy> resolved = new LinkedHashSet<>();

        for (final String constant: annotation.enumArrayValue(ALLOWED_STRATEGIES_ATTR)) {

            resolved.add(PatchStrategy.valueOf(constant));
        }

        if (resolved.isEmpty()) {

            return defaultAllowed;
        }
        return resolved;
    }

    private static Optional<Set<PatchStrategy>> validateAndNarrow(
        final SourceType sourceType, final SourceEnvironment environment, final PatchStrategy defaultStrategy,
        final Set<PatchStrategy> rawAllowed, final boolean valueExplicit, final boolean allowedExplicit) {

        if (allowedExplicit && rawAllowed.isEmpty()) {

            environment.error(
                "@Patch.allowed must list at least one strategy; remove the @Patch annotation entirely to disable PATCH"
                    + " or list the strategies the entity should accept",
                sourceType);
            return Optional.empty();
        }
        final Set<PatchStrategy> allowed
            = applyValueOnlyNarrowing(defaultStrategy, rawAllowed, valueExplicit, allowedExplicit);

        if (!allowed.contains(defaultStrategy)) {

            final String message
                = "@Patch.value (" + defaultStrategy + ") must appear in @Patch.allowed (" + allowed + ")";
            environment.error(message, sourceType);
            return Optional.empty();
        }
        return Optional.of(allowed);
    }

    private static Set<PatchStrategy> applyValueOnlyNarrowing(
        final PatchStrategy defaultStrategy, final Set<PatchStrategy> rawAllowed, final boolean valueExplicit,
        final boolean allowedExplicit) {

        if (!valueExplicit || allowedExplicit) {

            return rawAllowed;
        }
        return EnumSet.of(defaultStrategy);
    }

    private static <E extends Enum<E>> E enumValue(
        final SourceAnnotation annotation, final String attribute, final Class<E> enumType, final E defaultValue) {

        return annotation.enumValue(attribute).map(constant -> Enum.valueOf(enumType, constant)).orElse(defaultValue);
    }
}
