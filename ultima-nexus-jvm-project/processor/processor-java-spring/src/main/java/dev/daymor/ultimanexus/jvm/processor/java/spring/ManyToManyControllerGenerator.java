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
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.VersioningEmitter;

/**
 * Generates a Spring {@code @RestController} for the
 * {@code @ManyToMany} link / unlink / find-linked endpoints.
 *
 * <p>
 * The generated controller {@code implements MvcControllerLink}
 * for the per-target-id {@code PUT/DELETE/HEAD} endpoints
 * (link / unlink / existsLink) and adds method-level
 * {@code @GetMapping} endpoints for the read-side family
 * (find-linked, count-by-owner, exists-by-owner) when the
 * corresponding codegen flags are set on the
 * {@code @Relationship} annotation.
 * </p>
 *
 * <p>
 * Generated endpoints (for {@code Company.tags}):
 * </p>
 * <ul>
 * <li>{@code PUT /companies/{id}/tags/{targetId}} — link
 * (idempotent)</li>
 * <li>{@code DELETE /companies/{id}/tags/{targetId}} —
 * unlink</li>
 * <li>{@code HEAD /companies/{id}/tags/{targetId}} —
 * existsLink (per-pair existence check)</li>
 * <li>{@code GET /companies/{id}/tags} — find linked
 * (paginated; supports {@code ?page=}, {@code ?size=},
 * {@code ?sort=}, cursor-mode {@code ?cursor=true} /
 * {@code ?after=} / {@code ?before=}, and
 * {@code ?expand=...} fetch-graph hints — same query
 * surface as the regular paginated read endpoint)</li>
 * <li>{@code GET /companies/{id}/tags/count} — count linked
 * (when {@code count = true})</li>
 * <li>{@code HEAD /companies/{id}/tags} — has-any-linked
 * (when {@code exists = true})</li>
 * </ul>
 *
 * {@snippet :
 *
 * var gen = new ManyToManyControllerGenerator(ownerMeta, rel, inputAdapterType, joinEntityType, compositeKeyType,
 *     "proc.Name");
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ManyToManyControllerGenerator {

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Field assignment pattern. */
    private static final String ASSIGN = "this.$N = $N";

    /** The concrete page envelope the linked collection is returned in. */
    private static final ClassName OFFSET_PAGE
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.pagination", "OffsetPage");

    /** The linked-count endpoint's path segment. */
    private static final String COUNT_PATH = "/count";

    /** The generated service class-name suffix. */
    private static final String SERVICE_SUFFIX = "Service";

    /** JavaPoet statement returning a field. */
    private static final String RETURN_FIELD = "return $N";

    /** JavaPoet statement building an entity reference from an id. */
    private static final String REFERENCE_FROM_ID = "return id -> $T.builder().id(id).build()";

    /** The linked-collection endpoint's method name. */
    private static final String FIND_LINKED = "findLinked";

    /** The linked-count endpoint's method name. */
    private static final String COUNT = "count";

    /** The {@code java.util.function} package the two factory types come from. */
    private static final String FUNCTION_PACKAGE = "java.util.function";

    /** {@code Function}, the owner and target factories' type. */
    private static final ClassName FUNCTION = ClassName.get(FUNCTION_PACKAGE, "Function");

    /** {@code BiFunction}, the composite-key factory's type. */
    private static final ClassName BI_FUNCTION = ClassName.get(FUNCTION_PACKAGE, "BiFunction");

    /** {@code @PathVariable}. */
    private static final ClassName PATH_VARIABLE
        = ClassName.get(SpringClassNames.Packages.SPRING_WEB_BIND, "PathVariable");

    /** {@code @GetMapping}. */
    private static final ClassName GET_MAPPING = ClassName.get(SpringClassNames.Packages.SPRING_WEB_BIND, "GetMapping");

    /** Find-all query parameter name. */
    private static final String QUERY_PARAM = "query";

    /** The owner entity metadata. */
    private final EntityMetadata ownerMeta;

    /** The relationship descriptor. */
    private final RelationshipDescriptor rel;

    /** The input adapter type. */
    private final ClassName inputAdapterType;

    /** The join entity type. */
    private final ClassName joinEntityType;

    /** The composite key type. */
    private final ClassName compositeKeyType;

    /** The processor name for {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a new ManyToMany controller generator.
     *
     * @param ownerMeta        the owner entity metadata
     * @param rel              the relationship descriptor
     * @param inputAdapterType the input adapter type
     * @param joinEntityType   the join entity type
     * @param compositeKeyType the composite key type
     * @param processorName    the processor name for
     *                         {@code @Generated}
     */
    public ManyToManyControllerGenerator(
        final EntityMetadata ownerMeta, final RelationshipDescriptor rel, final ClassName inputAdapterType,
        final ClassName joinEntityType, final ClassName compositeKeyType, final String processorName) {

        this.ownerMeta = ownerMeta;
        this.rel = rel;
        this.inputAdapterType = inputAdapterType;
        this.joinEntityType = joinEntityType;
        this.compositeKeyType = compositeKeyType;
        this.processorName = processorName;
    }

    /**
     * Generates the ManyToMany controller as a {@link JavaFile}.
     *
     * {@snippet :
     * JavaFile file = gen.generate();
     * file.writeTo(filer);
     * }
     *
     * @return the generated Java file
     */
    public JavaFile generate() {

        final String ownerSimple = ownerMeta.entitySimpleName();
        final String targetSimple = rel.targetSourceType().simpleName();
        final String className = ownerSimple + targetSimple + "LinkController";

        final String adapterField = NamingConventions.decapitalize(ownerSimple + targetSimple) + "InputAdapter";
        final String basePath = ownerMeta.restPath() + "/{id}" + rel.targetRestPath();

        final ParameterizedTypeName responseWc
            = ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, WildcardTypeName.subtypeOf(Object.class));

        final TypeName ownerEntity = ownerMeta.entityTypeName();
        final TypeName targetEntity = rel.targetEntityType();
        final TypeName boxedId = ownerMeta.boxedIdType();

        final ParameterizedTypeName controllerLinkInterface = ParameterizedTypeName.get(controllerLinkType(), boxedId,
            ownerEntity, targetEntity, joinEntityType, compositeKeyType);

        final TypeSpec.Builder builder = TypeSpec.classBuilder(className)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.REST_CONTROLLER)
            .addAnnotation(VersioningEmitter.controllerMapping(basePath, ownerMeta.apiMeta()))
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE, "$S", processorName).build())
            .addSuperinterface(controllerLinkInterface);

        if (reactive()) {

            addReactiveCollaborator(builder, ownerEntity, targetEntity, boxedId);
            addReactiveReadSideEndpoints(builder, targetEntity, boxedId);
        } else {

            addFieldAndConstructor(builder, adapterField);
            addInputAdapterAccessor(builder, adapterField, ownerEntity, targetEntity, boxedId, responseWc);
            addReadSideEndpoints(builder, adapterField, responseWc);
        }

        return JavaFile.builder(ownerMeta.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private ClassName controllerLinkType() {

        if (reactive()) {

            return ReactiveLinkClassNames.REACTIVE_CONTROLLER_LINK;
        }
        return SpringClassNames.MVC_CONTROLLER_LINK;
    }

    private boolean reactive() {

        return ownerMeta.adapterPlan().hasReactiveRestInput();
    }

    /**
     * Wires the reactive controller to the link service and tells it how to
     * turn the two path identifiers into the owner, target and key.
     *
     * <p>
     * The reactive stack has no {@code ResponseEntity}-shaped adapter
     * pipeline between controller and service, so the controller holds the
     * service directly — as the reactive CRUD controllers do — and supplies
     * the three factories the base interface needs, which are the only part
     * of the join's shape it cannot know.
     * </p>
     *
     * @param builder      the controller class builder.
     * @param ownerEntity  the owning entity type.
     * @param targetEntity the related entity type.
     * @param boxedId      the owner's boxed identifier type.
     */
    private void addReactiveCollaborator(
        final TypeSpec.Builder builder, final TypeName ownerEntity, final TypeName targetEntity,
        final TypeName boxedId) {

        final ClassName serviceType = ClassName.get(ownerMeta.packageName(),
            ownerMeta.entitySimpleName() + rel.targetSourceType().simpleName() + SERVICE_SUFFIX);
        final String serviceField = NamingConventions.decapitalize(serviceType.simpleName());

        builder.addField(FieldSpec.builder(serviceType, serviceField, Modifier.PRIVATE, Modifier.FINAL).build());
        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(serviceType, serviceField).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN, serviceField, serviceField);

        targetScope().addTo(builder, constructor);
        builder.addMethod(constructor.build());

        builder.addMethod(MethodSpec.methodBuilder("getReactiveInputPortLink")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ReactiveLinkClassNames.REACTIVE_INPUT_PORT_LINK, ownerEntity,
                targetEntity, joinEntityType, compositeKeyType))
            .addStatement(RETURN_FIELD, serviceField)
            .build());

        builder.addMethod(factoryMethod("ownerOf", ParameterizedTypeName.get(FUNCTION, boxedId, ownerEntity),
            CodeBlock.of(REFERENCE_FROM_ID, ownerEntity)));
        builder.addMethod(factoryMethod("targetOf", ParameterizedTypeName.get(FUNCTION, boxedId, targetEntity),
            CodeBlock.of(REFERENCE_FROM_ID, targetEntity)));
        builder.addMethod(
            factoryMethod("keyOf", ParameterizedTypeName.get(BI_FUNCTION, boxedId, boxedId, compositeKeyType),
                CodeBlock.of("return $T::new", compositeKeyType)));
    }

    /**
     * Adds the read endpoints a reactive link controller serves, streaming
     * the linked targets rather than materialising a page envelope.
     *
     * @param builder      the controller class builder.
     * @param targetEntity the related entity type.
     * @param boxedId      the owner's boxed identifier type.
     */
    private void addReactiveReadSideEndpoints(
        final TypeSpec.Builder builder, final TypeName targetEntity, final TypeName boxedId) {

        final LinkTargetScope scope = targetScope();

        final String serviceField = NamingConventions
            .decapitalize(ownerMeta.entitySimpleName() + rel.targetSourceType().simpleName() + SERVICE_SUFFIX);
        final String cap = NamingConventions.capitalize(NamingConventions.decapitalize(ownerMeta.entitySimpleName()));

        if (rel.find()) {

            // The envelope is assembled here rather than streamed bare, so the linked collection has
            // the same shape as an ordinary paged read and a client cannot tell the two apart. The
            // total comes from its own count rather than from the slice's size: reporting the page's
            // length as the total makes totalPages 1 always, which stops every pager — the HATEOAS
            // links and the generated list alike — at the first page of a larger set.
            builder.addMethod(MethodSpec.methodBuilder(FIND_LINKED)
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(GET_MAPPING)
                .returns(ParameterizedTypeName.get(ReactorClassNames.MONO,
                    ParameterizedTypeName.get(SpringClassNames.FRAMEWORK_PAGE, targetEntity)))
                .addParameter(ParameterSpec.builder(boxedId, "id").addAnnotation(PATH_VARIABLE).build())
                .addParameter(ParameterSpec
                    .builder(ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, targetEntity), QUERY_PARAM)
                    .build())
                .addStatement(
                    "return $L\n    .collectList()\n    .zipWith($L.next())"
                        + "\n    .map(both -> new $T<>(both.getT1(), $N.request(), both.getT2()))",
                    scope.read(CodeBlock.of("$N.findLinked($Lid, $N)", serviceField, scope.argument(), QUERY_PARAM)),
                    scope.read(CodeBlock.of("$N.countAllLinked($Lid)", serviceField, scope.argument())), OFFSET_PAGE,
                    QUERY_PARAM)
                .build());
        }

        if (rel.count()) {

            builder.addMethod(MethodSpec.methodBuilder(COUNT)
                .addModifiers(Modifier.PUBLIC)
                .addAnnotation(AnnotationSpec.builder(GET_MAPPING).addMember(VALUE, "$S", COUNT_PATH).build())
                .returns(ParameterizedTypeName.get(ReactorClassNames.MONO, ClassName.get(Long.class)))
                .addParameter(ParameterSpec.builder(boxedId, "id").addAnnotation(PATH_VARIABLE).build())
                .addStatement("return $L.next()",
                    scope.read(CodeBlock.of("$N.countBy$LId($Lid)", serviceField, cap, scope.argument())))
                .build());
        }
    }

    private LinkTargetScope targetScope() {

        return new LinkTargetScope(reactive(), rel.targetAccess());
    }

    private static MethodSpec factoryMethod(final String name, final TypeName returns, final CodeBlock body) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(returns)
            .addStatement(body)
            .build();
    }

    private void addInputAdapterAccessor(
        final TypeSpec.Builder builder, final String adapterField, final TypeName ownerEntity,
        final TypeName targetEntity, final TypeName boxedId, final ParameterizedTypeName responseWc) {

        final ParameterizedTypeName linkPathParams
            = ParameterizedTypeName.get(SpringClassNames.LINK_PATH_PARAMS, boxedId);

        final ParameterizedTypeName inputAdapterLink = ParameterizedTypeName.get(SpringClassNames.INPUT_ADAPTER_LINK,
            linkPathParams, ownerEntity, targetEntity, joinEntityType, compositeKeyType, responseWc);

        builder.addMethod(MethodSpec.methodBuilder("getInputAdapterLink")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(inputAdapterLink)
            .addStatement(RETURN_FIELD, adapterField)
            .build());
    }

    private void addReadSideEndpoints(
        final TypeSpec.Builder builder, final String adapterField, final ParameterizedTypeName responseWc) {

        if (rel.find()) {

            addFindLinkedEndpoint(builder, adapterField, responseWc);
        }

        if (rel.count()) {

            addCountEndpoint(builder, adapterField, responseWc);
        }

        if (rel.exists()) {

            addExistsEndpoint(builder, adapterField, responseWc);
        }
    }

    private void addFieldAndConstructor(final TypeSpec.Builder builder, final String adapterField) {

        builder.addField(FieldSpec.builder(inputAdapterType, adapterField, Modifier.PRIVATE, Modifier.FINAL).build());

        builder.addMethod(MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(inputAdapterType, adapterField).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN, adapterField, adapterField)
            .build());
    }

    private void addFindLinkedEndpoint(
        final TypeSpec.Builder builder, final String adapterField, final ParameterizedTypeName responseWc) {

        final ParameterizedTypeName findAllQuery
            = ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, rel.targetModelType());

        builder.addMethod(MethodSpec.methodBuilder(FIND_LINKED)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(GET_MAPPING)
            .returns(responseWc)
            .addParameter(ParameterSpec.builder(ownerMeta.boxedIdType(), "id").addAnnotation(PATH_VARIABLE).build())
            .addParameter(ParameterSpec.builder(findAllQuery, QUERY_PARAM).build())
            .addStatement("return $N.findLinked(id, $N)", adapterField, QUERY_PARAM)
            .build());
    }

    private void addCountEndpoint(
        final TypeSpec.Builder builder, final String adapterField, final ParameterizedTypeName responseWc) {

        builder.addMethod(MethodSpec.methodBuilder(COUNT)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(AnnotationSpec.builder(GET_MAPPING).addMember(VALUE, "$S", COUNT_PATH).build())
            .returns(responseWc)
            .addParameter(ParameterSpec.builder(ownerMeta.boxedIdType(), "id").addAnnotation(PATH_VARIABLE).build())
            .addStatement("return $N.countLinked(id)", adapterField)
            .build());
    }

    private void addExistsEndpoint(
        final TypeSpec.Builder builder, final String adapterField, final ParameterizedTypeName responseWc) {

        final ClassName requestMapping = ClassName.get(SpringClassNames.Packages.SPRING_WEB_BIND, "RequestMapping");
        final ClassName requestMethod = ClassName.get(SpringClassNames.Packages.SPRING_WEB_BIND, "RequestMethod");

        builder.addMethod(MethodSpec.methodBuilder("hasAny")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(AnnotationSpec.builder(requestMapping).addMember("method", "$T.HEAD", requestMethod).build())
            .returns(responseWc)
            .addParameter(ParameterSpec.builder(ownerMeta.boxedIdType(), "id").addAnnotation(PATH_VARIABLE).build())
            .addStatement("return $N.existsLinked(id)", adapterField)
            .build());
    }
}
