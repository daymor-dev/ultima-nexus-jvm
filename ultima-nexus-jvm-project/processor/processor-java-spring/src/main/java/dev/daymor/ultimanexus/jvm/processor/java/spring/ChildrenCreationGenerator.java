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

import java.util.ArrayList;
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
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.ChildrenCreation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.VersioningEmitter;

/**
 * Generates the use case and the controller that store a parent together with
 * its children, and renders the two records that carry them.
 *
 * <p>
 * The child's stack writes these when the parent's collection declares
 * {@code CREATE_WITH_CHILDREN}. The use case is one transaction: it stores the
 * parent through the parent's service, then each child through the child's
 * service with the parent just stored as its parent, so a child refused for any
 * reason - an ownership scope, a write guard, a constraint of the store - undoes
 * the parent and every child before it. The controller binds the request,
 * validates the parent and every child in it, and answers the parent and the
 * children as stored.
 * </p>
 *
 * <p>
 * Each child goes through the same use case a single create does, so
 * {@code @OwnedThrough}, {@code @OwnedBy} and every write guard apply to it
 * exactly as they do there.
 * </p>
 *
 * <p>
 * The endpoint is served under the parent's path, so the security filter chain
 * applies the parent's role matrix to it. The child's write roles are not part of
 * that path rule, so a secured child puts them on the endpoint as
 * {@code @PreAuthorize}: the caller needs the write roles of both. A child that
 * declares {@code @PreAuth(save = ...)} has that expression checked for every
 * child of the request, bound to the child's request as {@code #body}, before
 * the transaction opens.
 * </p>
 *
 * {@snippet :
 *
 * var generator = new ChildrenCreationGenerator(childMeta, toParent, "proc.Name", parentModelType);
 *
 * JavaFile useCase = generator.service();
 *
 * JavaFile controller = generator.controller();
 *
 * String request = generator.records().requestSource();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ChildrenCreationGenerator {

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Field assignment pattern. */
    private static final String ASSIGN = "this.$N = $N";

    /** The mapper method rebuilding a domain object from a request. */
    private static final String TO_DOMAIN = "toDomain";

    /** The package of the use case's result. */
    private static final String SERVICE_WRITABLE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable";

    /** The use case's result: the parent and its children as stored. */
    private static final ClassName CREATED_WITH_CHILDREN = ClassName.get(SERVICE_WRITABLE, "CreatedWithChildren");

    /** {@code java.util.List}. */
    private static final ClassName LIST = ClassName.get(List.class);

    /** {@code java.util.ArrayList}. */
    private static final ClassName ARRAY_LIST = ClassName.get(ArrayList.class);

    /** {@code java.net.URI}. */
    private static final ClassName URI = ClassName.get("java.net", "URI");

    /** The parent mapper's field. */
    private static final String PARENT_MAPPER = "parentMapper";

    /** The child mapper's field. */
    private static final String CHILD_MAPPER = "childMapper";

    /** The request parameter of the mapping helpers. */
    private static final String REQUEST = "request";

    /** The catch clause of the mapping helpers. */
    private static final String CATCH = "catch (final $T ex)";

    /** The rethrow of the mapping helpers. */
    private static final String RETHROW = "throw new $T(ex.getMessage(), ex)";

    /** The use case's method. */
    private static final String CREATE = "create";

    /** The suffix of a generated service. */
    private static final String SERVICE_SUFFIX = "Service";

    /** The body parameter's name. */
    private static final String BODY = "body";

    /** The created statement's variable. */
    private static final String CREATED = "created";

    /** The child entity metadata. */
    private final EntityMetadata childMeta;

    /** The child's to-one relationship to the parent. */
    private final RelationshipDescriptor toParent;

    /** What the parent declared. */
    private final ChildrenCreation creation;

    /** The processor name for {@code @Generated}. */
    private final String processorName;

    /** The type the child's domain holds its parent as. */
    private final TypeName parentReference;

    /**
     * Creates a generator.
     *
     * @param childMeta       the child entity metadata
     * @param toParent        the child's to-one relationship to the parent, whose
     *                        parent declared {@code CREATE_WITH_CHILDREN}
     * @param processorName   the processor name for {@code @Generated}
     * @param parentReference the type the child's domain holds its parent as
     */
    public ChildrenCreationGenerator(
        final EntityMetadata childMeta, final RelationshipDescriptor toParent, final String processorName,
        final TypeName parentReference) {

        this.childMeta = childMeta;
        this.toParent = toParent;
        this.creation = requireCreation(toParent);
        this.processorName = processorName;
        this.parentReference = parentReference;
    }

    private static ChildrenCreation requireCreation(final RelationshipDescriptor toParent) {

        final ChildrenCreation declared = toParent.inverseReads().creation();

        if (declared == null) {

            throw new IllegalArgumentException("The parent declared no CREATE_WITH_CHILDREN for " + toParent);
        }
        return declared;
    }

    /**
     * Returns the type of the use case storing the parent with its children.
     *
     * @param  childMeta the child entity metadata.
     * @param  creation  what the parent declared.
     * @return           the use case type.
     */
    public static ClassName serviceType(final EntityMetadata childMeta, final ChildrenCreation creation) {

        return ClassName.get(childMeta.packageName(), creation.baseName() + SERVICE_SUFFIX);
    }

    /**
     * Returns the type of the controller serving the request.
     *
     * @param  childMeta the child entity metadata.
     * @param  creation  what the parent declared.
     * @return           the controller type.
     */
    public static ClassName controllerType(final EntityMetadata childMeta, final ChildrenCreation creation) {

        return ClassName.get(childMeta.packageName(), creation.baseName() + "Controller");
    }

    /**
     * Returns the renderer of the request and response records.
     *
     * @return the records renderer.
     */
    public ChildrenCreationRecords records() {

        return new ChildrenCreationRecords(childMeta, creation, processorName);
    }

    /**
     * Generates the use case storing the parent with its children in one
     * transaction.
     *
     * @return the generated file.
     */
    public JavaFile service() {

        final ClassName serviceType = serviceType(childMeta, creation);
        final ClassName parentService = creation.parentService();
        final ClassName childService
            = ClassName.get(childMeta.entityTypeName().packageName(), childMeta.entitySimpleName() + SERVICE_SUFFIX);
        final ClassName parentModel = parentModel();
        final ClassName childModel = childModel();
        final TypeSpec.Builder builder = TypeSpec.classBuilder(serviceType.simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.SERVICE)
            .addAnnotation(AnnotationSpec.builder(ActionClassNames.TRANSACTIONAL).build())
            .addAnnotation(generated());
        final String parentField = NamingConventions.decapitalize(parentService.simpleName());
        final String childField = NamingConventions.decapitalize(childService.simpleName());
        builder.addField(FieldSpec.builder(parentService, parentField, Modifier.PRIVATE, Modifier.FINAL).build());
        builder.addField(FieldSpec.builder(childService, childField, Modifier.PRIVATE, Modifier.FINAL).build());
        builder.addMethod(MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(parentService, parentField, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(childService, childField, Modifier.FINAL).build())
            .addStatement(ASSIGN, parentField, parentField)
            .addStatement(ASSIGN, childField, childField)
            .build());
        builder.addMethod(MethodSpec.methodBuilder(CREATE)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(CREATED_WITH_CHILDREN, parentModel, childModel))
            .addParameter(ParameterSpec.builder(parentModel, "parent", Modifier.FINAL).build())
            .addParameter(
                ParameterSpec.builder(ParameterizedTypeName.get(LIST, childModel), "children", Modifier.FINAL).build())
            .addStatement("final $T stored = $N.save(parent)", parentModel, parentField)
            .addStatement("final $T parentRef = $T.builder().id(stored.getId()).build()", parentReference,
                parentReference)
            .addStatement("final $T<$T> storedChildren = new $T<>(children.size())", LIST, childModel, ARRAY_LIST)
            .addCode(new OrderedChildrenSave(childMeta, toParent).statements(childModel, childField))
            .addStatement("return new $T<>(stored, storedChildren)", CREATED_WITH_CHILDREN)
            .build());
        authorization().saveExpression()
            .ifPresent(expression -> builder.addMethod(authorization().authorizeChild(expression)));
        return file(childMeta.packageName(), builder.build());
    }

    /**
     * Generates the controller binding and validating the request.
     *
     * @return the generated file.
     */
    public JavaFile controller() {

        final ClassName controllerType = controllerType(childMeta, creation);
        final ClassName serviceType = serviceType(childMeta, creation);
        final ClassName requestType = ChildrenCreationRecords.requestType(childMeta, creation);
        final ClassName responseType = ChildrenCreationRecords.responseType(childMeta, creation);
        final TypeSpec.Builder builder = TypeSpec.classBuilder(controllerType.simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.REST_CONTROLLER)
            .addAnnotation(VersioningEmitter.controllerMapping(toParent.targetRestPath(), childMeta.apiMeta()))
            .addAnnotation(generated());
        final ClassName parentMapper = creation.parentTypology().dtoMapperType();
        final ClassName childMapper = childMeta.naming().dtoTypology().dtoMapperType();
        final String serviceField = NamingConventions.decapitalize(serviceType.simpleName());
        builder.addField(FieldSpec.builder(serviceType, serviceField, Modifier.PRIVATE, Modifier.FINAL).build());
        builder.addField(FieldSpec.builder(parentMapper, PARENT_MAPPER, Modifier.PRIVATE, Modifier.FINAL).build());
        builder.addField(FieldSpec.builder(childMapper, CHILD_MAPPER, Modifier.PRIVATE, Modifier.FINAL).build());
        builder.addMethod(MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(serviceType, serviceField, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(parentMapper, PARENT_MAPPER, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(childMapper, CHILD_MAPPER, Modifier.FINAL).build())
            .addStatement(ASSIGN, serviceField, serviceField)
            .addStatement(ASSIGN, PARENT_MAPPER, PARENT_MAPPER)
            .addStatement(ASSIGN, CHILD_MAPPER, CHILD_MAPPER)
            .build());
        builder.addMethod(createMethod(requestType, responseType, serviceField));
        builder.addMethod(parentOf());
        builder.addMethod(childOf());
        return file(childMeta.packageName(), builder.build());
    }

    private
        MethodSpec createMethod(final ClassName requestType, final ClassName responseType, final String serviceField) {

        final String responseMethod = creation.parentTypology().responseMapperMethod();
        final String childResponseMethod = childMeta.naming().dtoTypology().responseMapperMethod();
        final ClassName postMapping = SpringClassNames.POST_MAPPING;
        final List<String> consumes = VersioningEmitter.consumesFor(childMeta.apiMeta());
        final AnnotationSpec mapping = postMapping(postMapping, consumes);

        final MethodSpec.Builder method = MethodSpec.methodBuilder(CREATE).addModifiers(Modifier.PUBLIC);
        authorization().writeRoles().ifPresent(method::addAnnotation);
        method.addAnnotation(mapping)
            .returns(
                ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, WildcardTypeName.subtypeOf(Object.class)))
            .addParameter(RequestBodyValidation.createRequestBodyParameter(childMeta, requestType, BODY));

        if (authorization().saveExpression().isPresent()) {

            method.addStatement("$N.$N().forEach($N::$N)", BODY, creation.collection(), serviceField,
                ChildAuthorization.AUTHORIZE_CHILD);
        }
        return method.addStatement("final $T parent = parentOf($N.$N())", parentModel(), BODY, creation.parentField())
            .addStatement("final $T<$T> children = $N.$N().stream().map(this::childOf).toList()", LIST, childModel(),
                BODY, creation.collection())
            .addStatement("final $T<$T, $T> $N = $N.create(parent, children)", CREATED_WITH_CHILDREN, parentModel(),
                childModel(), CREATED, serviceField)
            .addStatement(
                "final $T response = new $T(parentMapper.$N($N.parent()), $N.children().stream()"
                    + ".map(childMapper::$N).toList())",
                responseType, responseType, responseMethod, CREATED, CREATED, childResponseMethod)
            .addStatement(
                "final $T location = $T.fromController($T.class).path($S).buildAndExpand($N.parent()"
                    + ".getId()).toUri()",
                URI, SpringClassNames.MVC_URI_COMPONENTS_BUILDER, creation.parentController(), "/{id}", CREATED)
            .addStatement("return $T.created(location).body(response)", SpringClassNames.RESPONSE_ENTITY)
            .build();
    }

    private ChildAuthorization authorization() {

        return new ChildAuthorization(childMeta);
    }

    private AnnotationSpec postMapping(final ClassName postMapping, final List<String> consumes) {

        final AnnotationSpec override
            = VersioningEmitter.methodMapping(postMapping, consumes, List.of("/" + creation.pathSegment()));

        if (override != null) {

            return override;
        }
        return AnnotationSpec.builder(postMapping).addMember(VALUE, "$S", "/" + creation.pathSegment()).build();
    }

    private MethodSpec parentOf() {

        return MethodSpec.methodBuilder("parentOf")
            .addModifiers(Modifier.PRIVATE)
            .returns(parentModel())
            .addParameter(ParameterSpec
                .builder(creation.parentTypology().requestTypeOr(creation.parentSource()), REQUEST, Modifier.FINAL)
                .build())
            .beginControlFlow("try")
            .addStatement("return parentMapper.$N(request)", TO_DOMAIN)
            .nextControlFlow(CATCH, IllegalArgumentException.class)
            .addStatement(RETHROW, SpringClassNames.DOMAIN_INVARIANT_EXCEPTION)
            .endControlFlow()
            .build();
    }

    // A child in the request belongs to the parent being created, so a body naming a parent is a mistake
    // that would otherwise be silently overwritten: it is refused rather than reassigned.
    private MethodSpec childOf() {

        return MethodSpec.methodBuilder("childOf")
            .addModifiers(Modifier.PRIVATE)
            .returns(childModel())
            .addParameter(ParameterSpec.builder(childMeta.bodyTypes().request(), REQUEST, Modifier.FINAL).build())
            .beginControlFlow("if (request.$N() != null)", toParent.inverseFieldName())
            .addStatement("throw new $T($S)", SpringClassNames.DOMAIN_INVARIANT_EXCEPTION,
                "A "
                    + creation.collection()
                    + " item belongs to the "
                    + creation.parentField()
                    + " being created and must not name a "
                    + toParent.inverseFieldName())
            .endControlFlow()
            .beginControlFlow("try")
            .addStatement("return childMapper.$N(request)", TO_DOMAIN)
            .nextControlFlow(CATCH, IllegalArgumentException.class)
            .addStatement(RETHROW, SpringClassNames.DOMAIN_INVARIANT_EXCEPTION)
            .endControlFlow()
            .build();
    }

    private AnnotationSpec generated() {

        return AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE, "$S", processorName).build();
    }

    private static JavaFile file(final String packageName, final TypeSpec type) {

        return JavaFile.builder(packageName, type).indent("    ").skipJavaLangImports(true).build();
    }

    private ClassName parentModel() {

        return creation.parentTypology().domainTypeOr(creation.parentSource());
    }

    private ClassName childModel() {

        return DomainTypes.domainOf(childMeta);
    }
}
