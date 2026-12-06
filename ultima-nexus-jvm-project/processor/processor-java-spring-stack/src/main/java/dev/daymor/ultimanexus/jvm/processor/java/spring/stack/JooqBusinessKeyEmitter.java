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

import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.java.spring.BusinessKeyClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the lookup by business key of the generated jOOQ adapter.
 *
 * <p>
 * The lookup is the by-id read with the key as its predicate: the key's equality is joined to the owner scope of an
 * owned entity, to the visibility of a soft-deleting one and to the tenant of a tenant-scoped table, and the row is
 * hydrated and mapped as the by-id read does. A row the caller may not read is therefore reported exactly as an absent
 * key is.
 * </p>
 *
 * {@snippet :
 *
 * JooqBusinessKeyEmitter lookup
 *     = new JooqBusinessKeyEmitter(metadata, ownership, trash, tenancy, tablesType, "ACCOUNT");
 *
 * lookup.addMethod(builder, entityType, domainType, queries.hydration());
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqOutputAdapterGenerator
 * @since  0.9.0
 */
final class JooqBusinessKeyEmitter {

    /** The adapter's {@code DSLContext} field. */
    private static final String DSL_FIELD = "dsl";

    /** The generated entity-mapper field bridging the domain model and the entity. */
    private static final String MAPPER_FIELD = "entityMapper";

    /** The select of the keyed row. */
    private static final String SELECT = "return $N.selectFrom($T.$L).where($L).fetchOptionalInto($T.class)";

    /** The conjunct joined to the key's condition. */
    private static final String AND = ".and($L)";

    /** The lookup's parameter. */
    private static final String KEY_PARAM = "businessKey";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** Narrows an owned entity's reads to the caller's rows. */
    private final JooqOwnershipEmitter ownership;

    /** Confines a soft-deleting entity's reads to its visible rows. */
    private final JooqSoftDeleteEmitter trash;

    /** Confines a tenant-scoped table to the current tenant. */
    private final JooqTenantScope tenancy;

    /** The generated {@code Tables} class. */
    private final ClassName tablesType;

    /** The entity's table constant on {@link #tablesType}. */
    private final String tableConstant;

    /**
     * Creates the emission for one entity.
     *
     * @param entityMetadata   the entity metadata.
     * @param ownershipEmitter the entity's ownership narrowing.
     * @param softDelete       the entity's soft-delete emitter.
     * @param tenantScope      the tenant confinement of the entity's table.
     * @param tables           the generated {@code Tables} class.
     * @param table            the entity's table constant on it.
     */
    JooqBusinessKeyEmitter(
        final EntityMetadata entityMetadata, final JooqOwnershipEmitter ownershipEmitter,
        final JooqSoftDeleteEmitter softDelete, final JooqTenantScope tenantScope, final ClassName tables,
        final String table) {

        this.metadata = entityMetadata;
        this.ownership = ownershipEmitter;
        this.trash = softDelete;
        this.tenancy = tenantScope;
        this.tablesType = tables;
        this.tableConstant = table;
    }

    /**
     * The port the lookup fulfils.
     *
     * @param  domainType the domain type the port speaks.
     * @return            the parameterized output port, or none when the entity declares no business key.
     */
    List<TypeName> ports(final ClassName domainType) {

        if (!metadata.hasBusinessKey()) {

            return List.of();
        }
        return List.of(ParameterizedTypeName.get(BusinessKeyClassNames.OUTPUT_PORT_FIND_BY_BUSINESS_KEY,
            metadata.businessKey().keyType(), domainType));
    }

    /**
     * Adds the lookup by business key, when the entity declares one.
     *
     * @param adapter    the adapter type being built.
     * @param entityType the stored entity type.
     * @param domainType the domain type the port speaks.
     * @param hydration  the call hydrating a fetched row with its relationships, empty when it has none.
     */
    void addMethod(
        final TypeSpec.Builder adapter, final ClassName entityType, final ClassName domainType,
        final String hydration) {

        if (!metadata.hasBusinessKey()) {

            return;
        }
        final BusinessKeyField key = metadata.businessKey();
        final boolean mapped = !entityType.equals(domainType);
        final String mapping;

        if (mapped) {

            mapping = ".map($N::toDomain)";
        } else {

            mapping = "";
        }
        final String format = SELECT + hydration + mapping;
        final MethodSpec.Builder method = MethodSpec.methodBuilder("findByBusinessKey")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, domainType))
            .addParameter(ParameterSpec.builder(key.keyType(), KEY_PARAM).addModifiers(Modifier.FINAL).build());

        if (mapped) {

            method.addStatement(format, DSL_FIELD, tablesType, tableConstant, readable(key), entityType, MAPPER_FIELD);
        } else {

            method.addStatement(format, DSL_FIELD, tablesType, tableConstant, readable(key), entityType);
        }
        adapter.addMethod(method.build());
    }

    // The scope, the visibility and the tenant are conjuncts of the whole key condition: the key is a conjunction
    // already, and nothing in it is a disjunction a conjunct could be escaped through.
    private CodeBlock readable(final BusinessKeyField key) {

        final CodeBlock.Builder condition = CodeBlock.builder()
            .add("$T.condition($N, $L)", JooqClassNames.JOOQ_BUSINESS_KEY, KEY_PARAM, columns(key));

        if (ownership.applies()) {

            condition.add(AND, ownership.readable());
        }

        if (trash.applies()) {

            condition.add(AND, trash.visible());
        }
        return condition.add("$L", tenancy.and()).build();
    }

    private CodeBlock columns(final BusinessKeyField key) {

        final CodeBlock.Builder columns = CodeBlock.builder().add("$T.of(", ClassName.get(Map.class));
        boolean first = true;

        for (final BusinessKeyField.Component component: key.components()) {

            if (!first) {

                columns.add(", ");
            }
            first = false;
            columns.add("$S, $T.$L.$L", component.fieldName(), tablesType, tableConstant,
                NamingConventions.toSnakeCase(component.fieldName()).toUpperCase(Locale.ROOT));
        }
        return columns.add(")").build();
    }
}
