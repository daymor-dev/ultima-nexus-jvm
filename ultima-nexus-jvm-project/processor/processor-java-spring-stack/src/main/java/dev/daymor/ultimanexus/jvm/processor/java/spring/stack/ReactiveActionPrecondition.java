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

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.QuerySurfaces;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Refuses a business action the reactive stack cannot serve faithfully.
 *
 * <p>
 * Every action shape has a reactive use case: an instance action loads, mutates
 * and writes the row, a static factory builds and saves one, a static query
 * computes, and a bulk action runs over the rows its filter selects. What the
 * reactive stack does not carry is refused at build time rather than accepted
 * and quietly ignored:
 * </p>
 * <ul>
 * <li>an {@code async} action, whose {@code 202} job protocol belongs to the
 * blocking stack's operation responder (a reactive application defers work with
 * a {@code ReactiveJobHandler});</li>
 * <li>a static factory or a bulk action on an {@code @OwnedBy} entity, whose
 * created or matched rows would need the caller's ownership claimed or scoped,
 * which a use case reaching the store without a request cannot do;</li>
 * <li>an action that reads or writes a row on an entity with no R2DBC store to reach it through;</li>
 * <li>a bulk action on an entity that is not filterable, since the filter is
 * what selects its rows.</li>
 * </ul>
 *
 * <p>
 * An {@code idempotent} action is accepted: its generated endpoint replays a repeated {@code Idempotency-Key}
 * like the generated single writes.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = ReactiveActionPrecondition.check(metadata, queryConfig, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ReactiveActionPrecondition {

    private ReactiveActionPrecondition() {

        // Not instantiable
    }

    /**
     * Returns whether every action of the entity can be served on the reactive stack, reporting each that cannot.
     *
     * @param  metadata    the resolved entity metadata.
     * @param  queryConfig the resolved query configuration.
     * @param  type        the source entity declaration, for diagnostics.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when every action can be served.
     */
    public static boolean check(
        final EntityMetadata metadata, final QueryConfig queryConfig, final SourceType type,
        final SourceEnvironment environment) {

        if (!metadata.adapterPlan().isReactive() || !metadata.hasActions()) {

            return true;
        }
        final List<String> refusals = new ArrayList<>();

        for (final ActionDescriptor action: metadata.actions().actions()) {

            refusals.addAll(refusalsOf(metadata, queryConfig, action));
        }

        for (final String refusal: refusals) {

            environment.error(refusal, type);
        }
        return refusals.isEmpty();
    }

    private static List<String> refusalsOf(
        final EntityMetadata metadata, final QueryConfig queryConfig, final ActionDescriptor action) {

        final List<String> refusals = new ArrayList<>();

        if (metadata.adapterPlan().hasReactiveRestInput()) {

            refusals.addAll(unservedProtocols(metadata, action));
        }

        if (action.shape() != ActionShape.STATIC_QUERY && !metadata.adapterPlan().hasR2dbcOutput()) {

            refusals.add(prefix(metadata, action)
                + " reads or writes a row, and the entity has no R2DBC store to reach it through: add @PersistR2dbc.");
        }

        if (metadata.owned() && (action.shape() == ActionShape.STATIC_FACTORY || action.isBulk())) {

            refusals.add(prefix(metadata, action)
                + " creates or sweeps rows of an @OwnedBy entity, and a reactive use case would write them outside "
                + "the caller's ownership scope: act on one owned row with an instance action, or declare the "
                + "action on an entity that is not owned.");
        }

        if (action.isBulk() && !QuerySurfaces.of(metadata, queryConfig).filtered()) {

            refusals.add(prefix(metadata, action)
                + " is a bulk action, and the filter that selects its rows exists only on a filterable entity: "
                + "add @Queryable(filterable = true).");
        }
        return refusals;
    }

    private static List<String> unservedProtocols(final EntityMetadata metadata, final ActionDescriptor action) {

        final List<String> refusals = new ArrayList<>();

        if (action.async()) {

            refusals.add(prefix(metadata, action)
                + " is async, and the 202 job protocol is served on the blocking stack only: remove async, or defer "
                + "the work with a ReactiveJobHandler.");
        }
        return refusals;
    }

    private static String prefix(final EntityMetadata metadata, final ActionDescriptor action) {

        return "@Action " + action.methodName() + " on reactive entity " + metadata.entitySimpleName();
    }
}
