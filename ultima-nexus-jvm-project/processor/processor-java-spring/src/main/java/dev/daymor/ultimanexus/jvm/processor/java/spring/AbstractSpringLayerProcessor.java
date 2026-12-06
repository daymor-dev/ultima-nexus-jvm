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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.Set;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;

import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.PersistPhase;
import dev.daymor.ultimanexus.jvm.processor.common.element.ElementInspector;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.TriggeredTypes;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceType;

/**
 * Base class for Tier 1 Spring layer annotation processors.
 *
 * <p>
 * Provides shared logic for resolving {@link EntityMetadata} from
 * an annotated type element, reading annotation attributes
 * ({@code operations}, {@code path}, {@code entity}), and writing
 * generated Java files to the filer.
 * </p>
 *
 * <p>
 * Supports two modes:
 * </p>
 * <ul>
 * <li><b>Entity mode</b>: annotation is on the entity type
 * (record, class, interface). Generates a standalone class.
 * </li>
 * <li><b>Custom base mode</b>: annotation is on an interface or
 * abstract class whose name ends with the layer suffix (e.g.,
 * {@code CompanyService}). Generates a class that
 * extends/implements the annotated type. Delegated to
 * {@link CustomBaseTypeResolver}.
 * </li>
 * </ul>
 *
 * {@snippet :
 * // Subclasses override annotationType() and generateFile()
 * public class RepositoryProcessor extends AbstractSpringLayerProcessor {
 *
 *     // ...
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
abstract class AbstractSpringLayerProcessor extends AbstractProcessor {

    /** The annotation package for Ultima Nexus annotations. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /**
     * ServiceLoader-discovered registry of entity-generation
     * extensions. Populated in {@link #init(ProcessingEnvironment)}.
     */
    private EntityGenerationExtensions extensionRegistry = EntityGenerationExtensions.empty();

    @SuppressWarnings("PMD.UseProperClassLoader")
    @Override
    public void init(final ProcessingEnvironment env) {

        super.init(env);
        extensionRegistry = EntityGenerationExtensions.load(getClass().getClassLoader());
    }

    @Override
    public SourceVersion getSupportedSourceVersion() {

        return SourceVersion.RELEASE_25;
    }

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

        final String fqn = ANNOTATION_PACKAGE + "." + annotationSimpleName();
        final TypeElement annotationType = processingEnv.getElementUtils().getTypeElement(fqn);

        if (annotationType == null) {

            return false;
        }

        final SpringLayerEmitter layerEmitter = emitter();
        final JavacSourceEnvironment environment = new JavacSourceEnvironment(processingEnv);

        // The javac elements are wrapped once, here at the front-end boundary: everything downstream
        // reads the neutral declaration, so the same emission serves any source language.
        for (final SourceType typeElement: JavacSourceType
            .wrapAll(TriggeredTypes.annotatedWith(roundEnv, processingEnv.getElementUtils(), annotationType))) {

            if (ElementInspector.isGenerated(typeElement)) {

                continue;
            }
            layerEmitter.emit(typeElement, environment);
        }
        return false;
    }

    /**
     * Returns the simple name of the annotation this processor
     * handles (e.g., {@code "GenerateRepository"}).
     *
     * @return the annotation simple name
     */
    abstract String annotationSimpleName();

    /**
     * Returns the layer suffix for convention-based entity name
     * resolution (e.g., {@code "Service"}, {@code "Controller"},
     * {@code "Repository"}).
     *
     * <p>
     * When the annotated type's name ends with this suffix, the
     * processor switches to custom base mode and strips the suffix
     * to derive the entity name.
     * </p>
     *
     * @return the layer suffix
     */
    abstract String layerSuffix();

    /**
     * Generates a Java file from the given entity metadata.
     *
     * @param  metadata the resolved entity metadata
     * @return          the generated Java file
     */
    abstract JavaFile generateFile(EntityMetadata metadata);

    /**
     * Returns the emitter this layer drives, built from the subclass's own
     * layer identity so both front ends share one emission path.
     *
     * @return the layer emitter
     */
    private SpringLayerEmitter emitter() {

        return new SpringLayerEmitter(
            new SpringLayerEmitter.LayerSpec(annotationSimpleName(), layerSuffix(), this::generateFile),
            extensionRegistry);
    }
}
