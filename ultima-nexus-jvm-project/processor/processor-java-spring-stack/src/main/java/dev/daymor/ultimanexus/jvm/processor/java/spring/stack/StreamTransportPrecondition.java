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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Validates the transport an {@code @ExposeStream} entity selects before
 * any stream codegen runs.
 *
 * <p>
 * The change-feed generator emits a Server-Sent Events endpoint. The
 * {@code WEBSOCKET} transport is a declared but not-yet-generated option,
 * so an entity that selects it is rejected with a clear, actionable
 * diagnostic rather than silently getting an SSE endpoint it did not ask
 * for. An entity that omits the attribute, or selects {@code SSE}, passes.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = StreamTransportPrecondition.check(metadata, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    StreamControllerClassGenerator
 * @since  0.9.0
 */
public final class StreamTransportPrecondition {

    /** The {@code @ExposeStream} annotation FQN. */
    private static final String EXPOSE_STREAM_FQN = "dev.daymor.ultimanexus.jvm.annotation.ExposeStream";

    /** The opening every diagnostic of this precondition shares. */
    private static final String MESSAGE_PREFIX = "@ExposeStream on entity ";

    /** The transport attribute name. */
    private static final String TRANSPORT_ATTR = "transport";

    /** The not-yet-generated transport constant. */
    private static final String WEBSOCKET = "WEBSOCKET";

    private StreamTransportPrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that an {@code @ExposeStream} entity selects a generated
     * transport.
     *
     * <p>
     * For an entity that does not carry the stream input adapter the check
     * is inert and returns {@code true}. Otherwise a {@code WEBSOCKET}
     * transport emits a an error anchored on
     * {@code type} and the method returns {@code false}.
     * </p>
     *
     * @param  metadata    the resolved entity metadata.
     * @param  type        the source entity declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when the entity does not stream, or
     *                     streams over a generated transport; {@code false}
     *                     otherwise.
     */
    public static
        boolean check(final EntityMetadata metadata, final SourceType type, final SourceEnvironment environment) {

        if (!liveFrontendHasStream(metadata, type, environment)) {

            return false;
        }
        return !metadata.adapterPlan().hasStreamInput() || streamTransportValid(metadata, type, environment);
    }

    // PMD reads the compiler-diagnostic error(..) call below as an unguarded logger call.
    @SuppressWarnings("PMD.GuardLogStatement")
    private static boolean streamTransportValid(
        final EntityMetadata metadata, final SourceType type, final SourceEnvironment environment) {

        final String transport
            = type.annotation(EXPOSE_STREAM_FQN).flatMap(a -> a.enumValue(TRANSPORT_ATTR)).orElse("");

        if (WEBSOCKET.equals(transport)) {

            environment.error(websocketMessage(metadata), type);
            return false;
        }

        boolean valid = true;

        if (!metadata.dtoContext().eventsConfig().publishesAny()) {

            environment.error(missingEventsMessage(metadata), type);
            valid = false;
        }

        // Row ownership is applied by the feed itself: the subscriber's scope is resolved like a REST read's, so an
        // @OwnedBy entity streams only the caller's rows. Field masking is not, so it is still refused below.
        if (metadata.dtoContext().securityConfig().fieldAccess()) {

            environment.error(fieldAccessMessage(metadata), type);
            valid = false;
        }
        return valid;
    }

    // PMD reads the compiler-diagnostic error(..) call below as an unguarded logger call.
    @SuppressWarnings("PMD.GuardLogStatement")
    private static boolean liveFrontendHasStream(
        final EntityMetadata metadata, final SourceType type, final SourceEnvironment environment) {

        final FrontendDirective frontend = metadata.adapterPlan().frontendDirective();
        final boolean serviceBoundLive
            = frontend != null && frontend.live() && !FrontendDirective.CLIENT_ACCESS.equals(frontend.dataAccess());

        if (serviceBoundLive && !metadata.adapterPlan().hasStreamInput()) {

            environment.error(missingStreamMessage(metadata), type);
            return false;
        }
        return true;
    }

    private static String missingStreamMessage(final EntityMetadata metadata) {

        return "@GenerateFrontend(live = true) on entity "
            + metadata.entitySimpleName()
            + " live-updates the generated views from the entity's change feed, but the entity exposes none. Add "
            + "@ExposeStream so the change feed exists, or remove live = true for static views.";
    }

    private static String missingEventsMessage(final EntityMetadata metadata) {

        return MESSAGE_PREFIX
            + metadata.entitySimpleName()
            + " streams the entity's committed change events, but the entity publishes none. Add @Events so a change "
            + "produces an event for the feed to stream.";
    }

    private static String fieldAccessMessage(final EntityMetadata metadata) {

        return MESSAGE_PREFIX
            + metadata.entitySimpleName()
            + " cannot apply @Secured(fieldAccess = true): each event carries the changed row's snapshot, and the "
            + "feed would deliver its @RestrictedField values unmasked to every subscriber. Keep restricted fields "
            + "on an entity that is not streamed, or remove @ExposeStream.";
    }

    private static String websocketMessage(final EntityMetadata metadata) {

        return "@ExposeStream(transport = WEBSOCKET) on entity "
            + metadata.entitySimpleName()
            + " is not yet generated; the change-feed endpoint is emitted only over Server-Sent Events. Use the "
            + "default transport = SSE, which delivers the same live change feed one-way over HTTP.";
    }
}
