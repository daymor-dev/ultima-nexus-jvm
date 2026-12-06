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
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchConfig;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobKind;
import dev.daymor.ultimanexus.jvm.processor.common.batch.SourceBatchConfigReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Validates the constraint a batch job reading or writing external records
 * places on the entity before any batch codegen runs: a file import / export,
 * a database load and a messaging drain each need a generated request /
 * response DTO record to bind those records to.
 *
 * <p>
 * The generated CSV reader constructs the request DTO with a
 * {@code FieldSetMapper} that leaves the id null so the store assigns a fresh
 * one, and the CSV / JSON writer emits the response DTO's accessors; a database
 * load maps each source row onto the request DTO's constructor by column name,
 * and a drain decodes each message's JSON onto it. Under the {@code NONE} DTO
 * topology there is no DTO record — the entity itself is the wire shape — and
 * the framework-generated entity has no public constructor or setter to bind
 * onto, so a load would store rows with every column empty and a drain could
 * not decode a message at all. A custom job is unaffected: the application's
 * own reader builds its items.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = BatchRecordPrecondition.check(metadata, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    BatchCoordinator
 * @since  0.9.0
 */
public final class BatchRecordPrecondition {

    private BatchRecordPrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that an entity carrying a record-binding batch job also declares
     * a DTO topology, so the generated reader / writer has a record to bind.
     *
     * <p>
     * For an entity with no such job, or one that declares a DTO topology, the
     * check is inert and returns {@code true}. A file, load or drain job on a
     * {@code NONE}-topology entity emits an error anchored on {@code type} and
     * the method returns {@code false}.
     * </p>
     *
     * @param  metadata    the resolved entity metadata.
     * @param  type        the source entity declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when no batch job needs a DTO, or one is
     *                     present; {@code false} otherwise.
     */
    // PMD reads the compiler-diagnostic error(..) call below as an unguarded logger call.
    @SuppressWarnings("PMD.GuardLogStatement")
    public static
        boolean check(final EntityMetadata metadata, final SourceType type, final SourceEnvironment environment) {

        final BatchConfig config = SourceBatchConfigReader.read(type);

        if (!hasRecordBindingJob(config) || !metadata.naming().dtoTypology().isSame()) {

            return true;
        }
        environment.error(message(metadata), type);
        return false;
    }

    private static boolean hasRecordBindingJob(final BatchConfig config) {

        return config.jobs().stream().anyMatch(spec -> spec.kind() != BatchJobKind.CUSTOM);
    }

    private static String message(final EntityMetadata metadata) {

        return "@BatchImport / @BatchExport / @BatchLoad / @BatchDrain on entity "
            + metadata.entitySimpleName()
            + " needs a generated DTO to bind file records, source rows or messages to, but the entity uses the NONE "
            + "DTO topology. Add @GenerateDto(mode = SINGLE) or @GenerateDto(mode = SPLIT) so a request / response DTO "
            + "record is generated for the batch reader / writer to map onto.";
    }
}
