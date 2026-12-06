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

import java.util.Set;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedSourceVersion;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.PersistPhase;
import dev.daymor.ultimanexus.jvm.processor.common.filter.PmdFilterWriter;
import dev.daymor.ultimanexus.jvm.processor.common.filter.SpotBugsFilterWriter;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceType;

/**
 * Annotation processor that scans for
 * {@code jakarta.persistence.Entity}-annotated types and emits a
 * SpotBugs filter file exempting each entity class and every
 * nested class under it (e.g. Lombok-generated {@code $Builder}
 * inner classes) from {@code EI_EXPOSE_REP} and
 * {@code EI_EXPOSE_REP2} findings.
 *
 * <p>
 * JPA entities and their associated builder classes intentionally
 * hold mutable collection references because Hibernate's
 * dirty-tracking depends on receiving back the exact collection
 * instance it handed out. Defensive copies break orphan removal
 * and change detection, so SpotBugs' "expose internal
 * representation" findings — while technically accurate — are not
 * actionable on JPA entities and must be suppressed.
 * </p>
 *
 * <p>
 * This processor treats hand-written and
 * framework-generated entities identically: both are
 * {@code @Entity}-annotated in the source tree (generated
 * entities appear in subsequent annotation-processing rounds of
 * the same compile), so a single scan covers both cases.
 * </p>
 *
 * <p>
 * {@code process()} returns {@code false} so the annotation is
 * not claimed — other processors that also handle {@code @Entity}
 * (for example, JPA-modelgen) continue to see it.
 * </p>
 *
 * {@snippet :
 * @Entity
 * public class CompanyEntity {
 *
 *     @Id
 *     private UUID id;
 *
 *     @OneToMany
 *     private Set<TagEntity> tags;
 * }
 * // Emits a filter entry exempting CompanyEntity and any nested
 * // class (CompanyEntity$Builder, etc.) from EI_EXPOSE_REP /
 * // EI_EXPOSE_REP2.
 * }
 *
 * @author Malcolm Rozé
 * @see    SpotBugsFilterWriter
 * @since  0.9.0
 */
@SupportedSourceVersion(SourceVersion.RELEASE_25)
public class EntityFilterProcessor extends AbstractProcessor {

    /** The fully-qualified name of the JPA {@code @Entity} marker. */
    private static final String ENTITY_ANNOTATION = "jakarta.persistence.Entity";

    /** The fully-qualified name of the JPA {@code @Embeddable} marker. */
    private static final String EMBEDDABLE_ANNOTATION = "jakarta.persistence.Embeddable";

    /** The filter-file stem produced by this processor. */
    private static final String FILTER_BASE_NAME = "jpa-entities";

    /** The PMD rule for field/method name collisions in builders. */
    private static final String PMD_FIELD_NAME_RULE = "category/java/errorprone.xml/AvoidFieldNameMatchingMethodName";

    /** The inner builder class name used by entity builders. */
    private static final String BUILDER_CLASS_NAME = "Builder";

    /**
     * SpotBugs accumulator. Re-used across rounds so entities
     * discovered in later rounds are included in a single file.
     */
    private final SpotBugsFilterWriter filterWriter = new SpotBugsFilterWriter(FILTER_BASE_NAME);

    /**
     * PMD accumulator for {@code AvoidFieldNameMatchingMethodName}
     * on entity builder inner classes.
     */
    private final PmdFilterWriter pmdFilterWriter = new PmdFilterWriter(FILTER_BASE_NAME);

    @Override
    public Set<String> getSupportedOptions() {

        return Set.of(PersistPhase.OPTION);
    }

    @Override
    public Set<String> getSupportedAnnotationTypes() {

        return Set.of(ENTITY_ANNOTATION, EMBEDDABLE_ANNOTATION);
    }

    @Override
    public boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment roundEnv) {

        // A migrations-phase compile exists only to harvest the schema the stack processor emits.
        // This processor contributes nothing to it, and generating here would emit sources
        // referencing a stack that phase never produces — resolution errors for code nothing reads.
        if (PersistPhase.from(processingEnv.getOptions()) == PersistPhase.MIGRATIONS) {

            return true;
        }

        registerAnnotated(roundEnv, ENTITY_ANNOTATION, true);
        registerAnnotated(roundEnv, EMBEDDABLE_ANNOTATION, false);

        if (roundEnv.processingOver()) {

            final JavacSourceEnvironment environment = new JavacSourceEnvironment(processingEnv);
            filterWriter.writeIfNotEmpty(environment);
            pmdFilterWriter.writeIfNotEmpty(environment);
        }
        return false;
    }

    // A neutral wrapper is per-declaration by nature, so the round loop must allocate one each turn.
    @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
    private void registerAnnotated(
        final RoundEnvironment roundEnv, final String annotationFqn, final boolean addPmdBuilderRule) {

        final TypeElement annotation = processingEnv.getElementUtils().getTypeElement(annotationFqn);

        if (annotation == null) {

            return;
        }

        for (final Element element: roundEnv.getElementsAnnotatedWith(annotation)) {

            if (element instanceof final TypeElement typeElement) {

                final SourceType source = new JavacSourceType(typeElement);
                filterWriter.addClass(source);

                if (addPmdBuilderRule) {

                    pmdFilterWriter.addClassForRule(PMD_FIELD_NAME_RULE, source, BUILDER_CLASS_NAME);
                }
            }
        }
    }
}
