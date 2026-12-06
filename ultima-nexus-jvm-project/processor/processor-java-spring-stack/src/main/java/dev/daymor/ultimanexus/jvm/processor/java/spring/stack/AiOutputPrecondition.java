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

import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AiDirective;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Validates the constraints a {@code @CallAi} entity places on its source
 * record before any AI-output codegen runs: a model name must be declared,
 * the {@code into} field must exist, and a store-free AI entity must be keyed
 * by an application-assigned {@link UUID}.
 *
 * <p>
 * A store-free AI output adapter ({@code @CallAi} with no relational store)
 * fulfils the write ports by calling a model instead of persisting, so it
 * assigns a fresh {@link UUID} on {@code save} exactly as the HTTP and
 * messaging output adapters do — a non-UUID id is meaningless with no store to
 * generate it. A store-keeping AI entity ({@code @CallAi} alongside a relational
 * store) instead enriches the persisted entity, so the store assigns the key and
 * the UUID constraint does not apply; only the model name and {@code into} field
 * are required.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = AiOutputPrecondition.check(metadata, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    AiOutputAdapterGenerator
 * @since  0.9.0
 */
public final class AiOutputPrecondition {

    /** The boxed UUID id type a store-free entity must declare. */
    private static final ClassName UUID_TYPE = ClassName.get(UUID.class);

    /** Shared message prefix anchoring a violation on the entity. */
    private static final String ON_ENTITY = "@CallAi on entity ";

    private AiOutputPrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that a {@code @CallAi} entity declares a model name, an
     * existing {@code into} field, and — when store-free — a UUID id.
     *
     * <p>
     * For an entity that does not carry an AI output adapter the check is
     * inert and returns {@code true}. Otherwise a missing model name, an
     * unknown {@code into} field, or (store-free only) a non-UUID id emits a
     * an error anchored on {@code origin} and the method
     * returns {@code false}.
     * </p>
     *
     * @param  metadata    the resolved entity metadata.
     * @param  origin      the declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when the entity is not an AI-output
     *                     entity, or when it is and satisfies every applicable
     *                     constraint; {@code false} otherwise.
     */
    public static
        boolean check(final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        if (!metadata.adapterPlan().hasAiOutput()) {

            return true;
        }

        final String violation = violationOf(metadata);

        if (violation != null) {

            environment.error(violation, origin);
            return false;
        }
        return true;
    }

    private static @Nullable String violationOf(final EntityMetadata metadata) {

        final AiDirective directive = metadata.adapterPlan().aiDirective();
        final String violation;

        if (directive == null || directive.model().isBlank()) {

            violation = blankModelMessage(metadata);
        } else {

            violation = fieldAndIdViolation(metadata, directive);
        }
        return violation;
    }

    private static @Nullable String fieldAndIdViolation(final EntityMetadata metadata, final AiDirective directive) {

        final String violation;

        if (fieldExists(metadata, directive.into())) {

            violation = idViolation(metadata);
        } else {

            violation = unknownFieldMessage(metadata, directive.into());
        }
        return violation;
    }

    private static @Nullable String idViolation(final EntityMetadata metadata) {

        final String violation;

        if (metadata.adapterPlan().hasStoreKeepingAi() || metadata.boxedIdType().equals(UUID_TYPE)) {

            violation = null;
        } else {

            violation = nonUuidMessage(metadata);
        }
        return violation;
    }

    private static boolean fieldExists(final EntityMetadata metadata, final String fieldName) {

        return metadata.properties().stream().anyMatch(property -> property.fieldName().equals(fieldName));
    }

    private static String blankModelMessage(final EntityMetadata metadata) {

        return ON_ENTITY
            + metadata.entitySimpleName()
            + " must name a logical model; set @CallAi(model = \"...\") and configure its provider under "
            + "spring.ai.<provider>.* (the model id, options, and credentials).";
    }

    private static String unknownFieldMessage(final EntityMetadata metadata, final String fieldName) {

        return "@CallAi(into = \""
            + fieldName
            + "\") on entity "
            + metadata.entitySimpleName()
            + " names a field that does not exist; set into to a field the model result is written to.";
    }

    private static String nonUuidMessage(final EntityMetadata metadata) {

        final TypeName idType = metadata.boxedIdType();
        return "@CallAi (database-free output): entity "
            + metadata.entitySimpleName()
            + " is keyed by "
            + idType
            + ", but a store-free AI output adapter assigns identity in the application and supports only a UUID id. "
            + "Use a UUID id, or add a persistence annotation so the database generates the key.";
    }
}
