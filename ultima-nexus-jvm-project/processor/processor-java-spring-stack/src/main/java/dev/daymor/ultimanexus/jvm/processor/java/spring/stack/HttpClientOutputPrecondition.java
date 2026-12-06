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
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Validates the constraints a database-free HTTP-client output adapter
 * places on the entity before any HTTP-output codegen runs: the id must
 * be an application-assigned {@link UUID}, and a logical service name must
 * be declared.
 *
 * <p>
 * An HTTP output adapter ({@code @CallHttp} with no JPA persistence)
 * fulfils the write output ports by calling a downstream service instead of
 * persisting, so the core runs with no store. With no database there is no
 * sequence or generated key to allocate identity, so the adapter assigns a
 * fresh {@link UUID} on {@code save}. This mirrors the established
 * distributed-systems practice — each service mints its own identifiers
 * with no central coordinator — and a {@code Long} auto-increment id is
 * meaningless without the store that would generate it, exactly as for the
 * messaging output adapter.
 * </p>
 *
 * <p>
 * Emitting the violation as a clean compile error gives the user an
 * actionable diagnostic anchored on their entity, in the same precondition
 * style as {@link MessagingOutputPrecondition}.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = HttpClientOutputPrecondition.check(metadata, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpClientOutputAdapterGenerator
 * @since  0.9.0
 */
public final class HttpClientOutputPrecondition {

    /** The boxed UUID id type a store-free entity must declare. */
    private static final ClassName UUID_TYPE = ClassName.get(UUID.class);

    private HttpClientOutputPrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that a database-free HTTP-output entity declares a UUID id
     * and a logical service name.
     *
     * <p>
     * For an entity that does not carry an HTTP output adapter, or that
     * also persists through JPA, the check is inert and returns
     * {@code true}. Otherwise a non-UUID id or a blank service name emits a
     * an error anchored on {@code origin} and the
     * method returns {@code false}.
     * </p>
     *
     * @param  metadata    the resolved entity metadata.
     * @param  origin      the declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when the entity is not a store-free
     *                     HTTP-output entity, or when it is and declares both a
     *                     UUID id and a service name; {@code false} otherwise.
     */
    public static
        boolean check(final EntityMetadata metadata, final SourceElement origin, final SourceEnvironment environment) {

        if (!metadata.adapterPlan().hasHttpOutput() || metadata.adapterPlan().hasJpaOutput()) {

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

        if (!metadata.boxedIdType().equals(UUID_TYPE)) {

            return nonUuidMessage(metadata);
        }

        final String service = metadata.adapterPlan().httpService();

        if (service == null || service.isBlank()) {

            return blankServiceMessage(metadata);
        }
        return null;
    }

    private static String nonUuidMessage(final EntityMetadata metadata) {

        return "@CallHttp (database-free output): entity "
            + metadata.entitySimpleName()
            + " is keyed by "
            + metadata.boxedIdType()
            + ", but a store-free HTTP output adapter assigns identity in the application and supports only a UUID id. "
            + "Use a UUID id, or add a JPA output adapter so the database generates the key.";
    }

    private static String blankServiceMessage(final EntityMetadata metadata) {

        return "@CallHttp on entity "
            + metadata.entitySimpleName()
            + " must name a logical service; set @CallHttp(service = \"...\") and configure its base URL under "
            + "ultima-nexus.http.services.<service>.base-url.";
    }
}
