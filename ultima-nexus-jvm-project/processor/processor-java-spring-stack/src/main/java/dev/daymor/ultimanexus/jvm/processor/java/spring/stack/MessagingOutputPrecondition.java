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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Validates the one intentional constraint a database-free messaging
 * output adapter places on the entity before any messaging-output
 * codegen runs: the id must be an application-assigned {@link UUID}.
 *
 * <p>
 * A messaging output adapter ({@code @ExposeMessaging} or
 * {@code @ExposeReactiveMessaging} with an outbound direction and no JPA
 * persistence) fulfils the write output ports by publishing a domain event
 * instead of persisting, so the core runs with no store. With no database there is
 * no sequence or generated key to allocate identity, so the adapter
 * assigns a fresh {@link UUID} on {@code save}. This mirrors the
 * established distributed-systems practice — each service mints its own
 * identifiers with no central coordinator — and a {@code Long}
 * auto-increment id is meaningless without the store that would generate
 * it. The constraint is therefore permanent: a non-UUID id has no
 * coherent meaning for a store-free entity.
 * </p>
 *
 * <p>
 * Every DTO topology is supported. The adapter implements the write
 * output ports in terms of the application <em>domain</em> type — the
 * entity itself under {@code NONE}, the generated {@code {Entity}Model}
 * under {@code SINGLE} / {@code SPLIT} — and publishes the per-entity
 * domain-event records, matching the type the JPA-backed event path
 * already publishes. There is therefore no topology restriction.
 * </p>
 *
 * <p>
 * Emitting the violation as a clean compile error (rather than letting
 * the generator throw at construction time) gives the user an actionable
 * diagnostic anchored on their entity, in the same precondition style as
 * {@link ProjectionPrecondition} and {@link RelationshipFilterPrecondition}.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = MessagingOutputPrecondition.check(metadata, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    MessagingOutputAdapterGenerator
 * @see    ReactiveMessagingOutputAdapterGenerator
 * @since  0.9.0
 */
public final class MessagingOutputPrecondition {

    /** The boxed UUID id type a store-free entity must declare. */
    private static final ClassName UUID_TYPE = ClassName.get(UUID.class);

    private MessagingOutputPrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that a database-free messaging-output entity declares a
     * UUID id.
     *
     * <p>
     * For an entity that does not carry a messaging output adapter, or
     * that also persists through JPA, the check is inert and returns
     * {@code true}. Otherwise a non-UUID id emits a
     * an error anchored on {@code origin} and the
     * method returns {@code false}.
     * </p>
     *
     * @param  metadata    the resolved entity metadata.
     * @param  origin      the declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when the entity is not a store-free
     *                     messaging-output entity, or when it is and declares
     *                     a UUID id; {@code false} otherwise.
     */
    // PMD reads the compiler-diagnostic error(..) call below as an unguarded logger call.
    @SuppressWarnings("PMD.GuardLogStatement")
    public static
        boolean check(final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        final boolean storeFreeMessaging
            = metadata.adapterPlan().hasMessagingOutput() || metadata.adapterPlan().hasReactiveMessagingOutput();

        if (!storeFreeMessaging || metadata.adapterPlan().hasJpaOutput()) {

            return true;
        }

        if (!metadata.boxedIdType().equals(UUID_TYPE)) {

            environment.error(nonUuidMessage(metadata), origin);
            return false;
        }
        return true;
    }

    private static String nonUuidMessage(final EntityMetadata metadata) {

        return "@ExposeMessaging / @ExposeReactiveMessaging (database-free output): entity "
            + metadata.entitySimpleName()
            + " is keyed by "
            + metadata.boxedIdType()
            + ", but a store-free messaging output adapter assigns identity in the application and supports only a "
            + "UUID id. Use a UUID id, or add a JPA output adapter so the database generates the key.";
    }
}
