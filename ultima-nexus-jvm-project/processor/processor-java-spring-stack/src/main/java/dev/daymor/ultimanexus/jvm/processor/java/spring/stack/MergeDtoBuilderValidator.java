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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import dev.daymor.ultimanexus.jvm.annotation.PatchStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.PatchInfo;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.DtoTypologyFactory;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceMethod;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Compile-time validator ensuring a domain type can be rebuilt with
 * a builder when its entity accepts the {@code MERGE_DTO} patch
 * strategy under a separate (non-collapsed) DTO topology.
 *
 * <p>
 * The generated {@code {Entity}PatchApplier.applyMergeDto(...)}
 * opens the domain via {@code target.toBuilder()}, copies the
 * partial's non-null fields onto the builder, and rebuilds. When
 * the domain type differs from the generated entity (the
 * {@code SINGLE} / {@code SPLIT} topologies), the domain is the
 * user's own source type, so it must expose a public no-argument
 * {@code toBuilder()} — typically via Lombok
 * {@code @Builder(toBuilder = true)}. In the collapsed
 * ({@code SAME}) topology the framework owns the generated entity
 * and always emits the builder, so the check does not fire.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class MergeDtoBuilderValidator {

    /** The {@code toBuilder} method name the applier relies on. */
    private static final String TO_BUILDER = "toBuilder";

    /** Fully qualified name of the Lombok {@code @Builder} annotation. */
    private static final String LOMBOK_BUILDER_FQN = "lombok.Builder";

    private MergeDtoBuilderValidator() {

        // Not instantiable
    }

    /**
     * Reports an error when
     * the domain type cannot be rebuilt with a builder but the
     * entity accepts {@code MERGE_DTO} under a non-{@code SAME}
     * topology.
     *
     * @param typology    the resolved DTO topology.
     * @param patch       the resolved patch metadata.
     * @param domain      the user-declared domain source type.
     * @param environment the environment the diagnostic is reported through.
     */
    // PMD reads the compiler-diagnostic error(..) call below as an unguarded logger call.
    @SuppressWarnings("PMD.GuardLogStatement")
    static void validate(
        final DtoTypology typology, final PatchInfo patch, final SourceType domain,
        final SourceEnvironment environment) {

        if (typology.isSame()
            || !patch.allowed().contains(PatchStrategy.MERGE_DTO)
            || DtoTypologyFactory.usesGeneratedModel(domain)
            || canRebuild(domain)) {

            return;
        }
        environment.error("Domain type "
            + domain.qualifiedName()
            + " must expose a public toBuilder() method when @Patch(allowed = {MERGE_DTO}) is set with a separate DTO"
            + " topology — annotate it with Lombok @Builder(toBuilder = true) or declare toBuilder() by hand", domain);
    }

    private static boolean canRebuild(final SourceType domain) {

        if (domain.hasAnnotation(LOMBOK_BUILDER_FQN)) {

            return true;
        }

        for (final SourceMethod method: domain.methods()) {

            if (TO_BUILDER.equals(method.simpleName()) && method.parameters().isEmpty() && method.isPublic()) {

                return true;
            }
        }
        return false;
    }
}
