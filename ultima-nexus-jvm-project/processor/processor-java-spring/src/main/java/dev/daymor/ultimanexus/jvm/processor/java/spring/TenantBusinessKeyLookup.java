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
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Gives the repository of a row-level tenant-scoped entity its business-key lookup: a query the tenant filter confines
 * to the current tenant.
 *
 * <p>
 * Every other entity looks its business key up by Hibernate's natural id. A row-level tenant-scoped key cannot be a
 * natural id, because Hibernate makes a natural id unique across the whole table while the key is unique within its
 * tenant, so the lookup is a JPQL query instead. Hibernate applies its tenant filter to every JPQL query, so the query
 * finds the current tenant's row and never another tenant's row with the same key.
 * </p>
 *
 * {@snippet :
 *
 * if (TenantBusinessKeyLookup.applies(metadata)) {
 *
 *     TenantBusinessKeyLookup.addTo(builder, metadata);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class TenantBusinessKeyLookup {

    /** Spring Data {@code @Query}. */
    private static final ClassName QUERY = ClassName.get("org.springframework.data.jpa.repository", "Query");

    /** The query method the lookup runs. */
    private static final String QUERY_METHOD = "findByBusinessKeyValues";

    /** The port method the lookup implements. */
    private static final String PORT_METHOD = "findByBusinessKey";

    /** The port method's parameter. */
    private static final String KEY_PARAMETER = "businessKey";

    private TenantBusinessKeyLookup() {

        // Not instantiable
    }

    /**
     * Returns whether the entity's business key is looked up by a tenant-filtered query rather than by natural id.
     *
     * @param  metadata the entity.
     * @return          {@code true} for a row-level tenant-scoped entity with a business key.
     */
    static boolean applies(final EntityMetadata metadata) {

        return metadata.hasBusinessKey() && metadata.tenantScope().emitsDiscriminatorColumn();
    }

    /**
     * Adds the lookup port, its query and the port method delegating to it.
     *
     * @param builder  the repository being built.
     * @param metadata the entity.
     */
    static void addTo(final TypeSpec.Builder builder, final EntityMetadata metadata) {

        final BusinessKeyField key = metadata.businessKey();
        final TypeName entity = metadata.entityTypeName();
        final TypeName result = ParameterizedTypeName.get(SpringClassNames.OPTIONAL, entity);
        builder.addSuperinterface(
            ParameterizedTypeName.get(BusinessKeyClassNames.OUTPUT_PORT_FIND_BY_BUSINESS_KEY, key.keyType(), entity));
        builder.addMethod(queryMethod(key, result));
        builder.addMethod(portMethod(key, result));
    }

    private static MethodSpec queryMethod(final BusinessKeyField key, final TypeName result) {

        final List<String> conditions = new ArrayList<>(key.components().size());
        final MethodSpec.Builder method
            = MethodSpec.methodBuilder(QUERY_METHOD).addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT).returns(result);

        for (final BusinessKeyField.Component component: key.components()) {

            conditions.add("e." + component.fieldName() + " = ?" + (conditions.size() + 1));
            method.addParameter(component.type().box(), component.fieldName());
        }
        final String jpql = "select e from #{#entityName} e where " + String.join(" and ", conditions);
        return method.addAnnotation(AnnotationSpec.builder(QUERY).addMember("value", "$S", jpql).build()).build();
    }

    private static MethodSpec portMethod(final BusinessKeyField key, final TypeName result) {

        final CodeBlock.Builder arguments = CodeBlock.builder();

        if (key.isCompound()) {

            for (final BusinessKeyField.Component component: key.components()) {

                if (!arguments.isEmpty()) {

                    arguments.add(", ");
                }
                arguments.add("($T) $N.get($S)", component.type().box(), KEY_PARAMETER, component.fieldName());
            }
        } else {

            arguments.add("$N", KEY_PARAMETER);
        }
        return MethodSpec.methodBuilder(PORT_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
            .returns(result)
            .addParameter(key.keyType(), KEY_PARAMETER, Modifier.FINAL)
            .addStatement("return $N($L)", QUERY_METHOD, arguments.build())
            .build();
    }
}
