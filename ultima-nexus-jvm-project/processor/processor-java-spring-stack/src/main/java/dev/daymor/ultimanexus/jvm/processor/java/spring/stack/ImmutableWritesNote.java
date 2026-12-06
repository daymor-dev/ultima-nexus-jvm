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

import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceCrudSurfaceReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Says which explicitly requested write operations an immutable entity does not get.
 *
 * <p>
 * {@code @Persistence(immutable = true)} maps the entity read-only, so the CRUD surface drops every write. An
 * author who listed a write in {@code @GenerateStack(operations = ...)} asked for something that is not generated,
 * which is reported as a note rather than a warning, so a build compiling with {@code -Werror} keeps compiling a
 * declaration that is legal.
 * </p>
 *
 * {@snippet :
 *
 * ImmutableWritesNote.report(type, metadata.persistenceConfig(), environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ImmutableWritesNote {

    /** The annotation whose {@code operations} attribute lists the requested surface. */
    private static final String STACK_ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    private ImmutableWritesNote() {

        // Not instantiable
    }

    /**
     * Notes the requested writes an immutable entity does not get.
     *
     * @param type              the entity declaration, the note is anchored on it.
     * @param persistenceConfig the entity's resolved persistence configuration.
     * @param environment       the environment the note is reported through.
     */
    static void report(
        final SourceType type, final PersistenceConfig persistenceConfig, final SourceEnvironment environment) {

        if (SourceCrudSurfaceReader.warnsOnFilteredWrites(type, STACK_ANNOTATION,
            SourceCrudSurfaceReader.requested(type, STACK_ANNOTATION), persistenceConfig)) {

            environment.note("@GenerateStack: write operations (SAVE/UPDATE_BY_ID/PATCH_BY_ID/DELETE_BY_ID) were "
                + "requested on an entity annotated @Persistence(immutable = true); they are not generated, because "
                + "the entity is mapped read-only.", type);
        }
    }
}
