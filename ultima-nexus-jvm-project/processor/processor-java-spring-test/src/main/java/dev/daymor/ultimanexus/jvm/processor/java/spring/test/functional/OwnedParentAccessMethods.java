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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.concurrent.atomic.AtomicInteger;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.RequiredParents;

/**
 * Names a stored parent in every create and replacement body of an entity owned
 * through its parent, for a store the suite can only reach over HTTP.
 *
 * <p>
 * Such an entity has no row anybody may reach until it names a parent the caller
 * owns, so a body without one is refused. The suite creates the parent through the
 * parent's own endpoint, as the same subject that creates the entity — the
 * ownership the parent's generated suite relies on — and hangs the entity on it.
 * A store kept by JPA is covered by {@link RequiredParents} instead, which stores
 * the parent through the entity manager.
 * </p>
 *
 * {@snippet :
 *
 * boolean named = OwnedParentAccessMethods.appliesTo(metadata);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class OwnedParentAccessMethods {

    /** The helper appending the parent reference to a body. */
    private static final String HELPER = "withOwnedParent";

    /** The accessor seeding one parent. */
    private static final String PARENT_ID = "ownedParentId";

    /** The sequence handing each seeded parent its own row index. */
    private static final String SEQUENCE = "ownedParentSequence";

    /** The suffix of a generated test-data builder. */
    private static final String BUILDER_SUFFIX = "TestDataBuilder";

    private OwnedParentAccessMethods() {

        // Not instantiable
    }

    /**
     * Whether the entity's bodies name a parent created over HTTP.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} for an entity owned through a parent on a store seeded over HTTP.
     */
    static boolean appliesTo(final EntityMetadata metadata) {

        return metadata.ownership().derived()
            && !RequiredParents.apply(metadata)
            && metadata.adapterPlan().seededOverHttp();
    }

    /**
     * Routes a body through the helper naming a parent, when the entity needs one.
     *
     * @param  metadata the entity metadata.
     * @param  body     the body expression.
     * @return          the body expression, naming a parent where it must.
     */
    static CodeBlock named(final EntityMetadata metadata, final CodeBlock body) {

        if (!appliesTo(metadata)) {

            return body;
        }
        return CodeBlock.of("$N($L)", HELPER, body);
    }

    /**
     * Adds the parent seeding and the helper naming it to the suite.
     *
     * @param typeBuilder the FT class builder.
     * @param metadata    the entity metadata.
     */
    static void addAll(final TypeSpec.Builder typeBuilder, final EntityMetadata metadata) {

        if (!appliesTo(metadata)) {

            return;
        }
        final PropertyDescriptor parent = metadata.ownerParentReference().orElseThrow();
        final ClassName parentSource = parent.relationship().targetSourceType();
        final ClassName builder = ClassName.get(parent.relationship().targetEntityType().packageName(),
            parentSource.simpleName() + BUILDER_SUFFIX);
        final CodeBlock parentPath = CodeBlock.of("getBasePath().substring(0, getBasePath().lastIndexOf('/')) + $S",
            parent.relationship().targetRestPath());

        typeBuilder.addField(FieldSpec
            .builder(ClassName.get(AtomicInteger.class), SEQUENCE, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
            .addJavadoc("Hands each seeded parent its own row index.\n")
            .initializer("new $T()", AtomicInteger.class)
            .build());
        typeBuilder.addMethod(RelationshipLinkAccessMethods.httpSeedRowMethod(PARENT_ID, parentPath,
            CodeBlock.of("$T.a$L($N.getAndIncrement())", builder, parentSource.simpleName(), SEQUENCE)));
        typeBuilder.addMethod(MethodSpec.methodBuilder(HELPER)
            .addModifiers(Modifier.PRIVATE)
            .returns(String.class)
            .addParameter(String.class, "json", Modifier.FINAL)
            .addStatement("final $T body = new $T(json.substring(0, json.length() - 1))", StringBuilder.class,
                StringBuilder.class)
            .addStatement("body.append(body.length() == 1 ? $S : $S).append($S).append($N()).append($S)", "", ",",
                '"' + parent.fieldName() + "\":{\"id\":\"", PARENT_ID, "\"}")
            .addStatement("return body.append('}').toString()")
            .build());
    }
}
