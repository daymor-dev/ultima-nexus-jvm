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

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.DtoTypologyFactory;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceMethod;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Compile-time validator ensuring a domain type can be rebuilt with
 * a builder when {@code UPDATE_BY_ID} is generated under a SPLIT
 * topology — where the request DTO excludes the {@code id} field by
 * default, so the generated input adapter must inject the URL path
 * id onto the mapped domain.
 *
 * <p>
 * The generated {@code updateByIdInputAdapters()} method emits a
 * lambda of the form
 * {@code (id, dto) -> BiAdaptableResult.continueWith(id,
 * dtoMapper.toDomain(dto).toBuilder().id(id).build())}, so the
 * domain must expose a public no-argument {@code toBuilder()} —
 * typically via Lombok {@code @Builder(toBuilder = true)}. In the
 * collapsed ({@code SAME}) topology the framework owns the
 * generated entity and the wire request IS the entity (id included),
 * so the check does not fire; in {@code SINGLE} mode the unified
 * DTO includes id so injection is unnecessary; framework-generated
 * {@code *Model} domains (the standalone model for plain-record
 * sources) always satisfy the contract.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class UpdateByIdBuilderValidator {

    /** The {@code toBuilder} method name the injection relies on. */
    private static final String TO_BUILDER = "toBuilder";

    /** Fully qualified name of the Lombok {@code @Builder} annotation. */
    private static final String LOMBOK_BUILDER_FQN = "lombok.Builder";

    private UpdateByIdBuilderValidator() {

        // Not instantiable
    }

    /**
     * Reports an error when the domain
     * type cannot be rebuilt with a builder under the SPLIT-mode
     * UPDATE_BY_ID path.
     *
     * @param dtoConfig   the resolved DTO configuration.
     * @param operations  the resolved CRUD operations set.
     * @param domain      the user-declared domain source type.
     * @param environment the environment the diagnostic is reported through.
     */
    // PMD reads the compiler-diagnostic error(..) call below as an unguarded logger call.
    @SuppressWarnings("PMD.GuardLogStatement")
    static void validate(
        final DtoConfig dtoConfig, final CrudOperationSet operations, final SourceType domain,
        final SourceEnvironment environment) {

        if (dtoConfig.mode() != DtoConfig.Mode.SPLIT
            || !operations.hasUpdateById()
            || DtoTypologyFactory.usesGeneratedModel(domain)
            || canRebuild(domain)) {

            return;
        }
        environment.error("Domain type "
            + domain.qualifiedName()
            + " must expose a public toBuilder() method when @GenerateStack generates UPDATE_BY_ID under a SPLIT DTO"
            + " topology — the framework's generated input adapter injects the URL path id onto the mapped domain"
            + " via toBuilder().id(id).build(). Annotate the domain with Lombok @Builder(toBuilder = true) or declare"
            + " toBuilder() by hand.", domain);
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
