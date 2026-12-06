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

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Checks that a related type can be built from a chosen identifier, which a client-bound web form needs.
 *
 * <p>
 * A typed client writes a relationship as the related type, of which the request carries only the identifier. The
 * generated form builds that instance reflectively through the type's static {@code builder()}, so a type that offers
 * none would fail on the first submitted form; it is refused when the code is compiled instead.
 * </p>
 *
 * {@snippet :
 *
 * Optional<String> refusal = FrontendPickerBuilder.refusal(metadata, field, relatedType);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendPickerBuilder {

    /** Lombok's builder annotation. */
    private static final String LOMBOK_BUILDER = "lombok.Builder";

    /** Lombok's inheritable builder annotation. */
    private static final String LOMBOK_SUPER_BUILDER = "lombok.experimental.SuperBuilder";

    /** The static method a related type builds itself through. */
    private static final String BUILDER_METHOD = "builder";

    private FrontendPickerBuilder() {

        // Not instantiable
    }

    /**
     * Returns why the related type cannot be built from an identifier, or nothing when it can.
     *
     * @param  metadata the entity whose form chooses the relationship.
     * @param  field    the relationship.
     * @param  target   the related type.
     * @return          the refusal, or empty.
     */
    static Optional<String> refusal(
        final EntityMetadata metadata, final FrontendFieldModel field, final SourceType target) {

        if (offers(target)) {

            return Optional.empty();
        }
        return Optional.of("The client-bound form of "
            + metadata.entitySimpleName()
            + " writes \""
            + field.name()
            + "\" as a "
            + target.simpleName()
            + " built from the chosen identifier through its static builder(), which "
            + target.simpleName()
            + " does not offer. Add Lombok's @Builder to "
            + target.simpleName()
            + " or declare a public static builder() with id(...) and build(), or make the field read-only in the"
            + " form with @DtoField(readOnly = true).");
    }

    private static boolean offers(final SourceType target) {

        return target.hasAnnotation(LOMBOK_BUILDER)
            || target.hasAnnotation(LOMBOK_SUPER_BUILDER)
            || target.methods()
                .stream()
                .anyMatch(method -> BUILDER_METHOD.equals(method.simpleName())
                    && method.isStatic()
                    && method.isPublic()
                    && method.parameters().isEmpty());
    }
}
