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

import java.util.Objects;
import java.util.function.Function;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Where the data-privacy artefacts are emitted and in which form.
 *
 * <p>
 * These values travel together because they are properties of the emission
 * as a whole rather than of any one entity: every contribution in a privacy
 * graph lands in the same package, targets the same persistence stack, and
 * carries the same {@code @Generated} marker.
 * </p>
 *
 * {@snippet :
 *
 * PrivacyEmissionTarget target = new PrivacyEmissionTarget("com.example", false, "proc.Name", resolver);
 * }
 *
 * @param  packageName    the package the artefacts are emitted into — the
 *                        one declaring the data subject.
 * @param  reactive       whether the reactive artefacts are emitted rather
 *                        than the blocking ones.
 * @param  processorName  the canonical processor name for
 *                        {@code @Generated}.
 * @param  persistentType resolves an annotated source type to the
 *                        persistent entity class the generator emits for
 *                        it — the type the privacy statements actually
 *                        read and write.
 * @param  subjectIdType  the data subject's identifier type, which the
 *                        request's textual identifier is converted to.
 * @author                Malcolm Rozé
 * @see                   PrivacyStackEmitter
 * @since                 0.9.0
 */
record PrivacyEmissionTarget(
    String packageName, boolean reactive, String processorName, Function<SourceType, ClassName> persistentType,
    TypeName subjectIdType) {

    /**
     * Creates an emission target, rejecting a {@code null} component.
     *
     * @param packageName    the package to emit into.
     * @param reactive       whether the reactive artefacts are emitted.
     * @param processorName  the canonical processor name.
     * @param persistentType the source-to-entity type resolver.
     * @param subjectIdType  the data subject's identifier type.
     */
    PrivacyEmissionTarget {

        Objects.requireNonNull(packageName, "packageName");
        Objects.requireNonNull(processorName, "processorName");
        Objects.requireNonNull(persistentType, "persistentType");
        Objects.requireNonNull(subjectIdType, "subjectIdType");
    }

    /**
     * Returns the persistent entity class emitted for the source type.
     *
     * @param  source the annotated source type.
     * @return        the persistent entity class.
     */
    ClassName persistentTypeOf(final SourceType source) {

        return persistentType.apply(source);
    }
}
