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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.io.IOException;
import java.io.Writer;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedSourceVersion;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.DefaultPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.PersistPhase;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ApplicationClassOption;
import dev.daymor.ultimanexus.jvm.processor.common.element.ElementInspector;
import dev.daymor.ultimanexus.jvm.processor.common.featureflag.DeclaredFlags;
import dev.daymor.ultimanexus.jvm.processor.common.migration.FrameworkTables;
import dev.daymor.ultimanexus.jvm.processor.common.migration.MigrationLock;
import dev.daymor.ultimanexus.jvm.processor.common.migration.MigrationRegistrar;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.TriggeredTypes;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.EntityMetadataReport;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceType;

/**
 * Tier 3 annotation processor for {@code @GenerateApplication}.
 *
 * <p>
 * Scans the annotated class for inner types (records, interfaces,
 * classes) and generates a complete CRUD stack for each one using
 * the {@link dev.daymor.ultimanexus.jvm.processor.java.spring.stack.StackGenerationOrchestrator}. Also generates a
 * {@code @SpringBootApplication} main class via
 * {@link ApplicationClassGenerator}.
 * </p>
 *
 * {@snippet :
 * @GenerateApplication
 * public final class MyApp {
 *
 *     public record Company(@Nullable UUID id, @Nullable String name) {}
 *
 *     public record Department(@Nullable UUID id, @Nullable String title) {}
 * }
 * // Generates all CRUD classes for Company and Department,
 * // plus MyAppApplication.java
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SupportedSourceVersion(SourceVersion.RELEASE_25)
public class ApplicationProcessor extends AbstractProcessor {

    /** Fully qualified name of the annotation this processor triggers on. */
    private static final String ANNOTATION_TYPE = "dev.daymor.ultimanexus.jvm.annotation.GenerateApplication";

    /** Generates the application and holds the artefacts accumulated across the compilation. */
    private ApplicationEmitter emitter = new ApplicationEmitter(ApplicationProcessor.class.getCanonicalName(),
        EntityGenerationExtensions.empty(), MigrationRegistrar.forOptions(Map.of()));

    /** Whether the host-free main class was already considered; it is generated in the first round only. */
    private boolean hostFreeConsidered;

    /** Whether the null-marked package files were already considered; they are generated in the first round only. */
    private boolean nullMarkedConsidered;

    @SuppressWarnings("PMD.UseProperClassLoader")
    @Override
    public void init(final ProcessingEnvironment processingEnvironment) {

        super.init(processingEnvironment);
        // Shared with the stack processor: standalone entities compiled beside the application belong to
        // the same schema, so both register into one migration rather than each numbering its own.
        emitter = new ApplicationEmitter(ApplicationProcessor.class.getCanonicalName(),
            EntityGenerationExtensions.load(ApplicationProcessor.class.getClassLoader()),
            MigrationRegistrar.forCompilation(processingEnv.getElementUtils(), processingEnv.getOptions()));
    }

    @Override
    public Set<String> getSupportedAnnotationTypes() {

        return Set.of(TriggeredTypes.ANY_ANNOTATION);
    }

    @Override
    public Set<String> getSupportedOptions() {

        final Set<String> options = new HashSet<>(FrameworkTables.options());
        options.addAll(Set.of(MigrationRegistrar.PROVIDER_OPTION, MigrationLock.OPTION, MigrationLock.RETIRED_OPTION,
            PersistPhase.OPTION, DefaultPersistence.OPTION, ApplicationClassOption.OPTION, NullMarkedOption.OPTION,
            NullMarkedOption.EXCLUDE_OPTION, DeclaredFlags.OPTION, EntityMetadataReport.OPTION));
        return Set.copyOf(options);
    }

    // A neutral wrapper is per-declaration by nature, so the round loop must allocate one each turn.
    @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
    @Override
    public boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment roundEnv) {

        if (!hostFreeConsidered) {

            hostFreeConsidered = true;
            new HostFreeApplication(ApplicationProcessor.class.getCanonicalName(), processingEnv.getOptions(),
                name -> processingEnv.getElementUtils().getTypeElement(name) != null,
                file -> file.writeTo(processingEnv.getFiler()),
                message -> processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, message)).emit();
        }

        if (!nullMarkedConsidered) {

            nullMarkedConsidered = true;
            emitNullMarkedPackages(roundEnv);
        }
        final TypeElement annotationType = processingEnv.getElementUtils().getTypeElement(ANNOTATION_TYPE);

        if (annotationType == null) {

            return false;
        }
        final JavacSourceEnvironment environment = new JavacSourceEnvironment(processingEnv);

        for (final TypeElement typeElement: TriggeredTypes.annotatedWith(roundEnv, processingEnv.getElementUtils(),
            annotationType)) {

            if (!ElementInspector.isGenerated(new JavacSourceType(typeElement))) {

                emitter.emit(new JavacSourceType(typeElement), environment);
            }
        }

        if (roundEnv.processingOver()) {

            emitter.flush(environment);
        }
        return false;
    }

    private void emitNullMarkedPackages(final RoundEnvironment roundEnv) {

        final NullMarkedOption option;

        try {

            option = NullMarkedOption.from(processingEnv.getOptions());
        } catch (final IllegalArgumentException e) {

            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, e.getMessage());
            return;
        }

        if (!option.enabled()) {

            return;
        }
        final Set<String> sourcePackages = new TreeSet<>();
        final Set<String> documented = new HashSet<>();

        for (final Element root: roundEnv.getRootElements()) {

            if (root instanceof final PackageElement packageElement) {

                documented.add(packageElement.getQualifiedName().toString());
            } else if (root instanceof TypeElement) {

                final PackageElement packageElement = processingEnv.getElementUtils().getPackageOf(root);

                if (!packageElement.isUnnamed()) {

                    sourcePackages.add(packageElement.getQualifiedName().toString());
                }
            }
        }
        new NullMarkedPackages(ApplicationProcessor.class.getCanonicalName(), option,
            name -> processingEnv.getElementUtils().getTypeElement(name) != null, this::writePackageInfo,
            message -> processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, message))
            .emit(sourcePackages, documented);
    }

    private void writePackageInfo(final String packageName, final String content) throws IOException {

        try (Writer writer = processingEnv.getFiler().createSourceFile(packageName + ".package-info").openWriter()) {

            writer.write(content);
        }
    }
}
