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

import java.util.List;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Refuses an {@code @OwnedBy} or {@code @OwnedThrough} declaration the resolved entity does not carry.
 *
 * <p>
 * Row ownership narrows every read and write to the caller's rows only when it reaches the entity's metadata; the
 * generators read nothing else. A declaration that did not reach it would be accepted and never applied, and every
 * caller the role matrix admits could read, change and remove every other caller's rows. That happens when the
 * declaration names no property, and on a path that resolves no ownership at all (an entity declared inside
 * {@code @GenerateApplication}). Refusing it names the situation at the annotation instead.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = DeclaredOwnershipPrecondition.check(StackFrontEnd.APPLICATION, metadata, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// The diagnostic goes through the environment; PMD reads the error(..) call as an unguarded logger call.
@SuppressWarnings("PMD.GuardLogStatement")
final class DeclaredOwnershipPrecondition {

    /** The ownership annotations, by simple name. */
    private static final List<String> OWNERSHIP_ANNOTATIONS = List.of("OwnedBy", "OwnedThrough");

    /** The package every framework annotation lives in. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation.";

    /** The attribute naming the owner or parent property. */
    private static final String VALUE_ATTR = "value";

    /** What every refusal says the unapplied declaration would leave open. */
    private static final String CONSEQUENCE = "so the declaration would be accepted and never applied and every "
        + "caller would read, change and remove every other caller's rows.";

    private DeclaredOwnershipPrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that every ownership declaration on the type reached the resolved entity.
     *
     * @param  frontEnd    the path that resolved the entity, named in the refusal.
     * @param  metadata    the resolved entity.
     * @param  type        the entity declaration, diagnostics are anchored on it.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when no ownership is declared or the entity carries it.
     */
    static boolean check(
        final StackFrontEnd frontEnd, final EntityMetadata metadata, final SourceType type,
        final SourceEnvironment environment) {

        if (metadata.owned()) {

            return true;
        }
        boolean honoured = true;

        for (final String annotation: OWNERSHIP_ANNOTATIONS) {

            final Optional<SourceAnnotation> declared = type.annotation(ANNOTATION_PACKAGE + annotation);

            if (declared.isPresent()) {

                environment.error(message(frontEnd, annotation, declared.get(), type), type);
                honoured = false;
            }
        }
        return honoured;
    }

    private static String message(
        final StackFrontEnd frontEnd, final String annotation, final SourceAnnotation declared, final SourceType type) {

        if (declared.stringValue(VALUE_ATTR).orElse("").isBlank()) {

            return "@"
                + annotation
                + " on "
                + type.simpleName()
                + " names no property: an entity's rows are narrowed only to the owner a property holds, "
                + CONSEQUENCE
                + " Name the property, or remove @"
                + annotation
                + ".";
        }
        return "@"
            + annotation
            + " cannot be applied to "
            + type.simpleName()
            + ", "
            + frontEnd.declaration()
            + ": this generator does not narrow the entity's rows to their owner, "
            + CONSEQUENCE
            + " Declare "
            + type.simpleName()
            + " as its own top-level type annotated @GenerateStack, where row ownership is enforced, or remove @"
            + annotation
            + ".";
    }
}
