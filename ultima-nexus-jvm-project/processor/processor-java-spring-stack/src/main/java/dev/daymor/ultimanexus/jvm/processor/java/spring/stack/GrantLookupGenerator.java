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
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the {@code {Entity}GrantLookup} bean that finds the rows other subjects granted a caller on a blocking
 * store ({@code @OwnedBy(readableVia = ...)} on a JPA, JDBC or jOOQ entity).
 *
 * <p>
 * The bean is a thin shell over the store's runtime lookup: it names the grant entities of the owned entity
 * and hands the store's entry point (the entity manager, the aggregate operations or the DSL context) to the
 * lookup. The security resolver collects every such bean and asks the one that answers for a grant.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = GrantLookupGenerator.generate(metadata, grants, "StackProcessor").orElseThrow();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class GrantLookupGenerator {

    /** The suffix of the generated class. */
    private static final String SUFFIX = "GrantLookup";

    /** The lookup interface the bean implements. */
    private static final ClassName LOOKUP
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.security", "OwnershipGrantLookup");

    /** The preview row a lookup answers. */
    private static final ClassName PREVIEW_ROW = LOOKUP.peerClass("OwnershipPreviewRow");

    /** The identifiers whose preview fields are read. */
    private static final TypeName IDS_TYPE = ParameterizedTypeName.get(ClassName.get(List.class), ClassName.OBJECT);

    /** The grant record the lookup answers for. */
    private static final ClassName GRANT = LOOKUP.peerClass("OwnershipPolicy").nestedClass("ReadGrant");

    /** The runtime lookup of the JPA store. */
    private static final ClassName JPA_LOOKUP
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter", "JpaGrantLookup");

    /** The runtime lookup of the JDBC store. */
    private static final ClassName JDBC_LOOKUP
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.jdbc", "JdbcGrantLookup");

    /** The runtime lookup of the jOOQ store. */
    private static final ClassName JOOQ_LOOKUP
        = ClassName.get("dev.daymor.ultimanexus.jvm.infrastructure.jooq", "JooqGrantLookup");

    /** The name of the grant parameter. */
    private static final String GRANT_PARAM = "grant";

    /** The delegate field's name. */
    private static final String DELEGATE = "delegate";

    private GrantLookupGenerator() {

        // Not instantiable
    }

    /**
     * Generates the lookup bean for an owned entity on a blocking store.
     *
     * @param  metadata      the owned entity.
     * @param  grants        its resolved grants.
     * @param  processorName the invoking processor, embedded in {@code @Generated}.
     * @return               the file, empty when the entity has no grants or is stored with R2DBC (whose lookup is
     *                       registered by the runtime).
     */
    static Optional<JavaFile> generate(
        final EntityMetadata metadata, final List<ReadGrantResolver.Resolved> grants, final String processorName) {

        if (grants.isEmpty() || metadata.adapterPlan().hasR2dbcOutput()) {

            return Optional.empty();
        }
        final Set<String> types = new TreeSet<>();

        for (final ReadGrantResolver.Resolved grant: grants) {

            types.add(grant.entityType());
        }
        final CodeBlock typeSet = typeSet(types);
        final ClassName lookup;
        final ClassName entryPoint;

        if (metadata.adapterPlan().hasJooqOutput()) {

            lookup = JOOQ_LOOKUP;
            entryPoint = JooqClassNames.DSL_CONTEXT;
        } else if (metadata.adapterPlan().hasJdbcOutput()) {

            lookup = JDBC_LOOKUP;
            entryPoint = JdbcStackClassNames.JDBC_AGGREGATE_OPERATIONS;
        } else if (metadata.adapterPlan().hasJpaOutput()) {

            lookup = JPA_LOOKUP;
            entryPoint = SpringClassNames.ENTITY_MANAGER;
        } else {

            return Optional.empty();
        }
        final TypeSpec type = TypeSpec.classBuilder(metadata.entitySimpleName() + SUFFIX)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build())
            .addSuperinterface(LOOKUP)
            .addField(lookup, DELEGATE, Modifier.PRIVATE, Modifier.FINAL)
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(ParameterSpec.builder(entryPoint, "store").addModifiers(Modifier.FINAL).build())
                .addStatement("this.$N = new $T(store, $L)", DELEGATE, lookup, typeSet)
                .build())
            .addMethod(MethodSpec.methodBuilder("supports")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(boolean.class)
                .addParameter(ParameterSpec.builder(GRANT, GRANT_PARAM).addModifiers(Modifier.FINAL).build())
                .addStatement("return $N.supports(grant)", DELEGATE)
                .build())
            .addMethod(MethodSpec.methodBuilder("grantedTargets")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(ClassName.get(List.class), ClassName.OBJECT))
                .addParameter(ParameterSpec.builder(GRANT, GRANT_PARAM).addModifiers(Modifier.FINAL).build())
                .addParameter(ParameterSpec.builder(Object.class, "subject").addModifiers(Modifier.FINAL).build())
                .addStatement("return $N.grantedTargets(grant, subject)", DELEGATE)
                .build())
            .addMethod(MethodSpec.methodBuilder("targetFields")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(ClassName.get(List.class), PREVIEW_ROW))
                .addParameter(ParameterSpec.builder(GRANT, GRANT_PARAM).addModifiers(Modifier.FINAL).build())
                .addParameter(ParameterSpec.builder(IDS_TYPE, "ids").addModifiers(Modifier.FINAL).build())
                .addStatement("return $N.targetFields(grant, ids)", DELEGATE)
                .build())
            .build();

        return Optional.of(JavaFile.builder(metadata.packageName(), type).skipJavaLangImports(true).build());
    }

    private static CodeBlock typeSet(final Set<String> types) {

        final CodeBlock.Builder set = CodeBlock.builder().add("$T.of(", ClassName.get(Set.class));
        boolean first = true;

        for (final String type: types) {

            if (!first) {

                set.add(", ");
            }
            set.add("$S", type);
            first = false;
        }
        return set.add(")").build();
    }
}
