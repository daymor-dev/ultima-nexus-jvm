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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.annotation.BatchSource;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchConfig;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobKind;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobSpec;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Applicability predicates for the generated functional-test capability mixins
 * whose gate is a small metadata + surface-flag combination rather than a
 * dedicated {@code *AccessMethods} plan resolver.
 *
 * <p>
 * The functional emitter composes a mixin interface into a generated
 * {@code {Entity}FT} only when the entity actually exposes that capability's
 * surface. Mixins that also contribute template-method overrides carry their gate
 * on their own {@code *AccessMethods} class; the ones here contribute an interface
 * alone, so their gate lives together to keep the emitter focused.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FtMixinGates {

    private FtMixinGates() {

        // Not instantiable
    }

    /**
     * Returns the mixin interfaces gated on an entity-level capability annotation
     * the structural surface flags cannot carry.
     *
     * @param  metadata     the entity metadata
     * @param  flags        the resolved surface flags
     * @param  capabilities the resolved capability annotations
     * @return              the applicable capability mixin interfaces
     */
    static List<ClassName> capabilityInterfaces(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final FtCapabilityConfigs capabilities) {

        final List<ClassName> interfaces = new ArrayList<>();

        if (storeFileApplies(metadata, flags, capabilities.storeFile().enabled())) {

            // The range mixin extends the life-cycle one, so naming it alone applies both. Listing
            // both would make the generated class implement one interface twice over.
            interfaces.add(SpringTestClassNames.FT_STORE_FILE_RANGE_TEST);

            if (capabilities.storeFile().role().single()) {

                interfaces.add(SpringTestClassNames.FT_STORE_FILE_SINGLE_TEST);
            }
        }

        if (eventsApply(metadata, flags, capabilities.events())) {

            interfaces.add(SpringTestClassNames.FT_EVENTS_TEST);
        }

        if (HttpDownstreamAccessMethods.applies(metadata, flags)) {

            interfaces.add(DownstreamTestClassNames.FT_HTTP_DOWNSTREAM_TEST);
        }
        addBatchInterfaces(interfaces, metadata, flags, capabilities.batch());
        return interfaces;
    }

    private static void addBatchInterfaces(
        final List<ClassName> interfaces, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final BatchConfig batch) {

        if (batchApplies(metadata, flags, batch)) {

            interfaces.add(BatchTestClassNames.FT_BATCH_IMPORT_EXPORT_TEST);
        }

        if (batchLoadApplies(metadata, flags, batch)) {

            interfaces.add(BatchTestClassNames.FT_BATCH_LOAD_TEST);
        }

        if (batchDrainApplies(metadata, flags, batch)) {

            interfaces.add(BatchTestClassNames.FT_BATCH_DRAIN_TEST);
        }

        if (batchCustomJobApplies(metadata, batch)) {

            interfaces.add(BatchTestClassNames.FT_BATCH_CUSTOM_JOB_TEST);
        }
    }

    /**
     * Returns whether the {@code @BatchImport} / {@code @BatchExport} file-job
     * suite applies.
     *
     * <p>
     * The suite uploads a CSV to the generated import trigger, awaits the job,
     * lists the imported rows back and runs the export, so it needs both a file
     * import and a file export job over the blocking REST transport plus a
     * {@code findAll} to read the rows back. The two file jobs come from
     * {@code @BatchImport} and {@code @BatchExport}; a load, drain or custom job
     * has a suite of its own. It also needs a
     * {@code String} column: the imported-row assertion matches a sampled cell as
     * a substring of the list response, and no other column type yields a value
     * that identifies the row.
     * </p>
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  batch    the resolved batch configuration
     * @return          {@code true} when the file-batch suite applies
     */
    static boolean batchApplies(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final BatchConfig batch) {

        return hasJob(batch, BatchJobKind.FILE_IMPORT)
            && hasJob(batch, BatchJobKind.FILE_EXPORT)
            && flags.reads().hasFindAll()
            && metadata.adapterPlan().hasRestInput()
            && BatchAccessMethods.hasStringColumn(metadata);
    }

    /**
     * Returns whether the {@code @BatchLoad} database-load suite applies.
     *
     * <p>
     * The suite compares the collection's stored total before and after the
     * load, so it needs the REST trigger and a {@code findAll} answering
     * {@code ?total=true} — which a cursor-paginated collection does not.
     * </p>
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  batch    the resolved batch configuration
     * @return          {@code true} when the load suite applies
     */
    static boolean batchLoadApplies(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final BatchConfig batch) {

        return hasJob(batch, BatchJobKind.DB_LOAD) && totalCountable(metadata, flags);
    }

    /**
     * Returns whether the {@code @BatchDrain} messaging-drain suite applies.
     *
     * <p>
     * The suite publishes to the drained destination and compares the stored
     * total before and after the drain. Only a Kafka drain qualifies: the suite
     * provisions a Kafka broker, and a JMS drain has no broker the generated
     * test could start and publish to without the application choosing one.
     * </p>
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  batch    the resolved batch configuration
     * @return          {@code true} when the drain suite applies
     */
    static boolean batchDrainApplies(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final BatchConfig batch) {

        return kafkaDrain(batch).isPresent() && totalCountable(metadata, flags);
    }

    /**
     * Returns the entity's Kafka drain job, when it declares one.
     *
     * @param  batch the resolved batch configuration
     * @return       the Kafka drain job, or empty
     */
    static Optional<BatchJobSpec> kafkaDrain(final BatchConfig batch) {

        return batch.jobs()
            .stream()
            .filter(job -> job.kind() == BatchJobKind.MSG_DRAIN && job.source() == BatchSource.KAFKA)
            .findFirst();
    }

    /**
     * Returns whether the {@code @BatchJob} custom-job suite applies — the
     * entity declares a custom job, launched through the REST trigger.
     *
     * @param  metadata the entity metadata
     * @param  batch    the resolved batch configuration
     * @return          {@code true} when the custom-job suite applies
     */
    static boolean batchCustomJobApplies(final EntityMetadata metadata, final BatchConfig batch) {

        return hasJob(batch, BatchJobKind.CUSTOM) && metadata.adapterPlan().hasRestInput();
    }

    private static boolean totalCountable(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return flags.reads().hasFindAll()
            && !flags.reads().hasCursorPagination()
            && metadata.adapterPlan().hasRestInput();
    }

    private static boolean hasJob(final BatchConfig batch, final BatchJobKind kind) {

        return batch.jobs().stream().anyMatch(job -> job.kind() == kind);
    }

    /**
     * Returns whether the soft-delete restore suite applies.
     *
     * <p>
     * The suite creates, soft-deletes, restores and re-reads a resource, so it
     * needs the create / delete / find-by-id surface plus the generated restore
     * endpoint. {@code @Persistence(restorable = true)} over a soft-delete entity
     * ({@link EntityMetadata#restorable()}) is what emits
     * {@code POST {basePath}/{id}/restore}.
     * </p>
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          {@code true} when the soft-delete restore suite applies
     */
    static boolean softDeleteRestoreApplies(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return metadata.restorable()
            && flags.writes().hasSave()
            && flags.writes().hasDeleteById()
            && flags.reads().hasFindById();
    }

    /**
     * Returns whether the {@code @StoreFile} attachment suite applies.
     *
     * <p>
     * The suite seeds a parent through its generated save surface, uploads a file
     * to {@code POST {basePath}/{id}/files}, downloads and deletes it, so it needs
     * a parent-seeding save plus the presence of {@code @StoreFile} that emits the
     * blocking attachment sub-resource controller. It runs over the blocking REST
     * transport; the reactive attachment surface is covered by the reactive
     * functional-test variant.
     * </p>
     *
     * @param  metadata     the entity metadata
     * @param  flags        the resolved surface flags
     * @param  hasStoreFile whether the entity carries {@code @StoreFile}
     * @return              {@code true} when the store-file attachment suite applies
     */
    static boolean storeFileApplies(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final boolean hasStoreFile) {

        return hasStoreFile && flags.writes().hasSave() && metadata.adapterPlan().hasRestInput();
    }

    /**
     * Returns whether the {@code @Events} publish-after-commit suite applies.
     *
     * <p>
     * The suite creates, updates and deletes a resource through the generated
     * controller and asserts each write publishes its matching lifecycle event
     * after the transaction commits, so it needs all three write operations over
     * the blocking REST transport plus {@code @Events} on the entity. The
     * after-commit recorder observes synchronous and asynchronous delivery alike,
     * so no separate async gate is needed.
     * </p>
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @param  events   the resolved {@code @Events} configuration
     * @return          {@code true} when the event-publishing suite applies
     */
    static boolean eventsApply(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final EventsConfig events) {

        return events.enabled()
            && flags.writes().hasSave()
            && flags.writes().hasUpdateById()
            && flags.writes().hasDeleteById()
            && metadata.adapterPlan().hasRestInput();
    }
}
