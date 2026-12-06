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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Makes a generated blocking service decide the owner of every row it writes.
 *
 * <p>
 * A create, a replacement and a patch each store a whole row, owner included, so a
 * caller able to name the owner could file a row into a scope they cannot read, move
 * one there later, or clear it and publish to everybody the shared rows reach. An
 * owned entity's service therefore implements the owner-deciding create, update and
 * patch interfaces, and this weave supplies what they ask of it: how to read and
 * replace the owner, and the caller's resolved scope.
 * </p>
 *
 * {@snippet :
 *
 * builder.addSuperinterface(ParameterizedTypeName
 *     .get(OwnedRowClassNames.serviceOf(metadata, SpringClassNames.SERVICE_UPDATE_BY_ID), idType, domainType));
 * ServiceOwnedWritesWeave.addTo(builder, metadata, ops, bulkConfig);
 * }
 *
 * @author Malcolm Rozé
 * @see    SpringClassNames#SERVICE_SAVE_OWNED
 * @since  0.9.0
 */
final class ServiceOwnedWritesWeave {

    /**
     * The generated ownership bean's suffix.
     *
     * <p>
     * Spelled out rather than shared with the generator that emits the bean: that
     * generator lives in the stack module, which depends on this one, so naming its
     * constant here would invert the dependency. The two are pinned together by the
     * generated source failing to compile the moment they disagree.
     * </p>
     */
    private static final String OWNERSHIP_SPEC_SUFFIX = "OwnershipSpec";

    /** Returns a literal. */
    private static final String RETURN_LITERAL = "return $S";

    /** The accessors' model parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The owner replacement's owner parameter name. */
    private static final String OWNER_PARAM = "owner";

    /** The identity component every {@code Identifiable} record declares first. */
    private static final String ID_COMPONENT = "id";

    /** JavaPoet template reading a component off the model. */
    private static final String READ_COMPONENT = "$N.$N()";

    /** JavaPoet template returning a generated expression. */
    private static final String RETURN_EXPRESSION = "return $L";

    private ServiceOwnedWritesWeave() {

        // Not instantiable
    }

    /**
     * Whether the entity's service writes owned rows through one of the
     * body-driven bulk operations, each of which decides every item's owner and
     * target before the first write.
     *
     * @param  metadata the entity metadata.
     * @param  bulk     the entity's bulk operations.
     * @return          {@code true} for an owned entity with a body-driven bulk
     *                  write.
     */
    static boolean writesOwnedRowsInBulk(final EntityMetadata metadata, final BulkConfig bulk) {

        return metadata.owned()
            && (bulk.operations().contains(BulkOperation.SAVE_ALL)
                || bulk.operations().contains(BulkOperation.UPDATE_ALL)
                || bulk.operations().contains(BulkOperation.PATCH_ALL)
                || bulk.operations().contains(BulkOperation.DELETE_ALL_BY_ID));
    }

    /**
     * Adds what the owner-deciding interfaces ask of the service, when the entity
     * is owned and writes rows.
     *
     * @param builder  the service type being built.
     * @param metadata the entity metadata.
     * @param ops      the entity's operations.
     * @param bulk     the entity's bulk operations.
     */
    static void addTo(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final CrudOperationSet ops,
        final BulkConfig bulk) {

        final boolean writesSingleRows = ops.hasSave() || ops.hasUpdateById() || ops.hasPatchById();

        if (!metadata.owned() || !writesSingleRows && !writesOwnedRowsInBulk(metadata, bulk)) {

            return;
        }
        final ClassName spec
            = ClassName.get(metadata.packageName(), metadata.entitySimpleName() + OWNERSHIP_SPEC_SUFFIX);

        if (metadata.ownership().derived()) {

            addParentClaims(builder, metadata);
            return;
        }
        builder.addSuperinterface(
            ParameterizedTypeName.get(OwnedRowClassNames.SERVICE_OWNER_CLAIMS, DomainTypes.domainOf(metadata)));
        addOwnerAccessors(builder, metadata);
        builder.addMethod(MethodSpec.methodBuilder("ownershipScope")
            .addAnnotation(Override.class)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(OwnedRowClassNames.OWNERSHIP_SCOPE)
            .addStatement("return $T.resolveOwnershipScope()", spec)
            .build());
        builder.addMethod(modelName(metadata));
    }

    /**
     * Adds the {@code OwnerAccessor} methods reading and replacing the owner an
     * owned entity's domain model carries.
     *
     * @param builder  the type being built, which implements {@code OwnerAccessor}
     *                 over the entity's domain type.
     * @param metadata the owned entity's metadata.
     */
    // The row decides nothing about its own owner: it is writable when the parent it names is, and the
    // parent is asked of the store rather than taken from the body, which can name any parent at all.
    private static void addParentClaims(final TypeSpec.Builder builder, final EntityMetadata metadata) {

        final TypeName domain = DomainTypes.domainOf(metadata);
        final String reference = metadata.ownership().through();
        final String parentName = metadata.ownerParentReference()
            .map(property -> property.relationship().targetAccess().entityName())
            .orElse("");

        builder.addSuperinterface(ParameterizedTypeName.get(OwnedRowClassNames.SERVICE_PARENT_CLAIMS, domain));
        builder.addMethod(MethodSpec.methodBuilder("parentIdOf")
            .addAnnotation(Override.class)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(Object.class)
            .addParameter(ParameterSpec.builder(domain, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("final var parent = $N.$N()", MODEL_PARAM,
                ownerAccessor(isAuthorsRecord(metadata, domain), reference))
            .addStatement("return parent == null ? null : parent.getId()")
            .build());
        builder.addMethod(MethodSpec.methodBuilder("getParentName")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_LITERAL, parentName)
            .build());
        builder.addMethod(modelName(metadata));
    }

    static void addOwnerAccessors(final TypeSpec.Builder builder, final EntityMetadata metadata) {

        final TypeName domain = DomainTypes.domainOf(metadata);
        final String property = metadata.ownership().ownerProperty();
        final boolean record = isAuthorsRecord(metadata, domain);

        builder.addMethod(MethodSpec.methodBuilder("ownerOf")
            .addAnnotation(Override.class)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(Object.class)
            .addParameter(ParameterSpec.builder(domain, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(RETURN_EXPRESSION, ownerRead(metadata, MODEL_PARAM))
            .build());
        builder.addMethod(MethodSpec.methodBuilder("withOwner")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(domain)
            .addParameter(ParameterSpec.builder(domain, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(Object.class, OWNER_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(RETURN_EXPRESSION, ownerStamp(metadata, domain, property, record))
            .build());
    }

    /**
     * Reads the owner an owned entity's domain model carries.
     *
     * <p>
     * Shared by the service's {@code ownerOf} and by the persistence adapter, which
     * writes the owner the service decided onto the stored row, so the two can never
     * read it through different accessors.
     * </p>
     *
     * @param  metadata the owned entity's metadata.
     * @param  model    the domain-model variable.
     * @return          the owner read, {@code model.getOwner()} or {@code model.owner()}.
     */
    static CodeBlock ownerRead(final EntityMetadata metadata, final String model) {

        final TypeName domain = DomainTypes.domainOf(metadata);

        return CodeBlock.of(READ_COMPONENT, model,
            ownerAccessor(isAuthorsRecord(metadata, domain), metadata.ownership().ownerProperty()));
    }

    // Decided by the domain type, not by the source kind: a plain record whose stack generates a model
    // class is written as that model, which has a builder and bean getters and no public constructor.
    private static boolean isAuthorsRecord(final EntityMetadata metadata, final TypeName domain) {

        return metadata.sourceKind() == SourceKind.RECORD && domain.equals(metadata.sourceTypeName());
    }

    // A record has no builder unless its author asked for one, so the stamp is emitted as the canonical
    // constructor with every component named -- safe here, and NOT the cross-entity guess that blocks a
    // related type, because this is the entity being generated and its component list is known.
    private static CodeBlock ownerStamp(
        final EntityMetadata metadata, final TypeName domain, final String property, final boolean record) {

        if (!record) {

            return CodeBlock.of("$N.toBuilder().$N(($T) $N).build()", MODEL_PARAM, property,
                ownerType(metadata, property), OWNER_PARAM);
        }
        // The id leads and is NOT in properties(): the catalog holds the non-identity components while
        // the canonical constructor takes every one in declaration order.
        final CodeBlock.Builder arguments = CodeBlock.builder().add(READ_COMPONENT, MODEL_PARAM, ID_COMPONENT);

        for (final PropertyDescriptor descriptor: metadata.properties()) {

            arguments.add(", ");

            if (descriptor.fieldName().equals(property)) {

                arguments.add("($T) $N", ownerType(metadata, property), OWNER_PARAM);
            } else {

                arguments.add(READ_COMPONENT, MODEL_PARAM, descriptor.fieldName());
            }
        }
        return CodeBlock.of("new $T($L)", domain, arguments.build());
    }

    // A record's accessor is the component name; a class's is the bean getter.
    private static String ownerAccessor(final boolean record, final String property) {

        if (record) {

            return property;
        }
        return "get" + Character.toUpperCase(property.charAt(0)) + property.substring(1);
    }

    // The scope carries the owner as an Object, because one resolver serves every owned entity and their
    // owner columns are not one type. The cast is to the property's own declared type, so a resolver
    // returning something else fails here rather than being written to the column.
    private static TypeName ownerType(final EntityMetadata metadata, final String property) {

        for (final PropertyDescriptor descriptor: metadata.properties()) {

            if (descriptor.fieldName().equals(property)) {

                return descriptor.type();
            }
        }
        return ClassName.get(String.class);
    }

    private static MethodSpec modelName(final EntityMetadata metadata) {

        return MethodSpec.methodBuilder("getModelName")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement(RETURN_LITERAL, metadata.entitySimpleName())
            .build();
    }
}
