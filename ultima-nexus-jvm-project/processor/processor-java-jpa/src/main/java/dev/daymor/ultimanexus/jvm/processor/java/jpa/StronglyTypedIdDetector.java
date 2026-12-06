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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Detects whether an entity should use a strongly-typed
 * identifier wrapper, and in which variant: generate from scratch
 * ({@code @Id(stronglyTyped = true)}) or reuse a user-supplied
 * single-component record as the domain id type.
 *
 * <p>
 * Detection is driven in order:
 * </p>
 * <ol>
 * <li><b>Explicit</b>: {@code @Id(stronglyTyped = true)} on the
 * source type. The generator emits both the plain domain record
 * and the JPA {@code @Embeddable} wrapper.</li>
 * <li><b>Zero-annotation</b>: the source {@code id} field's type
 * is a record with exactly one component. The user's record
 * stays untouched, and the framework only emits the JPA
 * {@code @Embeddable} wrapper that mirrors it.</li>
 * <li><b>None</b>: neither applies. Default single-id path.</li>
 * </ol>
 *
 * {@snippet :
 *
 * StronglyTypedIdDetector.Detection detection
 *     = StronglyTypedIdDetector.detect(typeElement, idInfo, idStrategy, elementUtils);
 *
 * if (detection.applies()) {
 *
 *     // Take the strongly-typed-id path.
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class StronglyTypedIdDetector {

    /**
     * The component count a wrapper record must have for the
     * zero-annotation path: a strongly-typed id wraps exactly one value.
     */
    private static final int SINGLE_COMPONENT = 1;

    private StronglyTypedIdDetector() {

        // Not instantiable
    }

    /**
     * Detects whether the strongly-typed-id path applies.
     *
     * @param  typeElement the annotated source type
     * @param  idInfo      the resolved id-field info
     * @param  config      the {@code @Id} strategy config
     * @param  environment the host compiler services
     * @return             the detection result
     */
    public static Detection detect(
        final SourceType typeElement, final SourceIdFieldReader.IdField idInfo, final IdStrategyConfig config,
        final SourceEnvironment environment) {

        if (config.stronglyTyped()) {

            return Detection.explicit(idInfo.type());
        }

        final UserRecord userRecord = resolveUserRecord(idInfo, environment);

        if (userRecord != null) {

            return Detection.zeroAnnotation(userRecord.recordType(), userRecord.componentName(),
                userRecord.componentType());
        }
        return Detection.none();
    }

    @Nullable
    private static
        UserRecord resolveUserRecord(final SourceIdFieldReader.IdField idInfo, final SourceEnvironment environment) {

        if (!(idInfo.type() instanceof final ClassName className)) {

            return null;
        }

        final SourceType recordType = environment.findType(className.canonicalName()).orElse(null);

        if (recordType == null
            || recordType.shape() != SourceShape.RECORD
            || recordType.properties().size() != SINGLE_COMPONENT) {

            return null;
        }

        final SourceProperty component = recordType.properties().getFirst();
        return new UserRecord(className, component.simpleName(), component.type().typeName());
    }

    /**
     * Outcome of detection, describing which strongly-typed-id
     * code path to take (if any).
     *
     * @param mode           the detection mode
     * @param domainRecord   the domain record type name (may be
     *                       the user-supplied type or a
     *                       framework-synthesised name for the
     *                       explicit path), or {@code null} in
     *                       {@link Mode#NONE}
     * @param innerFieldName the inner field / component name
     *                       inside the wrapper, or {@code null}
     *                       in {@link Mode#NONE}
     * @param innerValueType the value type inside the wrapper,
     *                       or {@code null} in {@link Mode#NONE}
     */
    public record Detection(
        Mode mode, @Nullable TypeName domainRecord, @Nullable String innerFieldName,
        @Nullable TypeName innerValueType) {

        /** Field name used for the inner value in explicit mode. */
        private static final String EXPLICIT_INNER_FIELD = "value";

        /**
         * Whether this detection triggered the strongly-typed-id
         * path.
         *
         * @return {@code true} when the generator should emit an
         *         embeddable wrapper
         */
        public boolean applies() {

            return mode != Mode.NONE;
        }

        static Detection none() {

            return new Detection(Mode.NONE, null, null, null);
        }

        static Detection explicit(final TypeName innerValueType) {

            return new Detection(Mode.EXPLICIT, null, EXPLICIT_INNER_FIELD, innerValueType);
        }

        static Detection zeroAnnotation(
            final ClassName userRecord, final String componentName, final TypeName componentType) {

            return new Detection(Mode.ZERO_ANNOTATION, userRecord, componentName, componentType);
        }
    }

    /** Detection mode. */
    public enum Mode {

        /** No strongly-typed-id behaviour. */
        NONE,

        /**
         * {@code @Id(stronglyTyped = true)} — generator emits both
         * the domain record and the embeddable wrapper.
         */
        EXPLICIT,

        /**
         * Id field's declared type is already a 1-component record
         * — generator emits only the embeddable wrapper that
         * mirrors it.
         */
        ZERO_ANNOTATION
    }

    private record UserRecord(ClassName recordType, String componentName, TypeName componentType) {}
}
