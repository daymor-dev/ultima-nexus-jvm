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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.ChildrenEditing;
import dev.daymor.ultimanexus.jvm.processor.common.ChildrenEditingRequirements;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ChildrenEditorAuthorizerGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionClassNames;

/**
 * Generates the accessor an ordered-children editor on a parent's form reads and saves the children through.
 *
 * <p>
 * The child's stack writes it when the parent's collection declares {@code CHILDREN_EDITOR}: only the child knows the
 * key tying its rows to the parent, the properties a row can edit and the service that stores them. The accessor reads
 * the parent's children in the parent's order through the child's filtered read, and stores a whole list in one
 * transaction through the child's own service - creating the rows with no identifier, updating the rows that changed,
 * removing those left out - so the child's ownership and write guards apply to every row, and the framework stores
 * each child with its place in the list as its position.
 * </p>
 *
 * <p>
 * The accessor is the one place every editor shares, so it applies the rules of both ends: the parent's (the parent is
 * loaded through its own service, and a replace asks its write guards) and then the child's, through the generated
 * authorizer bean (see {@link ChildrenEditorAuthorizerGenerator}) when the child is secured. The child's read roles
 * guard the read; its write roles and the caller-only part of its save expression guard the replace once, before
 * anything is written; the part of the save expression reading the child is asked for every row created, changed or
 * removed, inside the transaction, so the first refusal rolls the whole replace back.
 * </p>
 *
 * <p>
 * A row offers the child's scalar properties the generated forms can write as text: strings, numbers, booleans,
 * identifiers and enums, except the identifier, the property ordering the children and the property pointing at the
 * parent. Any other property of the child keeps the value it was read with.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile accessor = new ChildrenEditorGenerator(childMeta, toParent, "proc.Name", parentModel).generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// One method per generated member of the accessor (constants, reads, writes, comparison): the count is the size of
// the class it emits, not a decomposition smell.
@SuppressWarnings("PMD.TooManyMethods")
public final class ChildrenEditorGenerator {

    /** Annotation member {@code "value"}. */
    private static final String MEMBER = "value";

    /** The suffix of a generated service. */
    private static final String SERVICE_SUFFIX = "Service";

    /** The parent identifier parameter. */
    private static final String PARENT_ID = "parentId";

    /** A field assignment from the parameter of the same name. */
    private static final String ASSIGN = "this.$N = $N";

    /** Loads the parent through its own service. */
    private static final String LOAD_PARENT = "final $T $N = $N.findById($N)";

    /** The parent as loaded for the caller. */
    private static final String PARENT = "parent";

    /** The submitted row parameter. */
    private static final String ROW_PARAM = "row";

    /** The stored child parameter. */
    private static final String STORED_PARAM = "stored";

    /** The rows of the list, a parameter of the replace method. */
    private static final String ROWS_PARAM = "rows";

    /** The child's identifier getter. */
    private static final String ID_GETTER = "getId";

    /** Returns an expression. */
    private static final String RETURN = "return $L";

    /** The package of the collections. */
    private static final String JAVA_UTIL = "java.util";

    /** The index parameter of the create and update methods. */
    private static final String INDEX = "index";

    /** One builder call of the chain writing a child. */
    private static final String CHAIN = "\n    .$N($L)";

    /** The authorizer bean field. */
    private static final String AUTHORIZER = "authorizer";

    /** The page the children are read in. */
    private static final int PAGE_SIZE = 100;

    /** The child entity metadata. */
    private final EntityMetadata childMeta;

    /** The child's to-one relationship to the parent. */
    private final RelationshipDescriptor toParent;

    /** What the parent declared. */
    private final ChildrenEditing editing;

    /** The processor name for {@code @Generated}. */
    private final String processorName;

    /** The type the child's domain holds its parent as. */
    private final TypeName parentReference;

    /**
     * Creates a generator.
     *
     * @param childMeta       the child entity metadata.
     * @param toParent        the child's to-one relationship to the parent, whose parent declared the editor.
     * @param processorName   the processor name for {@code @Generated}.
     * @param parentReference the type the child's domain holds its parent as.
     */
    public ChildrenEditorGenerator(
        final EntityMetadata childMeta, final RelationshipDescriptor toParent, final String processorName,
        final TypeName parentReference) {

        this.childMeta = childMeta;
        this.toParent = toParent;
        this.editing = requireEditing(toParent);
        this.processorName = processorName;
        this.parentReference = parentReference;
    }

    private static ChildrenEditing requireEditing(final RelationshipDescriptor toParent) {

        final ChildrenEditing declared = toParent.inverseReads().editing();

        if (declared == null) {

            throw new IllegalArgumentException("The parent declared no CHILDREN_EDITOR for " + toParent);
        }
        return declared;
    }

    /**
     * Returns the type of the generated accessor.
     *
     * @param  childMeta the child entity metadata.
     * @param  editing   what the parent declared.
     * @return           the accessor type.
     */
    public static ClassName accessorType(final EntityMetadata childMeta, final ChildrenEditing editing) {

        return ClassName.get(childMeta.packageName(), editing.accessorName());
    }

    /**
     * Returns the child properties a row of the editor offers as inputs, in declaration order.
     *
     * @return the properties.
     */
    public List<PropertyDescriptor> inputs() {

        final String orderBy = toParent.inverseReads().orderBy();
        final TypeName idType = childMeta.idType();
        final List<PropertyDescriptor> inputs = new ArrayList<>();

        for (final PropertyDescriptor property: childMeta.properties()) {

            final boolean identifier = property.type().equals(idType) || property.type().box().equals(idType.box());

            if (!property.isRelationship()
                && !property.isEmbeddable()
                && !property.isAutoEmbeddable()
                && !identifier
                && !property.fieldName().equals(orderBy)
                && (property.isEnum() || ChildrenEditingRequirements.editable(property.type()))) {

                inputs.add(property);
            }
        }
        return inputs;
    }

    /**
     * Generates the accessor.
     *
     * @return the generated file.
     */
    public JavaFile generate() {

        final ClassName accessorType = accessorType(childMeta, editing);
        final ClassName childService
            = ClassName.get(childMeta.entityTypeName().packageName(), childMeta.entitySimpleName() + SERVICE_SUFFIX);
        final ClassName parentService = editing.parentService();
        final String serviceField = NamingConventions.decapitalize(childService.simpleName());
        final TypeName parentId = editing.parentIdType();
        final boolean authorized = ChildrenEditorAuthorizerGenerator.applies(childMeta);
        final ClassName authorizerType = ChildrenEditorAuthorizerGenerator.authorizerType(childMeta, editing);
        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(childService, serviceField, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(parentService, parentServiceField(), Modifier.FINAL).build())
            .addStatement(ASSIGN, serviceField, serviceField)
            .addStatement(ASSIGN, parentServiceField(), parentServiceField());
        final TypeSpec.Builder type = TypeSpec.classBuilder(accessorType)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(MEMBER, "$S", processorName).build())
            .addAnnotation(FrontendClassNames.COMPONENT)
            .addAnnotation(ActionClassNames.TRANSACTIONAL)
            .addSuperinterface(ParameterizedTypeName.get(FrontendClassNames.FRONTEND_CHILDREN_ACCESSOR, parentId))
            .addField(FieldSpec.builder(childService, serviceField, Modifier.PRIVATE, Modifier.FINAL).build())
            .addField(FieldSpec.builder(parentService, parentServiceField(), Modifier.PRIVATE, Modifier.FINAL).build())
            .addMethod(constant("name", String.class, CodeBlock.of("$S", editing.collection())))
            .addMethod(
                constant("label", String.class, CodeBlock.of("$S", FrontendViewModel.labelOf(editing.collection()))))
            .addMethod(fields())
            .addMethod(rowsMethod(parentId))
            .addMethod(replace(serviceField, parentId))
            .addMethod(storedMethod(serviceField, parentId))
            .addMethod(rowMethod())
            .addMethod(differs());

        if (authorized) {

            constructor.addParameter(ParameterSpec.builder(authorizerType, AUTHORIZER, Modifier.FINAL).build())
                .addStatement(ASSIGN, AUTHORIZER, AUTHORIZER);
            type.addField(FieldSpec.builder(authorizerType, AUTHORIZER, Modifier.PRIVATE, Modifier.FINAL).build());
        }
        type.addMethod(constructor.build());
        return JavaFile.builder(accessorType.packageName(), type.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    // The parent's service is named after its type, as the child's is.
    private String parentServiceField() {

        return NamingConventions.decapitalize(editing.parentService().simpleName());
    }

    private static MethodSpec constant(final String name, final Class<?> returns, final CodeBlock value) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returns)
            .addStatement(RETURN, value)
            .build();
    }

    private MethodSpec fields() {

        final List<CodeBlock> declarations = new ArrayList<>();

        for (final PropertyDescriptor property: inputs()) {

            declarations.add(CodeBlock.of("new $T($S, $S, $L)", FrontendClassNames.UI_CHILD_FIELD, property.fieldName(),
                FrontendViewModel.labelOf(property.fieldName()), !property.isNullable()));
        }
        return MethodSpec.methodBuilder("fields")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(FrontendClassNames.LIST, FrontendClassNames.UI_CHILD_FIELD))
            .addStatement("return $T.of($L)", FrontendClassNames.LIST, CodeBlock.join(declarations, ", "))
            .build();
    }

    private MethodSpec rowsMethod(final TypeName parentId) {

        return MethodSpec.methodBuilder(ROWS_PARAM)
            .addAnnotation(Override.class)
            .addAnnotation(AnnotationSpec.builder(ActionClassNames.TRANSACTIONAL).addMember("readOnly", "true").build())
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(FrontendClassNames.LIST, FrontendClassNames.UI_CHILD_ROW))
            .addParameter(ParameterSpec.builder(parentId, PARENT_ID, Modifier.FINAL).build())
            .addStatement(LOAD_PARENT, parentReference, PARENT, parentServiceField(), PARENT_ID)
            .addCode(authorize(ChildrenEditorAuthorizerGenerator.AUTHORIZE_READ))
            .addStatement("return stored($N.getId()).stream().map(this::row).toList()", PARENT)
            .build();
    }

    // The children are read a page at a time in the parent's order, so a list past one page is whole, not cut.
    private MethodSpec storedMethod(final String serviceField, final TypeName parentId) {

        final ClassName model = DomainTypes.domainOf(childMeta);
        final TypeName page = ParameterizedTypeName.get(FrontendClassNames.PAGE, model);

        return MethodSpec.methodBuilder(STORED_PARAM)
            .addModifiers(Modifier.PRIVATE)
            .returns(ParameterizedTypeName.get(FrontendClassNames.LIST, model))
            .addParameter(ParameterSpec.builder(parentId, PARENT_ID, Modifier.FINAL).build())
            .addStatement("final $T filter = $T.of($T.of($S, $T.EQ, $N))", FrontendClassNames.FILTER_REQUEST,
                FrontendClassNames.FILTER_REQUEST, FrontendClassNames.FILTER_CRITERION,
                toParent.inverseFieldName() + ".id", FrontendClassNames.OPERATOR, PARENT_ID)
            .addStatement("final $T<$T> found = new $T<>()", FrontendClassNames.LIST, model,
                FrontendClassNames.ARRAY_LIST)
            .addStatement("$T request = $T.ofPage(1, $L, false)", FrontendClassNames.PAGE_REQUEST,
                FrontendClassNames.PAGE_REQUEST, PAGE_SIZE)
            .addStatement("boolean more = true")
            .beginControlFlow("while (more)")
            .addStatement("final $T slice = $N.findAll(filter, $T.of(request, $T.<$T>by($T.<$T>asc($S))))", page,
                serviceField, FrontendClassNames.FIND_ALL_QUERY, FrontendClassNames.ORDER, model,
                FrontendClassNames.SORT, model, toParent.inverseReads().orderBy())
            .addStatement("found.addAll(slice.content())")
            .addStatement("more = slice.hasNext()")
            .beginControlFlow("if (more)")
            .addStatement("request = slice.nextPageRequest()")
            .endControlFlow()
            .endControlFlow()
            .addStatement("return found")
            .build();
    }

    private MethodSpec rowMethod() {

        final ClassName model = DomainTypes.domainOf(childMeta);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(ROW_PARAM)
            .addModifiers(Modifier.PRIVATE)
            .returns(FrontendClassNames.UI_CHILD_ROW)
            .addParameter(ParameterSpec.builder(model, "child", Modifier.FINAL).build())
            .addStatement("final $T<$T, $T> values = new $T<>()", FrontendClassNames.MAP, String.class, String.class,
                ClassName.get(JAVA_UTIL, "LinkedHashMap"));

        for (final PropertyDescriptor property: inputs()) {

            method.addStatement("values.put($S, $T.show(child.$N()))", property.fieldName(),
                FrontendClassNames.FRONTEND_CHILDREN,
                DomainTypes.readAccessor(childMeta, model, property.fieldName(), property.type()));
        }
        return method
            .addStatement("return new $T($T.valueOf(child.$N()), values)", FrontendClassNames.UI_CHILD_ROW,
                String.class, ID_GETTER)
            .build();
    }

    private MethodSpec replace(final String serviceField, final TypeName parentId) {

        final ClassName model = DomainTypes.domainOf(childMeta);
        final TypeSpec writer = TypeSpec.anonymousClassBuilder("")
            .addSuperinterface(ParameterizedTypeName.get(FrontendClassNames.FRONTEND_CHILD_WRITER, model))
            .addMethod(create(serviceField, model))
            .addMethod(update(serviceField, model))
            .addMethod(MethodSpec.methodBuilder("delete")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .addParameter(ParameterSpec.builder(model, STORED_PARAM, Modifier.FINAL).build())
                .addCode(authorizeRow(STORED_PARAM))
                .addStatement("$N.deleteById($N.$N())", serviceField, STORED_PARAM, ID_GETTER)
                .build())
            .build();

        return MethodSpec.methodBuilder("replace")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(parentId, PARENT_ID, Modifier.FINAL).build())
            .addParameter(ParameterSpec
                .builder(ParameterizedTypeName.get(FrontendClassNames.LIST, FrontendClassNames.UI_CHILD_ROW),
                    ROWS_PARAM, Modifier.FINAL)
                .build())
            .addStatement(LOAD_PARENT, parentReference, PARENT, parentServiceField(), PARENT_ID)
            .addStatement("$T.require($N, $N)", FrontendClassNames.PARENT_WRITE_ACCESS, parentServiceField(), PARENT)
            .addCode(authorize(ChildrenEditorAuthorizerGenerator.AUTHORIZE_WRITE))
            .addStatement("$T.sync($S, stored($N.getId()), child -> $T.valueOf(child.$N()), $N, $L)",
                FrontendClassNames.FRONTEND_CHILDREN, editing.collection(), PARENT, String.class, ID_GETTER, ROWS_PARAM,
                writer)
            .build();
    }

    private CodeBlock authorize(final String method) {

        if (!ChildrenEditorAuthorizerGenerator.applies(childMeta)) {

            return CodeBlock.of("");
        }
        return CodeBlock.builder().addStatement("$N.$N()", AUTHORIZER, method).build();
    }

    // The save expression reads a child as #body: the model the service stores, which holds the same properties.
    private CodeBlock authorizeRow(final String child) {

        if (!ChildrenEditorAuthorizerGenerator.checksRows(childMeta)) {

            return CodeBlock.of("");
        }
        return CodeBlock.builder()
            .addStatement("$N.$N($N)", AUTHORIZER, ChildrenEditorAuthorizerGenerator.AUTHORIZE_ROW, child)
            .build();
    }

    private MethodSpec create(final String serviceField, final ClassName model) {

        return MethodSpec.methodBuilder("create")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(FrontendClassNames.UI_CHILD_ROW, ROW_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(TypeName.INT, INDEX, Modifier.FINAL).build())
            .addStatement("final $T created = $L", model, builder(CodeBlock.of("$T.builder()", model), true))
            .addCode(authorizeRow("created"))
            .addStatement("$N.save(created)", serviceField)
            .build();
    }

    private MethodSpec update(final String serviceField, final ClassName model) {

        return MethodSpec.methodBuilder("update")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(model, STORED_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(FrontendClassNames.UI_CHILD_ROW, ROW_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(TypeName.INT, INDEX, Modifier.FINAL).build())
            .addStatement("final $T edited = $L", model, builder(CodeBlock.of("$N.toBuilder()", STORED_PARAM), false))
            .beginControlFlow("if (differs($N, edited))", STORED_PARAM)
            .addCode(authorizeRow(STORED_PARAM))
            .addCode(authorizeRow("edited"))
            .addStatement("$N.updateById($N.$N(), edited)", serviceField, STORED_PARAM, ID_GETTER)
            .endControlFlow()
            .build();
    }

    // A new child also names its parent, and the stored one already does.
    private CodeBlock builder(final CodeBlock start, final boolean withParent) {

        final CodeBlock.Builder chain = CodeBlock.builder().add(start);

        for (final PropertyDescriptor property: inputs()) {

            chain.add(CHAIN, property.fieldName(), valueExpression(property));
        }
        chain.add(CHAIN, toParent.inverseReads().orderBy(), indexExpression());

        if (withParent) {

            chain.add("\n    .$N(parent)", toParent.inverseFieldName());
        }
        return chain.add("\n    .build()").build();
    }

    private CodeBlock valueExpression(final PropertyDescriptor property) {

        final String name = property.fieldName();
        final CodeBlock raw = CodeBlock.of("$N.text($S)", ROW_PARAM, name);
        final CodeBlock value;

        if (TypeName.get(String.class).equals(property.type())) {

            if (property.isNullable()) {

                value = CodeBlock.of("$T.value($S, $L, text -> text)", FrontendClassNames.FRONTEND_CHILDREN, name, raw);
            } else {

                value = CodeBlock.of("$T.requiredText($S, $L)", FrontendClassNames.FRONTEND_CHILDREN, name, raw);
            }
        } else {

            final CodeBlock parsed = CodeBlock.of("$T.value($S, $L, text -> $L)", FrontendClassNames.FRONTEND_CHILDREN,
                name, raw, FrontendCoercion.coerce(CodeBlock.of("text"), property.type(), property.isEnum()));

            if (property.isNullable()) {

                value = parsed;
            } else {

                value = CodeBlock.of("$T.required($S, $L)", FrontendClassNames.FRONTEND_CHILDREN, name, parsed);
            }
        }
        return value;
    }

    private CodeBlock indexExpression() {

        final String orderBy = toParent.inverseReads().orderBy();
        final TypeName type = childMeta.properties()
            .stream()
            .filter(property -> property.fieldName().equals(orderBy))
            .findFirst()
            .map(PropertyDescriptor::type)
            .orElseThrow(() -> new IllegalArgumentException("The child has no property " + orderBy + " to order by"));

        if (TypeName.LONG.equals(type.unbox())) {

            return CodeBlock.of("(long) index");
        }
        return CodeBlock.of(INDEX);
    }

    // Only a child that changed is written, so saving an untouched list stores nothing.
    private MethodSpec differs() {

        final ClassName model = DomainTypes.domainOf(childMeta);
        final List<CodeBlock> comparisons = new ArrayList<>();
        final List<PropertyDescriptor> compared = new ArrayList<>(inputs());
        final String orderBy = toParent.inverseReads().orderBy();

        childMeta.properties()
            .stream()
            .filter(property -> property.fieldName().equals(orderBy))
            .findFirst()
            .ifPresent(compared::add);

        for (final PropertyDescriptor property: compared) {

            final String accessor = DomainTypes.readAccessor(childMeta, model, property.fieldName(), property.type());

            comparisons.add(CodeBlock.of("!$T.equals(before.$N(), after.$N())", ClassName.get(JAVA_UTIL, "Objects"),
                accessor, accessor));
        }
        return MethodSpec.methodBuilder("differs")
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
            .returns(TypeName.BOOLEAN)
            .addParameter(ParameterSpec.builder(model, "before", Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(model, "after", Modifier.FINAL).build())
            .addStatement(RETURN, CodeBlock.join(comparisons, "\n    || "))
            .build();
    }
}
