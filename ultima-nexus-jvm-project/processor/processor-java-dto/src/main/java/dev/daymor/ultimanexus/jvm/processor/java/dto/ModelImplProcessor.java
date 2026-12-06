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

package dev.daymor.ultimanexus.jvm.processor.java.dto;

import java.util.Set;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedSourceVersion;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;

import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.PersistPhase;
import dev.daymor.ultimanexus.jvm.processor.common.element.ElementInspector;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.TriggeredTypes;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceType;

/**
 * Annotation processor that emits a runtime-domain model
 * implementation for every {@code @GenerateEntity}-annotated type
 * whose source kind is {@link SourceKind#INTERFACE} or
 * {@link SourceKind#ABSTRACT_CLASS}.
 *
 * <p>
 * Records and concrete classes are already instantiable and are
 * skipped — the user's type IS the runtime domain. Interfaces and
 * abstract classes need an instantiable concrete subtype so the
 * mapper layer has a constructor to
 * call.
 * </p>
 *
 * <p>
 * The processor reads the {@code @DtoNaming} annotation (if present)
 * to compute the model class name suffix and sub-package; default
 * values apply when it is absent.
 * </p>
 *
 * <p>
 * This processor runs in parallel to the JPA entity generator —
 * both are registered as {@link javax.annotation.processing.Processor}
 * implementations for {@code @GenerateEntity}. The two are
 * independent: the JPA generator emits the {@code *Entity} class
 * and this generator emits the {@code *Model} class. Neither
 * depends on the other.
 * </p>
 *
 * {@snippet :
 *
 * @GenerateEntity
 * public interface Company extends Identifiable<UUID> {
 *
 *     @Nullable
 *     String getName();
 * }
 *
 * // Emits CompanyModel implements Company with private final
 * // id + name fields, an all-args constructor, and getId / getName
 * // delegating to the fields.
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SupportedSourceVersion(SourceVersion.RELEASE_25)
public class ModelImplProcessor extends AbstractProcessor {

    /** Package containing the framework's source annotations. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /** The fully qualified annotation type name processed here. */
    private static final String ANNOTATION_TYPE = ANNOTATION_PACKAGE + ".GenerateEntity";

    @Override
    public Set<String> getSupportedOptions() {

        return Set.of(PersistPhase.OPTION);
    }

    @Override
    public Set<String> getSupportedAnnotationTypes() {

        return Set.of(TriggeredTypes.ANY_ANNOTATION);
    }

    @Override
    public boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment roundEnv) {

        // A migrations-phase compile exists only to harvest the schema the stack processor emits.
        // This processor contributes nothing to it, and generating here would emit sources
        // referencing a stack that phase never produces — resolution errors for code nothing reads.
        if (PersistPhase.from(processingEnv.getOptions()) == PersistPhase.MIGRATIONS) {

            return false;
        }

        final TypeElement annotationType = processingEnv.getElementUtils().getTypeElement(ANNOTATION_TYPE);

        if (annotationType == null) {

            return false;
        }

        final ModelImplEmitter emitter = new ModelImplEmitter(getClass().getCanonicalName());
        final JavacSourceEnvironment environment = new JavacSourceEnvironment(processingEnv);

        for (final SourceType type: JavacSourceType
            .wrapAll(TriggeredTypes.annotatedWith(roundEnv, processingEnv.getElementUtils(), annotationType))) {

            if (!ElementInspector.isGenerated(type)) {

                emitter.emit(type, environment);
            }
        }
        return false;
    }
}
