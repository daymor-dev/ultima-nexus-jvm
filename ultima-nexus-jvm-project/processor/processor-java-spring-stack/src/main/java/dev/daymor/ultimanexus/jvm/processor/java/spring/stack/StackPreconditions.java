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

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.SourceStoreFileConfigReader;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlExposurePrecondition;
import dev.daymor.ultimanexus.jvm.processor.java.grpc.GrpcExposurePrecondition;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Runs every per-entity precondition the stack generator enforces and
 * reports whether the entity may proceed to code generation.
 *
 * <p>
 * Each precondition validates one cross-cutting constraint — relationship
 * filtering, projections, the messaging and HTTP store-free output
 * adapters, the jOOQ flat-table output adapter, the Spring Data JDBC adapter, and the reactive /
 * blocking adapter consistency — emitting its own compile diagnostic when
 * violated. They are combined with the non-short-circuiting {@code &} so a
 * single compilation surfaces every violation at once rather than one per
 * rebuild.
 * </p>
 *
 * <p>
 * It is the {@link EntityCheck#STACK_PRECONDITIONS} check of the one pipeline every
 * front end runs ({@link EntityChecks}), so a declaration the stack would accept and
 * never apply — a row-ownership shape a store cannot narrow, a field restriction a
 * transport would disclose — is refused the same way whatever language or entry
 * point declared it.
 * </p>
 *
 * {@snippet :
 *
 * if (!StackPreconditions.met(metadata, new StackPreconditions.Surfaces(queryConfig, bulkConfig, history), type,
 *     environment)) {
 *
 *     return;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class StackPreconditions {

    private StackPreconditions() {

        // Not instantiable
    }

    /**
     * Returns whether the entity satisfies every stack precondition, the row-ownership
     * and bulk ones included, emitting a diagnostic for each that fails.
     *
     * {@snippet :
     *
     * boolean ok = StackPreconditions.met(metadata, new StackPreconditions.Surfaces(queryConfig, bulkConfig, history),
     *     type, environment);
     * }
     *
     * @param  metadata    the resolved entity metadata.
     * @param  surfaces    the entity's resolved query, bulk and history surfaces.
     * @param  type        the source entity declaration, for diagnostics.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when every precondition holds.
     */
    static boolean met(
        final EntityMetadata metadata, final Surfaces surfaces, final SourceType type,
        final SourceEnvironment environment) {

        ChildrenCreationDeclaration.check(type, environment);
        ChildrenEditorDeclaration.check(type, environment);
        final boolean preconditionsMet = met(metadata, surfaces.query(), type, environment);
        final boolean ownershipNarrowed
            = OwnedThroughPrecondition.check(metadata, type, type, environment, surfaces.bulk())
                && OwnershipStorePrecondition.check(metadata, type, environment)
                && OwnershipStorePrecondition.checkHistory(metadata, surfaces.history(), type, environment)
                && OwnershipStorePrecondition.checkStoreFiles(metadata, SourceStoreFileConfigReader.readAll(type), type,
                    environment)
                && TenantRoutePrecondition.checkHistory(metadata, surfaces.history(), type, environment);
        final boolean jooqTablesMet = OwnershipStorePrecondition.checkJooqTables(metadata, type, environment);
        final boolean internalSaveMet
            = InternalSavePrecondition.check(metadata.operations(), surfaces.bulk(), type, environment)
                && ReactiveBulkPrecondition.check(metadata.adapterPlan(), metadata.operations(), surfaces.bulk(), type,
                    environment);
        return preconditionsMet && ownershipNarrowed && jooqTablesMet && internalSaveMet;
    }

    /**
     * Returns whether the entity satisfies every stack precondition,
     * emitting a diagnostic for each that fails.
     *
     * @param  metadata    the resolved entity metadata.
     * @param  queryConfig the resolved query configuration.
     * @param  type        the source entity declaration, for diagnostics.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when every precondition holds.
     */
    @SuppressFBWarnings(
        value = "NS_DANGEROUS_NON_SHORT_CIRCUIT",
        justification = "Non-short-circuit & is deliberate: every precondition runs so one compilation surfaces all "
            + "violations at once, not one per rebuild.")
    static boolean met(
        final EntityMetadata metadata, final QueryConfig queryConfig, final SourceType type,
        final SourceEnvironment environment) {

        return BackendFilterPrecondition.check(metadata, queryConfig, type, environment)
            & RelationshipFilterPrecondition.check(metadata, queryConfig, type, environment)
            & ProjectionPrecondition.check(metadata, queryConfig, type, environment)
            & MessagingOutputPrecondition.check(metadata, type, environment)
            & HttpClientOutputPrecondition.check(metadata, type, environment)
            & AiOutputPrecondition.check(metadata, type, environment)
            & JooqOutputPrecondition.check(metadata, type, environment)
            & FlagSoftDeletePrecondition.check(metadata, type, environment)
            & PatchableCollectionPrecondition.check(metadata, type, environment)
            & ReactiveConsistencyPrecondition.check(metadata, type, environment)
            & StateMachinePrecondition.check(metadata, type, environment)
            & BatchRecordPrecondition.check(metadata, type, environment)
            & StreamTransportPrecondition.check(metadata, type, environment)
            & GrpcExposurePrecondition.check(metadata, type, environment)
            & GraphQlExposurePrecondition.check(metadata, type, environment)
            & DslJsonTypeSupportPrecondition.check(metadata.properties(), type, environment)
            & AttachmentNamePrecondition.check(type, environment)
            & AttachmentShapePrecondition.check(type, environment)
            & BackgroundDerivationPrecondition.check(metadata, type, environment)
            & RequiredReferenceWritePrecondition.check(metadata, type, environment)
            & ReactiveActionPrecondition.check(metadata, queryConfig, type, environment)
            & TenantRoutePrecondition.checkAttachments(metadata, type, environment);
    }

    /**
     * The entity's resolved surfaces the stack preconditions read, grouped so the
     * gate reads as one question rather than a widening parameter list.
     *
     * @param  query   the resolved query configuration.
     * @param  bulk    the resolved bulk configuration.
     * @param  history the resolved history configuration.
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    public record Surfaces(QueryConfig query, BulkConfig bulk, HistoryConfig history) {}
}
