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

import java.io.Serial;
import java.util.Map;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.i18n.TranslationTemplateWriter;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Drives the once-per-app default landing-index emission across an annotation
 * processor's rounds: records which rendering backends each generated frontend
 * entity produced and the frontend sub-package they share, then flushes a single
 * root index artefact per backend once processing completes.
 *
 * <p>
 * A generated multi-entity frontend app needs one working root page that links
 * every generated view. This registrar accumulates that need and emits the thin
 * glue: a Vaadin {@code GeneratedIndexRouteRegistrar} mounting the framework's
 * {@code IndexView} at path {@code ""} (deferring to a hand-written
 * {@code @Route("")} when one exists), and an htmx {@code GeneratedIndexController}
 * serving the framework's index template at {@code /ui}. The index content is
 * runtime-derived from the shared navigation registry, so both artefacts are thin.
 * A fixed simple name per artefact guarantees exactly one of each per app. When no
 * frontend entity was recorded, the flush is a no-op.
 * </p>
 *
 * {@snippet :
 * FrontendIndexWriter writer = new FrontendIndexWriter("proc.Name");
 * writer.record(metadata);
 * writer.writeOnceIfReady(environment, type);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FrontendIndexWriter {

    /** The Vaadin root registrar simple name, fixed so one is emitted per app. */
    private static final String REGISTRAR_NAME = "GeneratedIndexRouteRegistrar";

    /** The htmx root controller simple name, fixed so one is emitted per app. */
    private static final String CONTROLLER_NAME = "GeneratedIndexController";

    /** The default application navigation title the index renders. */
    private static final String INDEX_TITLE = "Ultima Nexus";

    /** The Vaadin root route the registrar mounts the index view at. */
    private static final String ROOT_ROUTE = "";

    /** The htmx root path the index controller serves. */
    private static final String UI_ROOT_PATH = "/ui";

    /** The Thymeleaf view name the htmx index controller returns. */
    private static final String INDEX_TEMPLATE = "ultima-nexus-frontend/index";

    /** The htmx index model attribute name carrying the page title. */
    private static final String TITLE_ATTRIBUTE = "title";

    /** The htmx index handler parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The annotation-member name shared by {@code @Generated} and {@code @GetMapping}. */
    private static final String VALUE_MEMBER = "value";

    /** The frontend sub-package the generated views and this app index share. */
    private static final String FRONTEND_SUBPACKAGE = ".frontend";

    /** Collects the application's own translatable words as they are generated. */
    private final TranslationTemplateWriter translations = new TranslationTemplateWriter();

    /** The canonical processor name embedded in {@code @Generated}. */
    private final String processorName;

    /** Whether any recorded entity generated a Vaadin frontend view. */
    private boolean anyVaadin;

    /** Whether any recorded entity generated an htmx frontend view. */
    private boolean anyHtmx;

    /**
     * Whether the index artefacts have already been written. The write happens in
     * the round that records the frontend entities, not the final round, so the
     * generated sources are subject to normal annotation processing rather than
     * skipped as created too late.
     */
    private boolean written;

    /**
     * The frontend sub-package the index artefacts are emitted into. The
     * alphabetically-smallest package seen is kept so the target is deterministic
     * across processing rounds regardless of the order entities arrive in.
     */
    @Nullable
    private String frontendPackage;

    /**
     * Creates a frontend-index writer.
     *
     * @param processor the canonical processor name for {@code @Generated}.
     */
    public FrontendIndexWriter(final String processor) {

        this.processorName = processor;
    }

    /**
     * Records the words an entity's screens show that the application may translate: its name, its fields'
     * labels, and the names heading its attachment sections.
     *
     * @param metadata   the resolved entity metadata.
     * @param storeFiles the entity's attachments.
     */
    // Recorded here rather than in each generator: this is already the one place that sees every
    // entity with a frontend, whatever renderer it emits for, so the template cannot go out of step
    // with what was actually generated.
    private void recordTranslatableWords(final EntityMetadata metadata, final StoreFileConfigs storeFiles) {

        final String entity = metadata.entitySimpleName();
        translations.addEntity(entity);

        for (final FrontendFieldModel field: FrontendViewModel.of(metadata, Set.of()).fields()) {

            translations.addField(entity, field.name(), field.label());

            if (!field.presentation().contextLabel().isEmpty()) {

                translations.addContextLabel(entity, field.name(), field.presentation().contextLabel());
            }
        }

        // A named attachment's section is headed by its own name; the unnamed one uses the framework's
        // "Attachments", which is already translated.
        for (final StoreFileConfig attachment: storeFiles.uploadable()) {

            if (!attachment.isDefaultName()) {

                translations.addField(entity, attachment.name(), FrontendViewModel.labelOf(attachment.name()));
            }
        }
    }

    /**
     * Records what an entity's frontend needs from the shared index.
     *
     * @param metadata   the entity being generated.
     * @param storeFiles the entity's attachments, whose names head the screens' attachment sections.
     */
    public void record(final EntityMetadata metadata, final StoreFileConfigs storeFiles) {

        final FrontendDirective directive = metadata.adapterPlan().frontendDirective();

        if (directive == null) {

            return;
        }
        anyVaadin = anyVaadin || directive.emitsFor(FrontendViewModel.VAADIN);
        anyHtmx = anyHtmx || directive.emitsFor(FrontendViewModel.HTMX);
        recordTranslatableWords(metadata, storeFiles);
        final String entityFrontendPackage = metadata.packageName() + FRONTEND_SUBPACKAGE;

        if (frontendPackage == null || entityFrontendPackage.compareTo(frontendPackage) < 0) {

            frontendPackage = entityFrontendPackage;
        }
    }

    /**
     * Flushes the recorded index artefacts to the filer exactly once: the Vaadin
     * registrar when a Vaadin view was generated, the htmx controller when an htmx
     * view was, both into the recorded frontend sub-package. Called at the end of
     * each round; it writes on the first round that recorded a frontend entity and
     * is a no-op on every later round and when no frontend entity was recorded, so
     * the generated sources are created in a normal round rather than the last.
     *
     * @param environment the host compiler services.
     * @param origin      a declaration from the round the index is emitted in.
     */
    public void writeOnceIfReady(final SourceEnvironment environment, final SourceType origin) {

        if (written || frontendPackage == null) {

            return;
        }
        written = true;

        if (anyVaadin) {

            environment.output().write(vaadinRegistrar(), origin);
        }

        if (anyHtmx) {

            environment.output().write(htmxController(), origin);
        }
        // The template is written whichever renderer was generated: the words it keys are the
        // application's own, and a Compose-only frontend needs them translated just as much.
        translations.writeIfNotEmpty(environment);
    }

    private JavaFile vaadinRegistrar() {

        final MethodSpec constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addStatement("super($T.of($S, $T.class))", Map.class, ROOT_ROUTE, FrontendClassNames.VAADIN_INDEX_VIEW)
            .build();

        final TypeSpec type = TypeSpec.classBuilder(REGISTRAR_NAME)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generated())
            .addAnnotation(FrontendClassNames.COMPONENT)
            .superclass(FrontendClassNames.GENERATED_ROUTE_REGISTRAR)
            .addField(serialVersionUid())
            .addMethod(constructor)
            .build();
        return file(type);
    }

    private JavaFile htmxController() {

        final MethodSpec index = MethodSpec.methodBuilder("index")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(AnnotationSpec.builder(FrontendClassNames.GET_MAPPING)
                .addMember(VALUE_MEMBER, "$S", UI_ROOT_PATH)
                .build())
            .returns(String.class)
            .addParameter(FrontendClassNames.SPRING_MODEL, MODEL_PARAM, Modifier.FINAL)
            .addStatement("model.addAttribute($S, $S)", TITLE_ATTRIBUTE, INDEX_TITLE)
            .addStatement("return $S", INDEX_TEMPLATE)
            .build();

        final TypeSpec type = TypeSpec.classBuilder(CONTROLLER_NAME)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generated())
            .addAnnotation(FrontendClassNames.HTMX_VIEW)
            .addMethod(index)
            .build();
        return file(type);
    }

    private static FieldSpec serialVersionUid() {

        return FieldSpec.builder(TypeName.LONG, "serialVersionUID", Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
            .addAnnotation(Serial.class)
            .initializer("1L")
            .build();
    }

    private AnnotationSpec generated() {

        return AnnotationSpec.builder(ProcessorClassNames.GENERATED)
            .addMember(VALUE_MEMBER, "$S", processorName)
            .build();
    }

    private JavaFile file(final TypeSpec type) {

        return JavaFile.builder(frontendPackage, type).indent("    ").skipJavaLangImports(true).build();
    }
}
