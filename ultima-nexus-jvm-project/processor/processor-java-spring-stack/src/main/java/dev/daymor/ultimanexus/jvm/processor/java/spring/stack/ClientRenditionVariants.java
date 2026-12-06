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
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.storefile.ImageRenditionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

/**
 * The variants of an {@code @ImageRenditions} attachment as the generated clients spell them: one enum per
 * attachment, nested in the client, a constant per declared size carrying the variant's wire name.
 *
 * <p>
 * The names are known at compile time — each is the size followed by the format's extension — so a client
 * caller picks a variant from a closed set instead of spelling a string the server may refuse. An attachment
 * derived by an application-supplied derivation names its variants at runtime, so it keeps a free-form
 * {@code String}. The Java and the Kotlin clients nest the enum under the same simple name, which is how one
 * planned parameter type serves both.
 * </p>
 *
 * {@snippet :
 *
 * for (ClientRenditionVariants variants: ClientRenditionVariants.of(storeFiles)) {
 *
 *     builder.addType(variants.javaEnum());
 * }
 * }
 *
 * @param  typeName  the enum's simple name, nested in the client.
 * @param  constants the constants, one per declared size, in declaration order.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
record ClientRenditionVariants(String typeName, List<Constant> constants) {

    /** The name of the member holding a constant's wire name. */
    private static final String WIRE_NAME = "wireName";

    /** The statement answering a constant's wire name. */
    private static final String RETURN_WIRE_NAME = "return $N";

    /** The indentation of a Kotlin enum constant inside the client's class body. */
    private static final String KOTLIN_CONSTANT_INDENT = "        ";

    /**
     * The Kotlin enum, indented for the client's class body.
     *
     * <p>
     * Kept as one template rather than assembled from fragments: the shape of the emitted enum is then
     * readable here exactly as it lands in the client.
     * </p>
     */
    private static final String KOTLIN_ENUM_TEMPLATE = """
                                                           /** The variants the server renders for this attachment. */
                                                           public enum class {type}(public val wireName: String) {
                                                       {constants};

                                                               override fun toString(): String = wireName

                                                               public companion object {

                                                                   /** The variant a wire name names. */
                                                                   public fun fromWireName(wireName: String): {type} =
                                                                       entries.first { it.wireName == wireName }
                                                               }
                                                           }
                                                       """;

    /** The name of the lookup reading a variant back from its wire name. */
    private static final String FROM_WIRE_NAME = "fromWireName";

    /** The prefix of a constant's name, which cannot start with the size's digits. */
    private static final String CONSTANT_PREFIX = "SIZE_";

    /**
     * Canonical constructor copying the constants.
     *
     * @param typeName  the enum's simple name.
     * @param constants the constants.
     */
    ClientRenditionVariants {

        constants = Collections.unmodifiableList(new ArrayList<>(constants));
    }

    /**
     * The variant enums of every enabled image-renditions attachment.
     *
     * @param  storeFiles the entity's attachments.
     * @return            one entry per image-renditions attachment, in declaration order.
     */
    static List<ClientRenditionVariants> of(final StoreFileConfigs storeFiles) {

        final List<ClientRenditionVariants> all = new ArrayList<>();

        for (final StoreFileConfig attachment: storeFiles) {

            of(attachment).ifPresent(all::add);
        }

        return Collections.unmodifiableList(all);
    }

    /**
     * The variant enum of one attachment.
     *
     * @param  attachment the attachment.
     * @return            its enum, or empty when its variants are not known at compile time.
     */
    static Optional<ClientRenditionVariants> of(final StoreFileConfig attachment) {

        if (!attachment.enabled() || !attachment.role().isImageRenditions()) {

            return Optional.empty();
        }
        final ImageRenditionConfig image = attachment.role().image();
        final List<Constant> constants = new ArrayList<>();

        for (final int size: image.sizes()) {

            constants.add(new Constant(CONSTANT_PREFIX + size, image.format().variantName(size)));
        }

        return Optional.of(new ClientRenditionVariants(AttachmentMethodNames.of(attachment).variantType(), constants));
    }

    /**
     * The type a client method's variant parameter is declared with: the enum's simple name, which resolves
     * to the nested type inside either client.
     *
     * @return the type.
     */
    ClassName parameterType() {

        return ClassName.get("", typeName);
    }

    /**
     * The enum as nested in the Java client: each constant carries its wire name, which {@code toString}
     * answers, so the client's path variable renders it, and {@code fromWireName} reads one back.
     *
     * @return the enum type.
     */
    TypeSpec javaEnum() {

        final TypeSpec.Builder builder = TypeSpec.enumBuilder(typeName)
            .addModifiers(Modifier.PUBLIC)
            .addJavadoc("The variants the server renders for this attachment.\n")
            .addField(FieldSpec.builder(String.class, WIRE_NAME, Modifier.PRIVATE, Modifier.FINAL)
                .addJavadoc("The variant's name in the request path.\n")
                .build())
            .addMethod(MethodSpec.constructorBuilder()
                .addParameter(String.class, WIRE_NAME, Modifier.FINAL)
                .addStatement("this.$N = $N", WIRE_NAME, WIRE_NAME)
                .build())
            .addMethod(MethodSpec.methodBuilder(WIRE_NAME)
                .addModifiers(Modifier.PUBLIC)
                .addJavadoc("The variant's name in the request path.\n\n@return the name.\n")
                .returns(String.class)
                .addStatement(RETURN_WIRE_NAME, WIRE_NAME)
                .build())
            .addMethod(MethodSpec.methodBuilder(FROM_WIRE_NAME)
                .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                .addJavadoc("The variant a wire name names.\n\n@param  name the name in the request path.\n"
                    + "@return      the variant.\n@throws IllegalArgumentException when no variant has that name.\n")
                .returns(ClassName.get("", typeName))
                .addParameter(String.class, "name", Modifier.FINAL)
                .beginControlFlow("for (final $L variant: values())", typeName)
                .beginControlFlow("if (variant.$N.equals(name))", WIRE_NAME)
                .addStatement("return variant")
                .endControlFlow()
                .endControlFlow()
                .addStatement("throw new $T($S + name)", IllegalArgumentException.class, "No such variant: ")
                .build())
            .addMethod(MethodSpec.methodBuilder("toString")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(String.class)
                .addStatement(RETURN_WIRE_NAME, WIRE_NAME)
                .build());

        for (final Constant constant: constants) {

            builder.addEnumConstant(constant.name(),
                TypeSpec.anonymousClassBuilder("$S", constant.wireName())
                    .addJavadoc("The {@code $L} rendition.\n", constant.wireName())
                    .build());
        }

        return builder.build();
    }

    /**
     * The enum as nested in the Kotlin client's class body: each constant carries its wire name, which
     * {@code toString} answers, and {@code fromWireName} reads one back.
     *
     * @return the enum's source, indented for a class body.
     */
    String kotlinEnum() {

        final List<String> entries = new ArrayList<>();

        for (final Constant constant: constants) {

            entries.add(KOTLIN_CONSTANT_INDENT + constant.name() + "(\"" + constant.wireName() + "\")");
        }

        return KOTLIN_ENUM_TEMPLATE.replace("{type}", typeName).replace("{constants}", String.join(",\n", entries));
    }

    /**
     * One variant.
     *
     * @param name     the constant's name.
     * @param wireName the variant's name on the wire.
     */
    record Constant(String name, String wireName) {}
}
