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
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.ServiceEventWeave;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Emits the compile-time diagnostic raised when an entity requests a
 * {@code DELETED} event it cannot capture.
 *
 * <p>
 * A {@code DELETED} event needs the pre-delete snapshot, which the framework
 * loads through the entity's find-by-id surface. When {@code @Events}
 * publishes {@code DELETED} but the entity exposes no find-by-id operation,
 * no delete event can be emitted — this helper surfaces that at compile time
 * rather than silently at runtime. It is reported as a note rather than a
 * warning: the declaration is valid and must still compile, and a processor
 * warning would fail any consumer building with {@code -Werror}.
 * </p>
 *
 * {@snippet :
 * DeleteEventWarning.warnIfUnsupported(environment, metadata, type);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class DeleteEventWarning {

    /** The message shown when a delete event cannot be captured. */
    private static final String MESSAGE
        = "@Events publishes DELETED but the entity exposes no findById operation to capture the deleted "
            + "snapshot, so no delete event is emitted. Add findById to the CRUD operations to enable it.";

    private DeleteEventWarning() {

        // Not instantiable
    }

    /**
     * Reports when the entity's {@code @Events} declaration publishes
     * {@code DELETED} but no find-by-id surface exists to capture the
     * snapshot. A no-op otherwise.
     *
     * @param environment the environment the diagnostic is reported through.
     * @param metadata    the entity metadata.
     * @param origin      the declaration the diagnostic anchors to.
     */
    public static void warnIfUnsupported(
        final SourceEnvironment environment, final EntityMetadata metadata, final SourceElement origin) {

        if (ServiceEventWeave.wouldSkipDelete(metadata)) {

            environment.note(MESSAGE, origin);
        }
    }
}
