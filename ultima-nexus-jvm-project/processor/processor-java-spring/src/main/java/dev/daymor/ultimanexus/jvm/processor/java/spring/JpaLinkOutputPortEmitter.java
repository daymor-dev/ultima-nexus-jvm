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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Emits a many-to-many link output port backed by JPA.
 *
 * <p>
 * New link rows are persisted through the {@code EntityManager} using
 * references rather than loaded entities, so linking two rows costs no
 * select. The read side goes through the related entity's Spring Data
 * repository with a {@code Specification} correlating the join table, so
 * paging and sorting stay the repository's job.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile port = new JpaLinkOutputPortEmitter().emit(context, outputPortClassName);
 * }
 *
 * @author Malcolm Rozé
 * @see    LinkOutputPortEmitter
 * @since  0.9.0
 */
public final class JpaLinkOutputPortEmitter implements LinkOutputPortEmitter {

    /** Name of the {@code @PersistenceContext} entity-manager field. */
    private static final String ENTITY_MANAGER_FIELD = "entityManager";

    /** JavaPoet field assignment statement. */
    private static final String ASSIGN = "this.$N = $N";

    /** JPA Criteria API package. */
    private static final String JAKARTA_CRITERIA_PACKAGE = "jakarta.persistence.criteria";

    /** Owner-id parameter name. */
    private static final String OWNER_ID_PARAM = "ownerId";

    /** The id member every generated entity exposes. */
    private static final String ID_MEMBER = "id";

    /** Code indent. */
    private static final String INDENT = "    ";

    /** JavaPoet param name for the framework {@code FindAllQuery} carrier. */
    private static final String QUERY_PARAM = "query";

    /** The link key parameter. */
    private static final String KEY_PARAM = "key";

    @Override
    public JavaFile emit(final LinkStackContext context, final ClassName outputPort) {

        final EntityMetadata metadata = context.metadata();
        final RelationshipDescriptor relationship = context.relationship();
        final String repoField = NamingConventions.decapitalize(context.joinRepository().simpleName());
        final String targetRepoField = NamingConventions.decapitalize(context.targetRepository().simpleName());

        final ParameterizedTypeName portInterface = ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_LINK,
            metadata.entityTypeName(), relationship.targetEntityType(), context.joinEntity(), context.compositeKey());

        final TypeSpec.Builder builder = TypeSpec.classBuilder(outputPort.simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember("value", "$S", context.processorName())
                .build())
            .addSuperinterface(portInterface);

        final JpaLinkTargetOwnership ownership = new JpaLinkTargetOwnership(context);
        addFieldsAndConstructor(builder, context, repoField, targetRepoField, ownership);
        addWriteSide(builder, context, repoField, targetRepoField, ownership);

        if (context.hasReadSide()) {

            LinkReadSideEmitter.addOutputPortReadSide(builder, context,
                readSideBodies(context, targetRepoField, ownership));
            builder.addMethod(linkedToSpecification(context));
        }
        return JavaFile.builder(metadata.packageName(), builder.build())
            .indent(INDENT)
            .skipJavaLangImports(true)
            .build();
    }

    private static void addFieldsAndConstructor(
        final TypeSpec.Builder builder, final LinkStackContext context, final String repoField,
        final String targetRepoField, final JpaLinkTargetOwnership ownership) {

        builder.addField(FieldSpec.builder(SpringClassNames.ENTITY_MANAGER, ENTITY_MANAGER_FIELD, Modifier.PRIVATE)
            .addAnnotation(SpringClassNames.PERSISTENCE_CONTEXT)
            .build());
        builder
            .addField(FieldSpec.builder(context.joinRepository(), repoField, Modifier.PRIVATE, Modifier.FINAL).build());

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(
                ParameterSpec.builder(context.joinRepository(), repoField).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN, repoField, repoField);

        // An owned target is checked on every write, so its repository is needed even without a read side.
        if (context.hasReadSide() || ownership.applies()) {

            builder.addField(
                FieldSpec.builder(context.targetRepository(), targetRepoField, Modifier.PRIVATE, Modifier.FINAL)
                    .build());
            constructor.addParameter(
                ParameterSpec.builder(context.targetRepository(), targetRepoField).addModifiers(Modifier.FINAL).build())
                .addStatement(ASSIGN, targetRepoField, targetRepoField);

            if (context.relationship().find() && context.relationship().generatesDistinctModel()) {

                final ClassName mapper = context.relationship().targetEntityMapperType();
                final String mapperField = NamingConventions.decapitalize(mapper.simpleName());
                builder.addField(FieldSpec.builder(mapper, mapperField, Modifier.PRIVATE, Modifier.FINAL).build());
                constructor
                    .addParameter(ParameterSpec.builder(mapper, mapperField).addModifiers(Modifier.FINAL).build())
                    .addStatement(ASSIGN, mapperField, mapperField);
            }
        }
        ownership.inject(builder, constructor, ASSIGN);
        builder.addMethod(constructor.build());
    }

    private static void addWriteSide(
        final TypeSpec.Builder builder, final LinkStackContext context, final String repoField,
        final String targetRepoField, final JpaLinkTargetOwnership ownership) {

        final EntityMetadata metadata = context.metadata();
        final RelationshipDescriptor relationship = context.relationship();
        final TypeName ownerEntity = metadata.entityTypeName();
        final TypeName targetEntity = relationship.targetEntityType();
        final String ownerIdGetter = "get" + metadata.entitySimpleName() + "Id";
        final String targetIdGetter = "get" + relationship.targetSourceType().simpleName() + "Id";

        final CodeBlock targetId = CodeBlock.of("$N.$L()", KEY_PARAM, targetIdGetter);
        final MethodSpec.Builder saveLink = MethodSpec.methodBuilder("saveLink")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(context.joinEntity())
            .addParameter(
                ParameterSpec.builder(context.joinEntity(), "joinEntity").addModifiers(Modifier.FINAL).build())
            .addStatement("final $T key = joinEntity.getId()", context.compositeKey());
        ownership.refuseUnwritableTarget(saveLink, targetRepoField, targetId, KEY_PARAM);
        builder.addMethod(saveLink
            .addStatement(
                "final $T managedLink = new $T($N.getReference($T.class, key.$L()), "
                    + "$N.getReference($T.class, key.$L()))",
                context.joinEntity(), context.joinEntity(), ENTITY_MANAGER_FIELD, ownerEntity, ownerIdGetter,
                ENTITY_MANAGER_FIELD, targetEntity, targetIdGetter)
            .addStatement("$N.persist(managedLink)", ENTITY_MANAGER_FIELD)
            .addStatement("return managedLink")
            .build());

        final MethodSpec.Builder deleteLink = MethodSpec.methodBuilder("deleteLinkById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(
                ParameterSpec.builder(context.compositeKey(), KEY_PARAM).addModifiers(Modifier.FINAL).build());
        ownership.refuseUnwritableTarget(deleteLink, targetRepoField, targetId, KEY_PARAM);
        builder.addMethod(deleteLink.addStatement("$N.deleteById($N)", repoField, KEY_PARAM).build());

        builder.addMethod(MethodSpec.methodBuilder("existsLinkById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(boolean.class)
            .addParameter(ParameterSpec.builder(context.compositeKey(), KEY_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return $L",
                ownership.visible(targetRepoField, targetId, CodeBlock.of("$N.existsById($N)", repoField, KEY_PARAM)))
            .build());
    }

    /**
     * Returns the JPA bodies of the read-side delegations, each going
     * through the related entity's repository with the join-correlating
     * specification.
     *
     * @param  context         the link surface being generated.
     * @param  targetRepoField the related entity's repository field.
     * @param  ownership       narrows the linked rows when the target is owned.
     * @return                 the read-side bodies.
     */
    private static LinkReadSideBodies readSideBodies(
        final LinkStackContext context, final String targetRepoField, final JpaLinkTargetOwnership ownership) {

        final String idParam = NamingConventions.decapitalize(context.metadata().entitySimpleName()) + "Id";
        final CodeBlock linked = ownership.narrowed(CodeBlock.of("linkedTo($N)", idParam));
        return new LinkReadSideBodies(findLinkedBody(context, targetRepoField, linked),
            CodeBlock.of("return $N.count($L)", targetRepoField, linked),
            CodeBlock.of("return $N.exists($L)", targetRepoField, linked));
    }

    /**
     * Returns the body reading the linked page, mapping the rows the
     * repository loads into the domain models the surface returns.
     *
     * <p>
     * The specification is a Criteria predicate over the entity, so the
     * repository is queried entity-typed and the page is mapped after the
     * fact. The query the caller supplies is model-typed and its sort
     * paths name properties both types share, so it crosses unchanged.
     * </p>
     *
     * @param  context         the link surface being generated.
     * @param  targetRepoField the related entity's repository field.
     * @param  linked          the specification selecting the linked rows.
     * @return                 the {@code findLinked} body.
     */
    private static
        CodeBlock findLinkedBody(final LinkStackContext context, final String targetRepoField, final CodeBlock linked) {

        if (!context.relationship().generatesDistinctModel()) {

            return CodeBlock.of("return $N.findAll($L, query)", targetRepoField, linked);
        }
        final String mapperField
            = NamingConventions.decapitalize(context.relationship().targetEntityMapperType().simpleName());
        return CodeBlock.of("return $N.findAll($L, $N.cast()).map($N::toDomain)", targetRepoField, linked, QUERY_PARAM,
            mapperField);
    }

    private static MethodSpec linkedToSpecification(final LinkStackContext context) {

        final EntityMetadata metadata = context.metadata();
        final RelationshipDescriptor relationship = context.relationship();
        final ParameterizedTypeName specType
            = ParameterizedTypeName.get(SpringClassNames.SPECIFICATION, relationship.targetEntityType());
        final ClassName subqueryType = ClassName.get(JAKARTA_CRITERIA_PACKAGE, "Subquery");
        final ClassName rootType = ClassName.get(JAKARTA_CRITERIA_PACKAGE, "Root");
        final String ownerField = NamingConventions.decapitalize(metadata.entitySimpleName());
        final String targetField = NamingConventions.decapitalize(relationship.targetSourceType().simpleName());

        final CodeBlock body = CodeBlock.builder()
            .add("return (root, query, builder) -> {\n")
            .indent()
            .addStatement("final $T<$T> subquery = query.subquery($T.class)", subqueryType, Integer.class,
                Integer.class)
            .addStatement("final $T<$T> join = subquery.from($T.class)", rootType, context.joinEntity(),
                context.joinEntity())
            .addStatement(
                "subquery.select(builder.literal(1)).where(builder.and("
                    + "builder.equal(join.get($S).get($S), root.get($S)),"
                    + " builder.equal(join.get($S).get($S), $N)))",
                targetField, ID_MEMBER, ID_MEMBER, ownerField, ID_MEMBER, OWNER_ID_PARAM)
            .addStatement("return builder.exists(subquery)")
            .unindent()
            .add("};\n")
            .build();

        return MethodSpec.methodBuilder("linkedTo")
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC)
            .returns(specType)
            .addParameter(
                ParameterSpec.builder(metadata.boxedIdType(), OWNER_ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addCode(body)
            .build();
    }
}
