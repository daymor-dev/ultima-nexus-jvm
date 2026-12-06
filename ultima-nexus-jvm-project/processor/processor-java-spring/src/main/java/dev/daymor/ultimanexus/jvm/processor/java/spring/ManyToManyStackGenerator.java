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
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Generates the hexagonal stack for a {@code @ManyToMany} link
 * relationship: an OutputPort implementing
 * {@code OutputPortLink}, a Service implementing
 * {@code ServiceLink}, an InputAdapter implementing
 * {@code InputAdapterLink}, and the read-side delegations for the
 * find-linked / count-by-owner / exists-by-owner methods.
 *
 * <p>
 * The chain mirrors the regular CRUD chain layer-for-layer:
 * Repository → OutputPort → Service → InputAdapter → Controller.
 * The link / unlink / existsLink vocabulary on Service /
 * InputAdapter comes entirely from default methods on the
 * {@code Linkable} chain — generated bodies are limited to
 * accessor methods plus the read-side delegations.
 * </p>
 *
 * <p>
 * The find-linked, count-by-owner, and exists-by-owner endpoints
 * all route through the target entity's filtered repository
 * ({@code TargetRepository.findAll(Specification, FindAllQuery)},
 * {@code count(Specification)}, {@code exists(Specification)})
 * using a single inline {@code linkedTo(ownerId)}
 * {@code org.springframework.data.jpa.domain.Specification}
 * that compiles to an {@code EXISTS} subquery against the
 * generated join entity. Cursor-mode pagination, fetch-graph
 * resolution ({@code ?expand=...}), and any
 * {@code defaultExpand} baseline declared on the target entity
 * are honoured uniformly with the regular paginated read chain
 * — no separate code path or pagination bridge is needed.
 * </p>
 *
 * {@snippet :
 *
 * var gen = new ManyToManyStackGenerator(metadata, rel, repoType, entityType, keyType, "proc");
 *
 * List<JavaFile> files = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
public final class ManyToManyStackGenerator {

    /** JavaPoet param name for the framework {@code FindAllQuery} carrier. */
    private static final String QUERY_PARAM = "query";

    /** JavaPoet field assignment statement. */
    private static final String ASSIGN = "this.$N = $N";

    /** The reactive link service's write-transaction field. */
    private static final String WRITE_TRANSACTION = "writeTransaction";

    /** A delegation passing the caller's scope, when the link narrows by it, ahead of the id. */
    private static final String SCOPED_DELEGATE = "return $N.$N($L$N)";

    /** JavaPoet method name for findLinked. */
    private static final String FIND_LINKED = "findLinked";

    /** JavaPoet method name for the count backing a linked page's total. */
    private static final String COUNT_LINKED = "countAllLinked";

    /** Code indent. */
    private static final String INDENT = "    ";

    /** JavaPoet single-token return statement. */
    private static final String RETURN_FIELD = "return $N";

    /** JavaPoet no-content adaptable factory. */
    private static final String NO_CONTENT_ADAPTER = "return $T.from(ignored -> $T.noContent().build())";

    /** JavaPoet adaptable building a composite key from path params. */
    private static final String KEY_FROM_PARAMS
        = "return $T.from(params -> new $T(params.ownerId(), params.targetId()))";

    /** Repository suffix used to derive the target entity repository class name. */
    private static final String REPOSITORY_SUFFIX = "Repository";

    /** Method-name prefix for the count-by-owner-id read-side delegation. */
    private static final String COUNT_BY_PREFIX = "countBy";

    /** Method-name prefix for the exists-by-owner-id read-side delegation. */
    private static final String EXISTS_BY_PREFIX = "existsBy";

    /** Suffix appended to the owner-name in the count/exists method names. */
    private static final String ID_SUFFIX = "Id";

    /** The owner entity metadata. */
    private final EntityMetadata metadata;

    /** The relationship descriptor. */
    private final RelationshipDescriptor rel;

    /** The join repository type. */
    private final ClassName repoType;

    /** The join entity type. */
    private final ClassName joinEntityType;

    /** The composite key type. */
    private final ClassName compositeKeyType;

    /** The processor name for {@code @Generated}. */
    private final String processorName;

    /** The class name prefix (e.g. {@code "CompanyTag"}). */
    private final String prefix;

    /** The target entity repository type (e.g. {@code TagRepository}). */
    private final ClassName targetRepoType;

    /** The backend emitting the link output port. */
    private final LinkOutputPortEmitter outputPortEmitter;

    /**
     * Creates a new ManyToMany stack generator.
     *
     * @param metadata          the owner entity metadata
     * @param rel               the relationship descriptor
     * @param repoType          the join repository type
     * @param joinEntityType    the join entity type
     * @param compositeKeyType  the composite key type
     * @param processorName     the processor name
     * @param outputPortEmitter the backend emitting the link output port
     */
    public ManyToManyStackGenerator(
        final EntityMetadata metadata, final RelationshipDescriptor rel, final ClassName repoType,
        final ClassName joinEntityType, final ClassName compositeKeyType, final String processorName,
        final LinkOutputPortEmitter outputPortEmitter) {

        this.outputPortEmitter = outputPortEmitter;

        this.metadata = metadata;
        this.rel = rel;
        this.repoType = repoType;
        this.joinEntityType = joinEntityType;
        this.compositeKeyType = compositeKeyType;
        this.processorName = processorName;
        this.prefix = metadata.entitySimpleName() + rel.targetSourceType().simpleName();
        this.targetRepoType = ClassName.get(rel.targetSourceType().packageName(),
            rel.targetSourceType().simpleName() + REPOSITORY_SUFFIX);
    }

    /**
     * Returns the generated InputAdapter class name.
     *
     * @return the input adapter class name
     */
    public ClassName inputAdapterClassName() {

        return ClassName.get(metadata.packageName(), prefix + "InputAdapter");
    }

    /**
     * Generates the OutputPort, Service, and InputAdapter files.
     *
     * @return the generated Java files
     */
    public List<JavaFile> generate() {

        final List<JavaFile> files = new ArrayList<>();
        final ClassName outputPort = outputPortClassName();
        final ClassName svc = serviceClassName();
        final ClassName adapter = inputAdapterClassName();

        files.add(outputPortEmitter.emit(linkContext(), outputPort));
        files.add(generateService(outputPort, svc));

        // The reactive controller calls the service's ports directly, exactly as the reactive CRUD
        // controllers do — there is no ResponseEntity-shaped Adaptable pipeline to sit between them.
        if (!reactive()) {

            files.add(generateInputAdapter(svc, adapter));
        }
        return files;
    }

    private ReactiveLinkTypes linkTypes() {

        return new ReactiveLinkTypes(reactive(), rel.targetAccess());
    }

    private boolean reactive() {

        return metadata.adapterPlan().hasReactiveRestInput();
    }

    /**
     * Returns the link surface the output-port emitter is handed.
     *
     * @return the link stack context.
     */
    private LinkStackContext linkContext() {

        return new LinkStackContext(metadata, rel, repoType, joinEntityType, compositeKeyType, targetRepoType,
            processorName);
    }

    private ClassName outputPortClassName() {

        return ClassName.get(metadata.packageName(), prefix + "OutputPort");
    }

    /**
     * Returns the generated link service class name.
     *
     * @return the link service class name
     */
    public ClassName serviceClassName() {

        return ClassName.get(metadata.packageName(), prefix + "Service");
    }

    private JavaFile generateService(final ClassName outputPort, final ClassName svc) {

        final String outputPortField = NamingConventions.decapitalize(outputPort.simpleName());
        final TypeName ownerEntity = metadata.entityTypeName();
        final TypeName targetEntity = rel.targetEntityType();

        final ClassName serviceLink = linkTypes().serviceLink();
        final ParameterizedTypeName serviceLinkInterface
            = ParameterizedTypeName.get(serviceLink, ownerEntity, targetEntity, joinEntityType, compositeKeyType);

        final TypeSpec.Builder builder = TypeSpec.classBuilder(svc.simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.SERVICE)
            .addAnnotation(generatedAnnotation())
            .addSuperinterface(serviceLinkInterface);

        addServiceFieldsAndCtor(builder, outputPort, outputPortField);
        addServiceLinkAccessors(builder, outputPortField);
        addServiceReadSideDelegations(builder, outputPortField);

        if (rel.inverseReads().declared() && !metadata.adapterPlan().hasJpaOutput()) {

            addServiceOwnerIdsDelegation(builder, outputPortField);
        }

        if (linkTypes().scopesTarget()) {

            builder.addMethod(MethodSpec.methodBuilder("getTargetName")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(String.class)
                .addStatement("return $S", rel.targetAccess().entityName())
                .build());
        }

        return buildFile(builder);
    }

    private void addServiceLinkAccessors(final TypeSpec.Builder builder, final String outputPortField) {

        final TypeName ownerEntity = metadata.entityTypeName();
        final TypeName targetEntity = rel.targetEntityType();

        final ClassName portType = linkTypes().outputPortLink();
        final ParameterizedTypeName outputPortLink
            = ParameterizedTypeName.get(portType, ownerEntity, targetEntity, joinEntityType, compositeKeyType);

        builder.addMethod(MethodSpec.methodBuilder(linkTypes().outputPortAccessor())
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(outputPortLink)
            .addStatement(RETURN_FIELD, outputPortField)
            .build());

        final ParameterizedTypeName joinFactory
            = ParameterizedTypeName.get(SpringClassNames.JOIN_FACTORY, ownerEntity, targetEntity, joinEntityType);

        builder.addMethod(MethodSpec.methodBuilder("getJoinFactory")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(joinFactory)
            .addStatement("return $T::new", joinEntityType)
            .build());
    }

    private void addServiceReadSideDelegations(final TypeSpec.Builder builder, final String outputPortField) {

        final String ownerField = NamingConventions.decapitalize(metadata.entitySimpleName());
        final String cap = NamingConventions.capitalize(ownerField);
        final String idParam = ownerField + "Id";

        if (rel.find()) {

            addServiceFindLinkedDelegation(builder, outputPortField, idParam);
            addServiceCountLinkedDelegation(builder, outputPortField, idParam);
        }
        final String delegate = "return $N.";
        final String args = "$L" + ID_SUFFIX + "($L$N)";
        final CodeBlock scope = linkTypes().scopeArgument();
        addCardinalityDelegations(builder, cap, idParam,
            CodeBlock.of(delegate + COUNT_BY_PREFIX + args, outputPortField, cap, scope, idParam),
            CodeBlock.of(delegate + EXISTS_BY_PREFIX + args, outputPortField, cap, scope, idParam));
    }

    // Only a store that cannot join correlates the inverse side through the owner ids; the JPA owner
    // walks the association in its own criteria instead, so it needs no such lookup.
    private void addServiceOwnerIdsDelegation(final TypeSpec.Builder builder, final String outputPortField) {

        final TypeName ids = ParameterizedTypeName.get(ClassName.get(List.class), metadata.boxedIdType());

        final MethodSpec.Builder method = MethodSpec.methodBuilder(LinkReadSideEmitter.OWNER_IDS_LINKED_TO)
            .addModifiers(Modifier.PUBLIC)
            .returns(linkTypes().publisherOrPlain(ids));
        linkTypes().addScopeParameter(method);
        builder.addMethod(method
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), LinkReadSideEmitter.TARGET_ID)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement(SCOPED_DELEGATE, outputPortField, LinkReadSideEmitter.OWNER_IDS_LINKED_TO,
                linkTypes().scopeArgument(), LinkReadSideEmitter.TARGET_ID)
            .build());
    }

    private void addCardinalityDelegations(
        final TypeSpec.Builder builder, final String cap, final String idParam, final CodeBlock countBody,
        final CodeBlock existsBody) {

        if (rel.count()) {

            builder.addMethod(scopedById(MethodSpec.methodBuilder(COUNT_BY_PREFIX + cap + ID_SUFFIX)
                .addModifiers(Modifier.PUBLIC)
                .returns(linkTypes().cardinality(ClassName.get(Long.class), TypeName.LONG)), idParam)
                .addStatement(countBody)
                .build());
        }

        if (rel.exists()) {

            builder.addMethod(scopedById(MethodSpec.methodBuilder(EXISTS_BY_PREFIX + cap + ID_SUFFIX)
                .addModifiers(Modifier.PUBLIC)
                .returns(linkTypes().cardinality(ClassName.get(Boolean.class), TypeName.BOOLEAN)), idParam)
                .addStatement(existsBody)
                .build());
        }
    }

    private JavaFile generateInputAdapter(final ClassName svc, final ClassName adapter) {

        final String svcField = NamingConventions.decapitalize(svc.simpleName());
        final ClassName re = SpringClassNames.RESPONSE_ENTITY;
        final ParameterizedTypeName responseWc
            = ParameterizedTypeName.get(re, WildcardTypeName.subtypeOf(Object.class));

        final TypeName ownerEntity = metadata.entityTypeName();
        final TypeName targetEntity = rel.targetEntityType();
        final TypeName boxedId = metadata.boxedIdType();

        final ParameterizedTypeName linkPathParams
            = ParameterizedTypeName.get(SpringClassNames.LINK_PATH_PARAMS, boxedId);

        final ParameterizedTypeName inputAdapterLinkInterface
            = ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_LINK, linkPathParams, ownerEntity, targetEntity,
                joinEntityType, compositeKeyType, responseWc);

        final TypeSpec.Builder builder = TypeSpec.classBuilder(adapter.simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(generatedAnnotation())
            .addSuperinterface(inputAdapterLinkInterface);

        addFieldAndCtor(builder, svc, svcField);
        addInputAdapterLinkAccessors(builder, svcField, ownerEntity, targetEntity, linkPathParams, responseWc);
        addAdapterReadSideMethods(builder, svcField, responseWc, re);

        return buildFile(builder);
    }

    private void addInputAdapterLinkAccessors(
        final TypeSpec.Builder builder, final String svcField, final TypeName ownerEntity, final TypeName targetEntity,
        final ParameterizedTypeName linkPathParams, final ParameterizedTypeName responseWc) {

        final ParameterizedTypeName inputPortLink = ParameterizedTypeName.get(SpringClassNames.INPUT_PORT_LINK,
            ownerEntity, targetEntity, joinEntityType, compositeKeyType);

        builder.addMethod(MethodSpec.methodBuilder("getInputPortLink")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(inputPortLink)
            .addStatement(RETURN_FIELD, svcField)
            .build());

        addLinkInputAdapter(builder, ownerEntity, targetEntity, linkPathParams, responseWc);
        addLinkOutputAdapter(builder, responseWc);
        addUnlinkInputAdapter(builder, linkPathParams, responseWc);
        addUnlinkOutputAdapter(builder, responseWc);
        addExistsLinkInputAdapter(builder, linkPathParams, responseWc);
        addExistsLinkOutputAdapter(builder, responseWc);
    }

    private void addLinkInputAdapter(
        final TypeSpec.Builder builder, final TypeName ownerEntity, final TypeName targetEntity,
        final ParameterizedTypeName linkPathParams, final ParameterizedTypeName responseWc) {

        final ParameterizedTypeName linkRequest
            = ParameterizedTypeName.get(SpringClassNames.LINK_REQUEST, ownerEntity, targetEntity, compositeKeyType);
        final ParameterizedTypeName adaptable
            = ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, linkPathParams, linkRequest, responseWc);

        builder.addMethod(MethodSpec.methodBuilder("linkInputAdapters")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(adaptable)
            .addStatement(
                "return $T.from(params -> new $T<>($T.builder().id(params.ownerId()).build(),"
                    + " $T.builder().id(params.targetId()).build(),"
                    + " new $T(params.ownerId(), params.targetId())))",
                SpringClassNames.ADAPTABLE, SpringClassNames.LINK_REQUEST, ownerEntity, targetEntity, compositeKeyType)
            .build());
    }

    private void addLinkOutputAdapter(final TypeSpec.Builder builder, final ParameterizedTypeName responseWc) {

        final ParameterizedTypeName voidAdaptable
            = ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, ClassName.get(Void.class), responseWc, responseWc);

        builder.addMethod(MethodSpec.methodBuilder("linkOutputAdapters")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(voidAdaptable)
            .addStatement(NO_CONTENT_ADAPTER, SpringClassNames.ADAPTABLE, SpringClassNames.RESPONSE_ENTITY)
            .build());
    }

    private void addUnlinkInputAdapter(
        final TypeSpec.Builder builder, final ParameterizedTypeName linkPathParams,
        final ParameterizedTypeName responseWc) {

        final ParameterizedTypeName adaptable
            = ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, linkPathParams, compositeKeyType, responseWc);

        builder.addMethod(MethodSpec.methodBuilder("unlinkInputAdapters")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(adaptable)
            .addStatement(KEY_FROM_PARAMS, SpringClassNames.ADAPTABLE, compositeKeyType)
            .build());
    }

    private void addUnlinkOutputAdapter(final TypeSpec.Builder builder, final ParameterizedTypeName responseWc) {

        final ParameterizedTypeName voidAdaptable
            = ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, ClassName.get(Void.class), responseWc, responseWc);

        builder.addMethod(MethodSpec.methodBuilder("unlinkOutputAdapters")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(voidAdaptable)
            .addStatement(NO_CONTENT_ADAPTER, SpringClassNames.ADAPTABLE, SpringClassNames.RESPONSE_ENTITY)
            .build());
    }

    private void addExistsLinkInputAdapter(
        final TypeSpec.Builder builder, final ParameterizedTypeName linkPathParams,
        final ParameterizedTypeName responseWc) {

        final ParameterizedTypeName adaptable
            = ParameterizedTypeName.get(SpringClassNames.ADAPTABLE, linkPathParams, compositeKeyType, responseWc);

        builder.addMethod(MethodSpec.methodBuilder("existsLinkInputAdapters")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(adaptable)
            .addStatement(KEY_FROM_PARAMS, SpringClassNames.ADAPTABLE, compositeKeyType)
            .build());
    }

    private void addExistsLinkOutputAdapter(final TypeSpec.Builder builder, final ParameterizedTypeName responseWc) {

        final ParameterizedTypeName boolAdaptable = ParameterizedTypeName.get(SpringClassNames.ADAPTABLE,
            ClassName.get(Boolean.class), responseWc, responseWc);

        builder.addMethod(MethodSpec.methodBuilder("existsLinkOutputAdapters")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(boolAdaptable)
            .addStatement("return $T.from(present -> present ? $T.ok().build() : $T.notFound().build())",
                SpringClassNames.ADAPTABLE, SpringClassNames.RESPONSE_ENTITY, SpringClassNames.RESPONSE_ENTITY)
            .build());
    }

    private void addAdapterReadSideMethods(
        final TypeSpec.Builder builder, final String svcField, final ParameterizedTypeName responseWc,
        final ClassName re) {

        final String ownerField = NamingConventions.decapitalize(metadata.entitySimpleName());
        final String cap = NamingConventions.capitalize(ownerField);
        final String idParam = ownerField + "Id";

        if (rel.find()) {

            addFindLinkedResponseAdapter(builder, svcField, idParam, responseWc, re);
        }

        if (rel.count()) {

            builder.addMethod(MethodSpec.methodBuilder("countLinked")
                .addModifiers(Modifier.PUBLIC)
                .returns(responseWc)
                .addParameter(
                    ParameterSpec.builder(metadata.boxedIdType(), idParam).addModifiers(Modifier.FINAL).build())
                .addStatement("return $T.ok($N.countBy$LId($N))", re, svcField, cap, idParam)
                .build());
        }

        if (rel.exists()) {

            builder.addMethod(MethodSpec.methodBuilder("existsLinked")
                .addModifiers(Modifier.PUBLIC)
                .returns(responseWc)
                .addParameter(
                    ParameterSpec.builder(metadata.boxedIdType(), idParam).addModifiers(Modifier.FINAL).build())
                .beginControlFlow("if ($N.existsBy$LId($N))", svcField, cap, idParam)
                .addStatement("return $T.ok().build()", re)
                .endControlFlow()
                .addStatement("return $T.notFound().build()", re)
                .build());
        }
    }

    private
        void addServiceFieldsAndCtor(final TypeSpec.Builder builder, final ClassName outputPort, final String field) {

        final GuardWiring guards = linkTypes().guards(compositeKeyType);
        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(outputPort, field).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN, field, field);

        builder.addField(FieldSpec.builder(outputPort, field, Modifier.PRIVATE, Modifier.FINAL).build());

        if (linkTypes().opensWriteTransaction()) {

            builder.addField(
                FieldSpec
                    .builder(ReactorClassNames.REACTIVE_WRITE_TRANSACTION, WRITE_TRANSACTION, Modifier.PRIVATE,
                        Modifier.FINAL)
                    .build());
            constructor
                .addParameter(ParameterSpec.builder(ReactorClassNames.REACTIVE_WRITE_TRANSACTION, WRITE_TRANSACTION)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addStatement(ASSIGN, WRITE_TRANSACTION, WRITE_TRANSACTION);
            builder.addMethod(MethodSpec.methodBuilder("getWriteTransaction")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ReactorClassNames.REACTIVE_WRITE_TRANSACTION)
                .addStatement(RETURN_FIELD, WRITE_TRANSACTION)
                .build());
        }
        guards.addConstructorParameter(constructor);
        builder.addMethod(constructor.build());
        guards.addMembers(builder);
    }

    private void addFieldAndCtor(final TypeSpec.Builder builder, final ClassName type, final String field) {

        builder.addField(FieldSpec.builder(type, field, Modifier.PRIVATE, Modifier.FINAL).build());
        builder.addMethod(MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(type, field).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN, field, field)
            .build());
    }

    private
        void addServiceFindLinkedDelegation(final TypeSpec.Builder builder, final String field, final String idParam) {

        // The reactive stack carries the generated entity end to end, so the related side speaks the
        // entity's vocabulary too — the blocking stacks map to the domain model at this boundary.
        final TypeName targetModel = linkTypes().related(rel.targetEntityType(), rel.targetModelType());
        final ParameterizedTypeName frameworkPage
            = ParameterizedTypeName.get(SpringClassNames.FRAMEWORK_PAGE, targetModel);
        final ParameterizedTypeName findAllQuery
            = ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, targetModel);

        builder.addMethod(scopedById(MethodSpec.methodBuilder(FIND_LINKED)
            .addModifiers(Modifier.PUBLIC)
            .returns(linkTypes().collection(targetModel, frameworkPage)), idParam)
            .addParameter(ParameterSpec.builder(findAllQuery, QUERY_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $N.$N($L$N, $N)", field, FIND_LINKED, linkTypes().scopeArgument(), idParam,
                QUERY_PARAM)
            .build());
    }

    /**
     * Delegates the count backing a linked page's reported total.
     *
     * <p>
     * Only on the reactive stack: the blocking backends assemble the page
     * themselves and already put the real total in it, while the reactive one
     * streams rows and has the controller build the envelope — which needs a
     * count of the whole linked set, not of the slice returned.
     * </p>
     *
     * @param builder the service class builder.
     * @param field   the output-port field name.
     * @param idParam the owner-id parameter name.
     */
    private
        void addServiceCountLinkedDelegation(final TypeSpec.Builder builder, final String field, final String idParam) {

        if (!reactive()) {

            return;
        }

        builder.addMethod(scopedById(MethodSpec.methodBuilder(COUNT_LINKED)
            .addModifiers(Modifier.PUBLIC)
            .returns(linkTypes().cardinality(ClassName.get(Long.class), TypeName.LONG)), idParam)
            .addStatement(SCOPED_DELEGATE, field, COUNT_LINKED, linkTypes().scopeArgument(), idParam)
            .build());
    }

    private void addFindLinkedResponseAdapter(
        final TypeSpec.Builder builder, final String field, final String idParam,
        final ParameterizedTypeName responseWc, final ClassName re) {

        final ParameterizedTypeName findAllQuery
            = ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, rel.targetModelType());

        builder.addMethod(MethodSpec.methodBuilder(FIND_LINKED)
            .addModifiers(Modifier.PUBLIC)
            .returns(responseWc)
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), idParam).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(findAllQuery, QUERY_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $T.ok($N.$N($N, $N))", re, field, FIND_LINKED, idParam, QUERY_PARAM)
            .build());
    }

    // The scope, when the link narrows by one, then the owner id: every link read takes them in that order.
    private MethodSpec.Builder scopedById(final MethodSpec.Builder method, final String idParam) {

        linkTypes().addScopeParameter(method);
        return method
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), idParam).addModifiers(Modifier.FINAL).build());
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build();
    }

    private JavaFile buildFile(final TypeSpec.Builder builder) {

        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent(INDENT)
            .skipJavaLangImports(true)
            .build();
    }
}
