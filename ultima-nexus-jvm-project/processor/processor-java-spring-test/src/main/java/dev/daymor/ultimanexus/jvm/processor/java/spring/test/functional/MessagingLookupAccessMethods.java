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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Emits the {@code FTMessagingBusinessKeyTest} hooks of a generated messaging functional test, servlet and reactive:
 * the reply destination and the request payloads naming the key the save payload persists and a key no row holds.
 *
 * <p>
 * The suite applies when the messaging surface carries the lookup (the entity declares a business key and the surface
 * is not scoped away from {@code FIND_BY_ID}), carries the save the suite seeds its row with, and the key is one the
 * generated save payload writes with a value the suite can reproduce.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    MessagingSuiteGates
 * @since  0.9.0
 */
final class MessagingLookupAccessMethods {

    /** The suite the generated test mixes in. */
    private static final ClassName SUITE
        = ClassName.get(SpringTestClassNames.FT_MESSAGING_PKG, "FTMessagingBusinessKeyTest");

    /** The test binder output the replies are read from. */
    private static final ClassName OUTPUT_DESTINATION
        = ClassName.get(SpringTestClassNames.TEST_BINDER_PKG, "OutputDestination");

    /** The lookup function's operation suffix. */
    private static final String LOOKUP = "FindByBusinessKey";

    /** The reply destination field. */
    private static final String OUTPUT_FIELD = "output";

    private MessagingLookupAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns whether the lookup suite applies to the entity.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the lookup suite is mixed in
     */
    static boolean applies(final EntityMetadata metadata) {

        return metadata.adapterPlan().hasRelationalStore()
            && metadata.operations().exposesSave()
            && metadata.adapterPlan().carriesMessagingOperation(CrudOperation.SAVE)
            && metadata.adapterPlan().carriesMessagingOperation(CrudOperation.FIND_BY_ID)
            && BusinessKeyAccessMethods.reproducible(metadata);
    }

    /**
     * Returns the suite to mix into the generated test.
     *
     * @param  metadata the entity metadata
     * @return          the suite, or nothing when the lookup suite does not apply
     */
    static List<ClassName> mixins(final EntityMetadata metadata) {

        if (applies(metadata)) {

            return List.of(SUITE);
        }
        return List.of();
    }

    /**
     * Returns the name of the lookup function the suite binds.
     *
     * @param  prefix the decapitalized entity name
     * @return        the function name
     */
    static String consumerName(final String prefix) {

        return prefix + LOOKUP;
    }

    /**
     * Adds the reply destination and the request payload hooks.
     *
     * @param typeBuilder the generated test class
     * @param metadata    the entity metadata, to which the suite applies
     */
    static void addAll(final TypeSpec.Builder typeBuilder, final EntityMetadata metadata) {

        typeBuilder.addField(FieldSpec.builder(OUTPUT_DESTINATION, OUTPUT_FIELD, Modifier.PRIVATE)
            .addAnnotation(SpringTestClassNames.AUTOWIRED)
            .build());
        typeBuilder.addMethod(MethodSpec.methodBuilder("getOutput")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(OUTPUT_DESTINATION)
            .addStatement("return $N", OUTPUT_FIELD)
            .build());
        typeBuilder
            .addMethod(payload("getBusinessKeyRequestPayload", BusinessKeyAccessMethods.keyPayload(metadata, false)));
        typeBuilder.addMethod(
            payload("getAbsentBusinessKeyRequestPayload", BusinessKeyAccessMethods.keyPayload(metadata, true)));
    }

    private static MethodSpec payload(final String methodName, final String json) {

        return MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(String.class)
            .addStatement("return $S", json)
            .build();
    }
}
