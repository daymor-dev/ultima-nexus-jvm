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

import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Emits the generated Vaadin route registrar ({@code {Entity}RouteRegistrar})
 * that defers a generated view's routes to a hand-written one.
 *
 * <p>
 * The generated list and form views carry {@code @Route(registerAtStartup = false)}
 * so Vaadin never auto-registers them, and this registrar — a component extending
 * {@code AbstractGeneratedRouteRegistrar} — registers each path at service init
 * only when the application-scope registry has none. So a hand-written
 * {@code @Route("tickets")} view transparently wins while the rest of the generated
 * frontend still registers. Kept out of {@link FrontendViewGenerator} so that class
 * stays under its method-count ceiling, mirroring the accessor generators.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile registrar
 *     = new FrontendRouteRegistrarGenerator(metadata, processorName, view, "TicketRouteRegistrar", listType, formType)
 *         .generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendViewGenerator
 * @since  0.9.0
 */
final class FrontendRouteRegistrarGenerator {

    /** The frontend subpackage the registrar is emitted into. */
    private static final String FRONTEND_SUBPACKAGE = ".frontend";

    /** The entity metadata whose views the registrar registers. */
    private final EntityMetadata metadata;

    /** The originating processor name for the {@code @Generated} stamp. */
    private final String processorName;

    /** The resolved view model carrying the list and form route paths. */
    private final FrontendViewModel view;

    /** The generated registrar's simple name. */
    private final String simpleName;

    /** The generated list view the registrar registers. */
    private final ClassName listType;

    /** The generated form view the registrar registers. */
    private final ClassName formType;

    /**
     * Builds the generator for the given entity's Vaadin views.
     *
     * @param entityMetadata the entity metadata
     * @param processor      the {@code @Generated} value
     * @param viewModel      the resolved view model carrying the route paths
     * @param registrarName  the generated registrar simple name
     * @param listView       the generated list view type
     * @param formView       the generated form view type
     */
    FrontendRouteRegistrarGenerator(
        final EntityMetadata entityMetadata, final String processor, final FrontendViewModel viewModel,
        final String registrarName, final ClassName listView, final ClassName formView) {

        this.metadata = entityMetadata;
        this.processorName = processor;
        this.view = viewModel;
        this.simpleName = registrarName;
        this.listType = listView;
        this.formType = formView;
    }

    /**
     * Generates the registrar file.
     *
     * @return the generated registrar file
     */
    JavaFile generate() {

        final MethodSpec constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addStatement("super($T.of($S, $T.class, $S, $T.class))", Map.class, view.route(), listType,
                view.formRoute(), formType)
            .build();

        final TypeSpec type = TypeSpec.classBuilder(simpleName)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build())
            .addAnnotation(FrontendClassNames.COMPONENT)
            .superclass(FrontendClassNames.GENERATED_ROUTE_REGISTRAR)
            .addMethod(constructor)
            .build();

        return JavaFile.builder(metadata.packageName() + FRONTEND_SUBPACKAGE, type)
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }
}
