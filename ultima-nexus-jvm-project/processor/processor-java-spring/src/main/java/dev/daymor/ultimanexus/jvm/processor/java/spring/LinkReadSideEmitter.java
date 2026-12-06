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

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * Builds a link output port's read-side methods around store-specific
 * bodies.
 *
 * <p>
 * The signatures are fixed by the link surface — the owner's id in, a
 * page or a cardinality out — so only the bodies vary by backend. Sharing
 * the surrounding methods keeps every store's port identical to its
 * callers.
 * </p>
 *
 * <p>
 * A linked collection is a read, so it returns the related domain model
 * exactly as every other read does. The entity stays confined to the
 * store: it is a persistence type, and typing a response on it leaks the
 * schema into the wire contract.
 * </p>
 *
 * {@snippet :
 *
 * LinkReadSideEmitter.addOutputPortReadSide(builder, context, bodies);
 * }
 *
 * @author Malcolm Rozé
 * @see    LinkReadSideBodies
 * @since  0.9.0
 */
public final class LinkReadSideEmitter {

    /**
     * The link port and service method answering which owners a target is
     * linked to — what a read declared on the inverse side of a many-to-many
     * correlates through, on a store that cannot join.
     */
    public static final String OWNER_IDS_LINKED_TO = "ownerIdsLinkedTo";

    /** The target-id parameter that method takes. */
    public static final String TARGET_ID = "targetId";

    /** JavaPoet param name for the framework {@code FindAllQuery} carrier. */
    private static final String QUERY_PARAM = "query";

    private LinkReadSideEmitter() {

        // Not instantiable
    }

    /**
     * Adds the read-side methods the link surface enables.
     *
     * @param builder the output port under construction.
     * @param context the link surface being generated.
     * @param bodies  the store-specific method bodies.
     */
    public static void addOutputPortReadSide(
        final TypeSpec.Builder builder, final LinkStackContext context, final LinkReadSideBodies bodies) {

        final String ownerField = NamingConventions.decapitalize(context.metadata().entitySimpleName());
        final String idParam = ownerField + "Id";
        final String cap = NamingConventions.capitalize(ownerField);
        final TypeName idType = context.metadata().boxedIdType();

        if (context.relationship().find()) {

            final ParameterizedTypeName page
                = ParameterizedTypeName.get(SpringClassNames.FRAMEWORK_PAGE, context.relationship().targetModelType());
            final ParameterizedTypeName query
                = ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, context.relationship().targetModelType());
            builder.addMethod(MethodSpec.methodBuilder("findLinked")
                .addModifiers(Modifier.PUBLIC)
                .returns(page)
                .addParameter(ParameterSpec.builder(idType, idParam).addModifiers(Modifier.FINAL).build())
                .addParameter(ParameterSpec.builder(query, QUERY_PARAM).addModifiers(Modifier.FINAL).build())
                .addStatement(bodies.findLinked())
                .build());
        }

        if (context.relationship().count()) {

            builder.addMethod(MethodSpec.methodBuilder("countBy" + cap + "Id")
                .addModifiers(Modifier.PUBLIC)
                .returns(long.class)
                .addParameter(ParameterSpec.builder(idType, idParam).addModifiers(Modifier.FINAL).build())
                .addStatement(bodies.count())
                .build());
        }

        if (context.relationship().exists()) {

            builder.addMethod(MethodSpec.methodBuilder("existsBy" + cap + "Id")
                .addModifiers(Modifier.PUBLIC)
                .returns(boolean.class)
                .addParameter(ParameterSpec.builder(idType, idParam).addModifiers(Modifier.FINAL).build())
                .addStatement(bodies.exists())
                .build());
        }
    }
}
