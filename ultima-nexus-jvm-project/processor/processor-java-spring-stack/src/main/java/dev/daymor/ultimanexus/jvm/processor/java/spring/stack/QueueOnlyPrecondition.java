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

import java.util.function.Consumer;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;

/**
 * Checks that a write-only offline repository can be generated for the entity that asked for one.
 *
 * <p>
 * The repository queues creates and is generated for the Compose renderer, so a {@code queueOnly} on an entity
 * without that renderer would silently generate nothing, and one on an entity exposing no create would have nothing
 * to queue. Both are build errors rather than an inert annotation member.
 * </p>
 *
 * {@snippet :
 *
 * QueueOnlyPrecondition.validate(metadata, view, message -> environment.error(message, source));
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendViewShapeValidator
 * @since  0.9.0
 */
final class QueueOnlyPrecondition {

    /** The start of every message. */
    private static final String PREFIX = "@GenerateFrontend(queueOnly = true) on ";

    private QueueOnlyPrecondition() {

        // Not instantiable
    }

    /**
     * Reports a {@code queueOnly} that cannot be honoured.
     *
     * @param metadata the entity the view belongs to.
     * @param view     the entity's resolved frontend view surface.
     * @param errors   receives each message.
     */
    static void validate(final EntityMetadata metadata, final FrontendViewModel view, final Consumer<String> errors) {

        final FrontendDirective directive = metadata.adapterPlan().frontendDirective();
        final String entity = metadata.entitySimpleName();

        if (directive != null && directive.queueOnly() && !view.queueOnly()) {

            errors.accept(PREFIX
                + entity
                + " needs the \"compose\" backend: the write-only repository is generated for it alone."
                + " Add the backend, or remove queueOnly.");
        }

        if (view.queueOnly() && !metadata.operations().exposesSave()) {

            errors.accept(PREFIX
                + entity
                + " queues creates, but the entity exposes no create. Expose save, or remove queueOnly.");
        }
    }
}
