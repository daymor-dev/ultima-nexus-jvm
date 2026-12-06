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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Emits the generated soft-delete trash-and-restore accessor
 * ({@code {Entity}FrontendRestoreAccessor}) that backs a restorable entity's
 * Vaadin trash grid.
 *
 * <p>
 * The accessor implements the neutral {@code FrontendRestoreAccessor} seam over
 * the same delegate the {@code {Entity}FrontendDataAccessor} uses — the in-process
 * service for the monorepo binding, the generated typed client for the multi-repo
 * binding — so the base view lists the deleted rows and restores a chosen one
 * regardless of how the data is reached. Kept out of {@link FrontendViewGenerator}
 * so that class stays under its method-count ceiling, mirroring the transition,
 * action, and relationship accessor generators.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile accessor
 *     = new FrontendRestoreAccessorGenerator(metadata, processorName, binding, "DraftFrontendRestoreAccessor")
 *         .generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    FrontendViewGenerator
 * @since  0.9.0
 */
final class FrontendRestoreAccessorGenerator {

    /** The injected delegate field name. */
    private static final String DELEGATE_FIELD = "delegate";

    /** The id parameter name. */
    private static final String ID_PARAM = "id";

    /** The entity under generation. */
    private final EntityMetadata metadata;

    /** The originating processor name for the {@code @Generated} stamp. */
    private final String processorName;

    /** The data-binding resolver supplying the delegate and its calls. */
    private final FrontendBinding binding;

    /** The package the generated accessor is emitted into. */
    private final String targetPackage;

    /** The generated accessor's simple name. */
    private final String simpleName;

    /**
     * Creates a restore-accessor generator for one entity.
     *
     * @param metadata      the entity metadata
     * @param processorName the originating processor name
     * @param binding       the data-binding resolver (service vs client)
     * @param targetPackage the package the accessor is emitted into
     * @param simpleName    the generated accessor simple name
     */
    FrontendRestoreAccessorGenerator(
        final EntityMetadata metadata, final String processorName, final FrontendBinding binding,
        final String targetPackage, final String simpleName) {

        this.metadata = metadata;
        this.processorName = processorName;
        this.binding = binding;
        this.targetPackage = targetPackage;
        this.simpleName = simpleName;
    }

    /**
     * Generates the restore accessor as a {@link JavaFile}.
     *
     * @return the generated accessor file
     */
    JavaFile generate() {

        final ClassName model = binding.modelType();
        final TypeName idType = metadata.boxedIdType();

        final MethodSpec constructor
            = binding.bindDelegate(MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC)).build();
        final MethodSpec findAllDeleted = MethodSpec.methodBuilder("findAllDeleted")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(FrontendClassNames.LIST, model))
            .addStatement("return $L", binding.findAllDeletedCall())
            .build();
        final MethodSpec restore = MethodSpec.methodBuilder("restore")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(idType, ID_PARAM, Modifier.FINAL)
            .addStatement(binding.restoreByIdCall())
            .build();
        final TypeSpec type = TypeSpec.classBuilder(simpleName)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build())
            .addAnnotation(FrontendClassNames.COMPONENT)
            .addSuperinterface(ParameterizedTypeName.get(FrontendClassNames.FRONTEND_RESTORE_ACCESSOR, model, idType))
            .addField(binding.delegateType(), DELEGATE_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .addMethod(constructor)
            .addMethod(findAllDeleted)
            .addMethod(restore)
            .build();
        return JavaFile.builder(targetPackage, type).indent("    ").skipJavaLangImports(true).build();
    }
}
