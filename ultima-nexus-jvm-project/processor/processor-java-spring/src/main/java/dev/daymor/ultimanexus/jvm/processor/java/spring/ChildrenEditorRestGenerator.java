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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.ChildrenEditing;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.VersioningEmitter;

/**
 * Generates the REST endpoints a client with no page of its own - a Compose app - edits a parent's ordered children
 * through.
 *
 * <p>
 * The child's stack writes them when the parent's collection declares {@code CHILDREN_EDITOR}, beside the accessor the
 * Vaadin and htmx editors use, and delegates to it: one read answering the whole editor and one replace storing the
 * list in one transaction. The accessor loads the parent through the parent's own service on every call and runs its
 * write guard before storing, so the endpoints give the answer the parent's own page gives for a parent the caller may
 * not read (not found) or may not change (refused), and store each child through the child's service so its ownership
 * and write guards apply to every row.
 * </p>
 *
 * <p>
 * The endpoints sit under the parent's path, so the filter chain applies the parent's role matrix to them and never the
 * child's. The child's own role rules are applied by the accessor, the one place every editor shares, so the
 * controller carries no authorization of its own.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile controller = new ChildrenEditorRestGenerator(childMeta, toParent, "proc.Name").controller();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ChildrenEditorRestGenerator {

    /** The package of the editor's wire types. */
    private static final String CONTRACT_UI = "dev.daymor.ultimanexus.jvm.application.contract.ui";

    /** The editor as a client reads it. */
    private static final ClassName EDITOR = ClassName.get(CONTRACT_UI, "UiChildEditor");

    /** One row of the editor. */
    private static final ClassName ROW = ClassName.get(CONTRACT_UI, "UiChildRow");

    /** The path variable carrying the parent's identifier. */
    private static final String ID = "id";

    /** Returns the accessor's editor of the parent. */
    private static final String RETURN_EDITOR = "return $N.editor($N)";

    /** The accessor field. */
    private static final String ACCESSOR = "accessor";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The child entity metadata. */
    private final EntityMetadata childMeta;

    /** The child's to-one relationship to the parent. */
    private final RelationshipDescriptor toParent;

    /** What the parent declared. */
    private final ChildrenEditing editing;

    /** The processor name for {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a generator.
     *
     * @param childMeta     the child entity metadata.
     * @param toParent      the child's to-one relationship to the parent, whose parent declared the editor.
     * @param processorName the processor name for {@code @Generated}.
     */
    public ChildrenEditorRestGenerator(
        final EntityMetadata childMeta, final RelationshipDescriptor toParent, final String processorName) {

        this.childMeta = childMeta;
        this.toParent = toParent;
        this.editing = requireEditing(toParent);
        this.processorName = processorName;
    }

    private static ChildrenEditing requireEditing(final RelationshipDescriptor toParent) {

        final ChildrenEditing declared = toParent.inverseReads().editing();

        if (declared == null) {

            throw new IllegalArgumentException("The parent declared no CHILDREN_EDITOR for " + toParent);
        }
        return declared;
    }

    /**
     * Generates the controller.
     *
     * @return the generated file.
     */
    public JavaFile controller() {

        final ClassName controllerType = ClassName.get(childMeta.packageName(), editing.controllerName());
        final ClassName accessorType = ClassName.get(childMeta.packageName(), editing.accessorName());
        final TypeSpec.Builder builder = TypeSpec.classBuilder(controllerType)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.REST_CONTROLLER)
            .addAnnotation(VersioningEmitter.controllerMapping(toParent.targetRestPath(), childMeta.apiMeta()))
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE, "$S", processorName).build())
            .addField(FieldSpec.builder(accessorType, ACCESSOR, Modifier.PRIVATE, Modifier.FINAL).build())
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(ParameterSpec.builder(accessorType, ACCESSOR, Modifier.FINAL).build())
                .addStatement("this.$N = $N", ACCESSOR, ACCESSOR)
                .build());
        builder.addMethod(MethodSpec.methodBuilder("editor")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(
                AnnotationSpec.builder(ActionClassNames.GET_MAPPING).addMember(VALUE, "$S", editing.restPath()).build())
            .returns(EDITOR)
            .addParameter(idParameter())
            .addStatement(RETURN_EDITOR, ACCESSOR, ID)
            .build());
        builder
            .addMethod(MethodSpec.methodBuilder("replace")
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(replaceMapping())
                .returns(EDITOR)
                .addParameter(idParameter())
                .addParameter(ParameterSpec
                    .builder(ParameterizedTypeName.get(ClassName.get(List.class), ROW), "rows", Modifier.FINAL)
                    .addAnnotation(ActionClassNames.REQUEST_BODY)
                    .build())
                .addStatement("$N.replace($N, rows)", ACCESSOR, ID)
                .addStatement(RETURN_EDITOR, ACCESSOR, ID)
                .build());
        return JavaFile.builder(controllerType.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private AnnotationSpec replaceMapping() {

        final AnnotationSpec override = VersioningEmitter.methodMapping(SpringClassNames.PUT_MAPPING,
            VersioningEmitter.consumesFor(childMeta.apiMeta()), List.of(editing.restPath()));

        if (override != null) {

            return override;
        }
        return AnnotationSpec.builder(SpringClassNames.PUT_MAPPING).addMember(VALUE, "$S", editing.restPath()).build();
    }

    private ParameterSpec idParameter() {

        final TypeName idType = editing.parentIdType();

        return ParameterSpec.builder(idType, ID, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(ActionClassNames.PATH_VARIABLE).addMember(VALUE, "$S", ID).build())
            .build();
    }
}
