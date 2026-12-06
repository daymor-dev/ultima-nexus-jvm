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

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Builds the business-key lookup of a persistence adapter that maps entities to a separate domain model.
 *
 * <p>
 * The adapter's port speaks the domain model, the repository the entity; the lookup asks the repository and maps the
 * row it finds, as the by-id lookup does.
 * </p>
 *
 * <p>
 * The natural-id lookup takes no predicate, so an owned entity's key is looked up through the read scope of its
 * ownership bean instead, joined to the key in one query: a row the caller may not read is not found, exactly as by
 * id, and answering it would disclose another subject's row to anybody who knows or guesses its key.
 * </p>
 *
 * {@snippet :
 *
 * builder.addMethod(BusinessKeyDelegation.findByBusinessKey(metadata, "companyRepository", "entityMapper", domain));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BusinessKeyDelegation {

    /** The lookup's parameter. */
    private static final String BUSINESS_KEY_PARAM = "businessKey";

    private BusinessKeyDelegation() {

        // Not instantiable
    }

    /**
     * Returns the adapter method finding a row by its business key and mapping it to the domain model.
     *
     * @param  metadata    the entity, which has a business key.
     * @param  repoField   the adapter's repository field.
     * @param  mapperField the adapter's entity-mapper field.
     * @param  domainType  the domain model the port speaks.
     * @return             the method.
     */
    static MethodSpec findByBusinessKey(
        final EntityMetadata metadata, final String repoField, final String mapperField, final ClassName domainType) {

        return MethodSpec.methodBuilder("findByBusinessKey")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, domainType))
            .addParameter(ParameterSpec.builder(metadata.businessKey().keyType(), BUSINESS_KEY_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("return $L.map($N::toDomain)", lookup(metadata, repoField), mapperField)
            .build();
    }

    private static CodeBlock lookup(final EntityMetadata metadata, final String repoField) {

        if (!metadata.owned()) {

            return CodeBlock.of("$N.findByBusinessKey($N)", repoField, BUSINESS_KEY_PARAM);
        }
        return CodeBlock.of("$N.findOne($N.readable().and((root, query, builder) -> $L))", repoField,
            JpaOwnedRows.FIELD, keyPredicate(metadata.businessKey()));
    }

    private static CodeBlock keyPredicate(final BusinessKeyField key) {

        if (!key.isCompound()) {

            return CodeBlock.of("builder.equal(root.get($S), $N)", key.components().getFirst().fieldName(),
                BUSINESS_KEY_PARAM);
        }
        final CodeBlock.Builder components = CodeBlock.builder();

        for (final BusinessKeyField.Component component: key.components()) {

            if (!components.isEmpty()) {

                components.add(", ");
            }
            components.add("builder.equal(root.get($S), $N.get($S))", component.fieldName(), BUSINESS_KEY_PARAM,
                component.fieldName());
        }
        return CodeBlock.of("builder.and($L)", components.build());
    }
}
