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
import dev.daymor.ultimanexus.jvm.processor.common.SubResourceEndpoints;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.openapi.VersioningEmitter;

/**
 * Generates a Spring {@code @RestController} for sub-resource
 * endpoints on a parent-child relationship.
 *
 * <p>
 * When a {@code @ManyToOne} field declares {@code SUB_RESOURCE}, or the
 * parent declared a read on the inverse collection it maps, this generator
 * produces a blocking controller whose endpoints delegate to the child's
 * {@code InputAdapter} following the full hexagonal architecture:
 * Controller → InputAdapter → Service → OutputPort → Repository.
 * The reactive stack's counterpart is generated alongside that stack's
 * service and ownership plumbing.
 * </p>
 * <ul>
 * <li>{@code GET /parents/{parentId}/children} — the paginated listing,
 * owed by the child's {@code SUB_RESOURCE} with {@code FIND} or by the
 * parent's inverse {@code FIND}. When the parent declares an {@code orderBy}
 * for its children, the listing is in that order unless the caller sorts.</li>
 * <li>{@code GET /parents/{parentId}/children/count} — owed by the
 * parent's inverse {@code COUNT}.</li>
 * <li>{@code POST /parents/{parentId}/children} — create
 * via {@code inputAdapter.save()}, with the parent taken from the path;
 * owed only by {@code SUB_RESOURCE}, since a read declared on the parent
 * asks for no write.</li>
 * </ul>
 *
 * <p>
 * The create body is the child's request shape and carries no parent. A request
 * shape's parent component is typed as the related record, so the only value it
 * could hold for an existing row is an id-only instance — and where that record
 * declares constraints of its own, no such instance is valid and the request is
 * rejected before the handler runs. The parent is therefore applied to the mapped
 * model instead, built from the path's id as the type the model holds it as — the
 * related model — which is where an id-only reference is what the store wants: the
 * adapter writes it by that id. It also matches the REST convention that a nested
 * resource's parent is named by the path rather than repeated in the body.
 * </p>
 *
 * {@snippet :
 *
 * var gen = new SubResourceControllerGenerator(childMeta, rel, "/companies", "proc.Name",
 *     new SubResourceEndpoints(true, false, true), companyModelType);
 *
 * JavaFile file = gen.generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SubResourceControllerGenerator {

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Field assignment pattern. */
    private static final String ASSIGN = "this.$N = $N";

    /** The collection endpoint's method name. */
    private static final String LIST = "list";

    /** The page-request carrier parameter of the listing. */
    private static final String QUERY = "query";

    /** JavaPoet statement building the correlating filter criterion. */
    private static final String RELATIONSHIP_CRITERION = "final $T relationship = $T.of($S, $T.EQ, $N)";

    /** Suffix for input adapter class names. */
    private static final String ADAPTER_SUFFIX = "InputAdapter";

    /** The child entity metadata. */
    private final EntityMetadata childMeta;

    /** The relationship descriptor. */
    private final RelationshipDescriptor rel;

    /** The parent REST path. */
    private final String parentPath;

    /** The processor name for @Generated. */
    private final String processorName;

    /** The endpoints the coordinator settled on. */
    private final SubResourceEndpoints endpoints;

    /** The type the child's domain holds its parent as, built from the path's id on create. */
    private final TypeName parentReference;

    /**
     * Creates a new sub-resource controller generator.
     *
     * {@snippet :
     *
     * var gen = new SubResourceControllerGenerator(childMeta, rel, "/companies", "proc",
     *     new SubResourceEndpoints(true, false, true), companyModelType);
     * }
     *
     * @param childMeta       the child entity metadata
     * @param rel             the relationship descriptor
     * @param parentPath      the parent REST path
     * @param processorName   the processor name for
     *                        {@code @Generated}
     * @param endpoints       the endpoints to generate
     * @param parentReference the type the child's domain holds its parent
     *                        as
     */
    public SubResourceControllerGenerator(
        final EntityMetadata childMeta, final RelationshipDescriptor rel, final String parentPath,
        final String processorName, final SubResourceEndpoints endpoints, final TypeName parentReference) {

        this.childMeta = childMeta;
        this.rel = rel;
        this.parentPath = parentPath;
        this.processorName = processorName;
        this.endpoints = endpoints;
        this.parentReference = parentReference;
    }

    /**
     * Generates the sub-resource controller as a
     * {@link JavaFile}.
     *
     * {@snippet :
     * JavaFile file = gen.generate();
     * file.writeTo(filer);
     * }
     *
     * @return the generated Java file
     */
    public JavaFile generate() {

        final String parentSimple = rel.targetSourceType().simpleName();
        final String childSimple = childMeta.entitySimpleName();
        final String className = parentSimple + childSimple + "SubResourceController";

        final String adapterField = NamingConventions.decapitalize(childSimple) + ADAPTER_SUFFIX;
        final ClassName adapterType = ClassName.get(childMeta.packageName(), childSimple + ADAPTER_SUFFIX);

        final String basePath = parentPath + "/{" + rel.inverseFieldName() + "Id}" + childMeta.restPath();

        final ParameterizedTypeName responseWc
            = ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, WildcardTypeName.subtypeOf(Object.class));

        final TypeSpec.Builder builder = TypeSpec.classBuilder(className)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.REST_CONTROLLER)
            .addAnnotation(VersioningEmitter.controllerMapping(basePath, childMeta.apiMeta()))
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE, "$S", processorName).build());

        addFieldAndConstructor(builder, adapterType, adapterField);

        if (endpoints.list()) {

            addListEndpoint(builder, adapterField, responseWc);
        }

        if (endpoints.count()) {

            addCountEndpoint(builder, adapterField, responseWc);
        }

        if (endpoints.create()) {

            addCreateEndpoint(builder, adapterField, responseWc);
        }

        return JavaFile.builder(childMeta.packageName(), builder.build())
            .indent("    ")
            .skipJavaLangImports(true)
            .build();
    }

    private static void addFieldAndConstructor(
        final TypeSpec.Builder builder, final ClassName adapterType, final String adapterField) {

        builder.addField(FieldSpec.builder(adapterType, adapterField, Modifier.PRIVATE, Modifier.FINAL).build());

        builder.addMethod(MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(adapterType, adapterField).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN, adapterField, adapterField)
            .build());
    }

    private void addListEndpoint(
        final TypeSpec.Builder builder, final String adapterField, final ParameterizedTypeName responseWc) {

        final String parentIdParam = rel.inverseFieldName() + "Id";

        builder.addMethod(MethodSpec.methodBuilder(LIST)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringWebClassNames.GET_MAPPING)
            .returns(responseWc)
            .addParameter(ParameterSpec.builder(childMeta.boxedIdType(), parentIdParam)
                .addAnnotation(SpringWebClassNames.PATH_VARIABLE)
                .build())
            // The same carrier the child's own list binds: the page request is an interface with no
            // constructor, so binding it on its own fails for every request that reaches the endpoint.
            .addParameter(ParameterSpec
                .builder(ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, DomainTypes.domainOf(childMeta)),
                    QUERY)
                .build())
            .addStatement(RELATIONSHIP_CRITERION, SpringClassNames.FILTER_CRITERION, SpringClassNames.FILTER_CRITERION,
                rel.inverseFieldName() + ".id", SpringClassNames.FILTER_OPERATOR, parentIdParam)
            .addStatement("final $T filter = $T.of(relationship)", SpringClassNames.FILTER_REQUEST,
                SpringClassNames.FILTER_REQUEST)
            .addStatement("return $N.findAllFiltered(filter, $L)", adapterField, listingQuery())
            .build());
    }

    // An ordered collection lists in its own order unless the caller asks for another.
    private CodeBlock listingQuery() {

        if (!rel.inverseReads().ordered()) {

            return CodeBlock.of(QUERY);
        }
        return CodeBlock.of("$N.order().isUnsorted() ? new $T<>($N.request(), $T.by($T.asc($S)), $N.fetchPlan()) : $N",
            QUERY, SpringClassNames.FIND_ALL_QUERY, QUERY, SpringClassNames.FRAMEWORK_ORDER,
            SpringClassNames.FRAMEWORK_SORT, rel.inverseReads().orderBy(), QUERY, QUERY);
    }

    private void addCountEndpoint(
        final TypeSpec.Builder builder, final String adapterField, final ParameterizedTypeName responseWc) {

        final String parentIdParam = rel.inverseFieldName() + "Id";

        builder.addMethod(MethodSpec.methodBuilder("count")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(
                AnnotationSpec.builder(SpringWebClassNames.GET_MAPPING).addMember(VALUE, "$S", "/count").build())
            .returns(responseWc)
            .addParameter(ParameterSpec.builder(childMeta.boxedIdType(), parentIdParam)
                .addAnnotation(SpringWebClassNames.PATH_VARIABLE)
                .build())
            .addStatement(RELATIONSHIP_CRITERION, SpringClassNames.FILTER_CRITERION, SpringClassNames.FILTER_CRITERION,
                rel.inverseFieldName() + ".id", SpringClassNames.FILTER_OPERATOR, parentIdParam)
            .addStatement("return $N.countFiltered($T.of(relationship))", adapterField, SpringClassNames.FILTER_REQUEST)
            .build());
    }

    private void addCreateEndpoint(
        final TypeSpec.Builder builder, final String adapterField, final ParameterizedTypeName responseWc) {

        final String parentIdParam = rel.inverseFieldName() + "Id";
        final String parentField = rel.inverseFieldName();
        final ClassName postMapping = SpringClassNames.POST_MAPPING;

        final AnnotationSpec consumesOverride = VersioningEmitter.methodMapping(postMapping,
            VersioningEmitter.consumesFor(childMeta.apiMeta()), List.of());
        final AnnotationSpec postMappingAnnotation;

        if (consumesOverride == null) {

            postMappingAnnotation = AnnotationSpec.builder(postMapping).build();
        } else {

            postMappingAnnotation = consumesOverride;
        }

        builder.addMethod(MethodSpec.methodBuilder("create")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(postMappingAnnotation)
            .returns(responseWc)
            .addParameter(ParameterSpec.builder(childMeta.boxedIdType(), parentIdParam)
                .addAnnotation(SpringWebClassNames.PATH_VARIABLE)
                .build())
            .addParameter(
                RequestBodyValidation.createRequestBodyParameter(childMeta, childMeta.bodyTypes().request(), "body"))
            .addStatement("final $T parentRef = $T.builder().id($N).build()", parentReference, parentReference,
                parentIdParam)
            .addStatement("return $N.save(body, model -> model.toBuilder().$N(parentRef).build())", adapterField,
                parentField)
            .build());
    }
}
