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

import java.util.Objects;
import java.util.Set;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedSourceVersion;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.element.ElementInspector;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.TriggeredTypes;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtension;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceType;

/**
 * Annotation processor that generates a JPA entity class for types
 * annotated with {@link dev.daymor.ultimanexus.jvm.annotation.GenerateEntity}.
 *
 * <p>
 * The processor supports four source kinds:
 * </p>
 * <ul>
 * <li><b>Interface</b>: generates
 * {@code CompanyEntity implements Company}.</li>
 * <li><b>Abstract class</b>: generates
 * {@code CompanyEntity extends Company}.</li>
 * <li><b>Concrete class</b>: generates a standalone
 * {@code CompanyEntity implements Identifiable}.</li>
 * <li><b>Record</b>: generates a standalone
 * {@code CompanyEntity implements Identifiable}.</li>
 * </ul>
 *
 * {@snippet :
 * @GenerateEntity
 * public interface Company extends Identifiable<UUID> {
 *
 *     @Nullable
 *     String getName();
 * }
 * // Generates CompanyEntity implementing Company
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SupportedSourceVersion(SourceVersion.RELEASE_25)
public class JpaGenerateEntityProcessor extends AbstractProcessor {

    /**
     * The package name of the processor's own annotations.
     */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /**
     * The fully qualified annotation type name processed by this
     * processor.
     */
    private static final String ANNOTATION_TYPE = ANNOTATION_PACKAGE + ".GenerateEntity";

    /** The no-inheritance strategy constant. */
    private static final String INHERITANCE_NONE = "NONE";

    /**
     * The domain package containing the {@code Identifiable}
     * interface.
     */
    private static final String DOMAIN_PACKAGE = "dev.daymor.ultimanexus.jvm.domain.identifiable";

    /**
     * The fully qualified name of the {@code Identifiable} interface.
     */
    private static final String IDENTIFIABLE_QUALIFIED_NAME = DOMAIN_PACKAGE + ".Identifiable";

    /**
     * The suffix appended to the source class name for the generated
     * entity.
     */
    private static final String ENTITY_SUFFIX = "Entity";

    /**
     * The field name for the entity identifier.
     */
    private static final String ID_FIELD_NAME = "id";

    /** The nested EntityConfig attribute name. */
    private static final String ENTITY_CONFIG_ATTR = "value";

    /**
     * Package prefixes whose annotations should not be propagated
     * to generated entity fields.
     */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok", ANNOTATION_PACKAGE);

    /** PMD rule for non-instantiable utility classes. */
    private static final String PMD_MISSING_STATIC
        = "category/java/errorprone.xml/MissingStaticMethodInNonInstantiatableClass";

    /** The filter base name for this processor. */
    private static final String FILTER_BASE_NAME = "generate-entity";

    /** Minimum number of components for a composite key. */
    private static final int COMPOSITE_KEY_MIN_COMPONENTS = 2;

    /**
     * Accumulator of source-level input classes exempted from
     * SpotBugs {@code EI_EXPOSE_REP} / {@code EI_EXPOSE_REP2}
     * findings. Shared across processing rounds and flushed once
     * processing completes.
     */
    private @Nullable EntityEmitter emitter;

    /**
     * Registry of {@link EntityGenerationExtension} services loaded
     * via {@link java.util.ServiceLoader} during {@link #init}. Threaded
     * through every {@link EntityClassGenerator} so extensions can
     * contribute vendor-specific emission via the SPI instead of the
     * hardcoded paths.
     */
    @SuppressWarnings("PMD.UseProperClassLoader")
    @Override
    public void init(final ProcessingEnvironment processingEnvironment) {

        super.init(processingEnvironment);
        // The processor's own classloader has the extension
        // service files on its annotation-processor path — the
        // thread-context classloader is not reliable here because
        // javac sets it to the build tool's loader.
        emitter = new EntityEmitter(getClass().getCanonicalName(),
            EntityGenerationExtensions.load(JpaGenerateEntityProcessor.class.getClassLoader()),
            new JavacSourceEnvironment(processingEnvironment));
    }

    private EntityEmitter requireEmitter() {

        return Objects.requireNonNull(emitter, "init(ProcessingEnvironment) has not run");
    }

    @Override
    public Set<String> getSupportedAnnotationTypes() {

        return Set.of(TriggeredTypes.ANY_ANNOTATION);
    }

    // A neutral wrapper is per-declaration by nature, so the round loop must allocate one each turn.
    @Override
    public boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment roundEnv) {

        final TypeElement annotationType = processingEnv.getElementUtils().getTypeElement(ANNOTATION_TYPE);

        if (annotationType == null) {

            return false;
        }

        for (final Element nonType: TriggeredTypes.nonTypeTargets(roundEnv, annotationType)) {

            processingEnv.getMessager()
                .printMessage(Diagnostic.Kind.ERROR, "@GenerateEntity can only be applied" + " to types.", nonType);
        }

        // The javac elements are wrapped once, here at the front-end boundary: everything downstream
        // reads the neutral declaration, so the same emission serves any source language.
        for (final SourceType typeElement: JavacSourceType
            .wrapAll(TriggeredTypes.annotatedWith(roundEnv, processingEnv.getElementUtils(), annotationType))) {

            if (ElementInspector.isGenerated(typeElement)) {

                continue;
            }
            requireEmitter().emit(typeElement);
        }

        if (roundEnv.processingOver()) {

            requireEmitter().flush();
        }
        return false;
    }
}
