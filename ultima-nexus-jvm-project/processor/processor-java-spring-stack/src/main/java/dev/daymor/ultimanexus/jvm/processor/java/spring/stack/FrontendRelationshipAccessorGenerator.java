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

import java.util.ArrayList;
import java.util.List;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * Emits the client-bound {@code {Entity}FrontendRelationshipAccessor} for an
 * entity whose generated Vaadin frontend exposes linkable relationships.
 *
 * <p>
 * The accessor implements the neutral {@code FrontendRelationshipAccessor} seam
 * over the generated typed client: {@code linkableRelations()} returns the
 * manageable relation names, and {@code link}/{@code unlink} switch on the relation
 * name and call the client's {@code link<Relation>} / {@code unlink<Relation>}
 * methods, coercing the submitted target id to the owner's id type (the framework's
 * link surface keys both ends by the owner's id type). Only relationships marked
 * linkable are surfaced. The reusable list view drives links through this seam
 * without knowing the client type.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = new FrontendRelationshipAccessorGenerator(metadata, "proc.Name", clientType, "pkg.frontend",
 *     "OrderFrontendRelationshipAccessor").generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FrontendRelationshipAccessorGenerator {

    /** The transport field name. */
    private static final String TRANSPORT_FIELD = "transport";

    /** {@code @Generated} value member name. */
    private static final String VALUE = "value";

    /** The owner-id parameter name. */
    private static final String OWNER_ID = "ownerId";

    /** The relation-name parameter name. */
    private static final String RELATION = "relation";

    /** The target-id parameter name. */
    private static final String TARGET_ID = "targetId";

    /** The entity under generation. */
    private final EntityMetadata metadata;

    /** The originating processor name for the {@code @Generated} stamp. */
    private final String processorName;

    /** The generated typed-client type the accessor delegates to. */
    private final ClassName clientType;

    /** The target package of the generated accessor. */
    private final String packageName;

    /** The simple name of the generated accessor. */
    private final String simpleName;

    /**
     * Creates a relationship-accessor generator.
     *
     * @param metadata      the entity metadata
     * @param processorName the originating processor name
     * @param clientType    the generated typed-client type
     * @param packageName   the target package
     * @param simpleName    the accessor simple name
     */
    public FrontendRelationshipAccessorGenerator(
        final EntityMetadata metadata, final String processorName, final ClassName clientType, final String packageName,
        final String simpleName) {

        this.metadata = metadata;
        this.processorName = processorName;
        this.clientType = clientType;
        this.packageName = packageName;
        this.simpleName = simpleName;
    }

    /**
     * Returns whether the given entity declares at least one linkable relationship
     * that can be surfaced as a link/unlink control.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when a relationship can be linked from the view
     */
    public static boolean hasLinkableRelations(final EntityMetadata metadata) {

        return !linkableRelationFields(metadata).isEmpty();
    }

    /**
     * Generates the relationship-accessor file.
     *
     * @return the generated file
     */
    public JavaFile generate() {

        final TypeName idType = metadata.boxedIdType();

        final TypeSpec type = TypeSpec.classBuilder(simpleName)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(generated())
            .addAnnotation(FrontendClassNames.COMPONENT)
            .addSuperinterface(ParameterizedTypeName.get(FrontendClassNames.FRONTEND_RELATIONSHIP_ACCESSOR, idType))
            .addField(FrontendClassNames.CLIENT_TRANSPORT, TRANSPORT_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .addMethod(constructor())
            .addMethod(linkableRelations())
            .addMethod(linkMethod("link", idType))
            .addMethod(linkMethod("unlink", idType))
            .build();

        return JavaFile.builder(packageName, type).indent("    ").skipJavaLangImports(true).build();
    }

    private MethodSpec constructor() {

        return MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(FrontendClassNames.CLIENT_TRANSPORT, TRANSPORT_FIELD, Modifier.FINAL)
            .addStatement("this.$N = $N", TRANSPORT_FIELD, TRANSPORT_FIELD)
            .build();
    }

    private MethodSpec linkableRelations() {

        final CodeBlock.Builder names = CodeBlock.builder().add("$T.of(", FrontendClassNames.LIST);
        boolean first = true;

        for (final PropertyDescriptor relation: linkableRelationFields(metadata)) {

            if (!first) {

                names.add(", ");
            }
            names.add("$S", relation.fieldName());
            first = false;
        }
        names.add(")");

        return MethodSpec.methodBuilder("linkableRelations")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(FrontendClassNames.LIST, ClassName.get(String.class)))
            .addStatement("return $L", names.build())
            .build();
    }

    private MethodSpec linkMethod(final String verb, final TypeName idType) {

        final CodeBlock.Builder body = CodeBlock.builder().beginControlFlow("switch ($N)", RELATION);

        for (final PropertyDescriptor relation: linkableRelationFields(metadata)) {

            final String relationName = NamingConventions.capitalize(relation.fieldName());
            body.addStatement("case $S -> new $T($N).$L$L($N, $L)", relation.fieldName(), clientType, TRANSPORT_FIELD,
                verb, relationName, OWNER_ID, FrontendCoercion.coerce(CodeBlock.of("$N", TARGET_ID), idType));
        }
        body.addStatement("default -> throw new $T($S + $N)", ClassName.get(IllegalArgumentException.class),
            "Unknown relation: ", RELATION);
        body.endControlFlow();

        return MethodSpec.methodBuilder(verb)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(idType, OWNER_ID, Modifier.FINAL)
            .addParameter(ClassName.get(String.class), RELATION, Modifier.FINAL)
            .addParameter(ClassName.get(String.class), TARGET_ID, Modifier.FINAL)
            .addCode(body.build())
            .build();
    }

    private static List<PropertyDescriptor> linkableRelationFields(final EntityMetadata metadata) {

        final List<PropertyDescriptor> linkable = new ArrayList<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (relationship != null && relationship.link()) {

                linkable.add(property);
            }
        }
        return List.copyOf(linkable);
    }

    private AnnotationSpec generated() {

        return AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build();
    }
}
