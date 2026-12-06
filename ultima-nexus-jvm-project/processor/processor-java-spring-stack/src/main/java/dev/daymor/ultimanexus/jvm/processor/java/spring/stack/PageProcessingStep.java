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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;

import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.PageDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.SourcePageDirectiveReader;
import dev.daymor.ultimanexus.jvm.processor.common.element.ElementInspector;
import dev.daymor.ultimanexus.jvm.processor.common.filter.SpotBugsFilterWriter;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceType;

/**
 * Processes {@code @GeneratePage} declarations into generated Vaadin and htmx
 * page views.
 *
 * <p>
 * A declared page is not tied to a single entity, so it is handled outside the
 * per-entity generation pass: this step scans the round for
 * {@code @GeneratePage} types, resolves each embedded entity's generated view
 * and accessor class names, and drives {@link PageGenerator}. Keeping it in its
 * own class keeps {@link StackProcessor} cohesive.
 * </p>
 *
 * <p>
 * An embedded entity's route, labels, and columns are resolved through the same
 * {@link FrontendViewModel} helpers that drive that entity's own views, so a
 * dashboard section always matches the list it links to.
 * </p>
 *
 * {@snippet :
 *
 * new PageProcessingStep(processingEnv, "proc.Name", extensions, filterWriter).process(roundEnv);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class PageProcessingStep {

    /** The {@code @GeneratePage} annotation FQN. */
    private static final String PAGE_ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation.GeneratePage";

    /** The processing environment supplying elements, types, filer, and messager. */
    private final ProcessingEnvironment processingEnv;

    /** The originating processor name for the {@code @Generated} stamp. */
    private final String processorName;

    /** The persistence extensions deciding which properties are real columns. */
    private final EntityGenerationExtensions extensions;

    /** Exempts the emitted controllers from the checks a generated peer cannot answer. */
    private final SpotBugsFilterWriter filterWriter;

    /**
     * Creates a page-processing step.
     *
     * @param processingEnv the processing environment
     * @param processorName the originating processor name
     * @param extensions    the registered persistence extensions, so an embedded
     *                      entity's columns exclude the same fields its own list
     *                      view does
     * @param filterWriter  exempts the emitted controllers from the static-analysis
     *                      checks a generated peer cannot answer for itself
     */
    PageProcessingStep(
        final ProcessingEnvironment processingEnv, final String processorName,
        final EntityGenerationExtensions extensions, final SpotBugsFilterWriter filterWriter) {

        this.processingEnv = processingEnv;
        this.processorName = processorName;
        this.extensions = extensions;
        this.filterWriter = filterWriter;
    }

    /**
     * Generates the page views for every {@code @GeneratePage} type in the round.
     *
     * @param roundEnv the current round environment
     */
    // A neutral wrapper is per-declaration by nature, so the round loop must allocate one each turn.
    @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
    void process(final RoundEnvironment roundEnv) {

        final TypeElement pageAnnotation = processingEnv.getElementUtils().getTypeElement(PAGE_ANNOTATION);

        if (pageAnnotation == null) {

            return;
        }

        final SourceEnvironment environment = new JavacSourceEnvironment(processingEnv);

        for (final Element element: roundEnv.getElementsAnnotatedWith(pageAnnotation)) {

            if (element instanceof final TypeElement pageType
                && !ElementInspector.isGenerated(new JavacSourceType(pageType))) {

                processPage(new JavacSourceType(pageType), environment);
            }
        }
    }

    private void processPage(final SourceType pageType, final SourceEnvironment environment) {

        final Optional<SourceAnnotation> annotation = pageType.annotation(PAGE_ANNOTATION);

        if (annotation.isEmpty()) {

            return;
        }
        final PageDirective directive = SourcePageDirectiveReader.read(annotation.get());
        final PageGenerator generator = new PageGenerator(pageType.packageName(), pageType.simpleName(), processorName,
            directive, PageEmbeddedEntityResolver.resolveEmbeds(annotation.get(), environment, extensions));

        final List<JavaFile> sink = new ArrayList<>();
        generator.appendTo(sink);

        for (final JavaFile file: sink) {

            // A generated page controller stores the data accessor it is constructed with, which is what
            // EI_EXPOSE_REP2 reports. Registered from what was actually emitted, so the exemption can
            // never name a class the generator did not write.
            filterWriter.addClass(file.packageName + '.' + file.typeSpec.name);
            environment.output().write(file, pageType);
        }
    }
}
