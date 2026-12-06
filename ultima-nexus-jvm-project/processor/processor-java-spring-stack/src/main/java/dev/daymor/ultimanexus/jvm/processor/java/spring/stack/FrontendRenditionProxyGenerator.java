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

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

/**
 * Generates the same-origin rendition proxy of a frontend-only application: the route its screens load a
 * record's picture from, answered by reading the rendition from the remote backend through the typed client.
 *
 * <p>
 * A frontend-only application holds its users' sessions but no data: every read goes through the typed
 * client to the backend. Its screens draw a picture as {@code <img src="<api-prefix>/<resource>/{id}/
 * <attachment>/variants/<variant>">}, which the browser fetches itself, from the application's own origin
 * and with the session it holds there — the backend's address, and a credential for it, are the server's
 * alone. This controller serves exactly that address: it checks the variant against the declaration,
 * reads the rendition through the typed client and streams it back, uncached by any shared cache.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile proxy
 *     = new FrontendRenditionProxyGenerator(metadata, "proc.Name", storeFiles, "com.example.frontend").generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendRenditionProxyGenerator {

    /** The generated class's suffix. */
    private static final String SUFFIX = "RenditionProxy";

    /** The annotation member naming a mapping's path or a {@code @Generated} processor. */
    private static final String VALUE = "value";

    /** The typed client's sub-package. */
    private static final String CLIENT_SUBPACKAGE = ".client";

    /** The typed client's suffix. */
    private static final String CLIENT_SUFFIX = "Client";

    /** The transport field. */
    private static final String TRANSPORT = "transport";

    /** The record identifier path variable. */
    private static final String ID = "id";

    /** The variant path variable. */
    private static final String VARIANT = "variant";

    /** The caching a file read by an authorised caller carries: kept by the browser, revalidated, never shared. */
    private static final String NO_CACHE_PRIVATE = "no-cache, private";

    /** The status the backend answers an unknown record or variant with. */
    private static final int NOT_FOUND = 404;

    /**
     * The answer to a picture that does not exist, returned rather than thrown: a thrown status goes through the
     * servlet error dispatch, which a frontend-only application's user interface — mapped at the root — answers
     * with its own page and a 200.
     */
    private static final String NOT_FOUND_RESPONSE = "return $T.notFound().build()";

    /** The entity whose pictures are proxied. */
    private final EntityMetadata metadata;

    /** The canonical processor name for {@code @Generated}. */
    private final String processorName;

    /** The image-renditions attachments, whose variants the screens load. */
    private final List<StoreFileConfig> renditions;

    /** The package the controller is emitted into. */
    private final String packageName;

    /**
     * Creates the generator.
     *
     * @param entity          the entity whose pictures are proxied.
     * @param processor       the canonical processor name for {@code @Generated}.
     * @param storeFiles      the entity's attachments.
     * @param frontendPackage the package the controller is emitted into.
     */
    FrontendRenditionProxyGenerator(
        final EntityMetadata entity, final String processor, final StoreFileConfigs storeFiles,
        final String frontendPackage) {

        this.metadata = entity;
        this.processorName = processor;
        this.renditions = storeFiles.all()
            .stream()
            .filter(attachment -> ClientRenditionVariants.of(attachment).isPresent())
            .toList();
        this.packageName = frontendPackage;
    }

    /**
     * Whether the entity declares a picture the screens load, and so needs the proxy.
     *
     * @return {@code true} when an attachment declares image renditions.
     */
    boolean applies() {

        return !renditions.isEmpty();
    }

    /**
     * Generates the proxy.
     *
     * @return the generated controller.
     */
    JavaFile generate() {

        final TypeSpec.Builder type = TypeSpec.classBuilder(metadata.entitySimpleName() + SUFFIX)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addJavadoc("Serves the pictures of {@code $L} from the remote backend, on this application's origin.\n",
                metadata.entitySimpleName())
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addAnnotation(FrontendClassNames.REST_CONTROLLER)
            // The resource path alone, like every generated REST controller: the application's path
            // configuration mounts each of its @RestControllers under the API prefix.
            .addAnnotation(AnnotationSpec.builder(FrontendClassNames.REQUEST_MAPPING)
                .addMember(VALUE, "$S", metadata.restPath())
                .build())
            .addField(FrontendClassNames.CLIENT_TRANSPORT, TRANSPORT, Modifier.PRIVATE, Modifier.FINAL)
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addJavadoc("Creates the proxy.\n\n@param $N the transport reaching the backend.\n", TRANSPORT)
                .addParameter(FrontendClassNames.CLIENT_TRANSPORT, TRANSPORT, Modifier.FINAL)
                .addStatement("this.$N = $N", TRANSPORT, TRANSPORT)
                .build());

        for (final StoreFileConfig attachment: renditions) {

            type.addMethod(read(attachment));
        }

        return JavaFile.builder(packageName, type.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private MethodSpec read(final StoreFileConfig attachment) {

        final ClassName client
            = ClassName.get(metadata.packageName() + CLIENT_SUBPACKAGE, metadata.entitySimpleName() + CLIENT_SUFFIX);
        final ClassName variantType = client.nestedClass(AttachmentMethodNames.of(attachment).variantType());

        return MethodSpec.methodBuilder(attachment.name() + "Variant")
            .addModifiers(Modifier.PUBLIC)
            .addJavadoc("Streams one rendition of the record's {@code $L}.\n\n@param  $N the record.\n"
                + "@param  $N the variant's name.\n@return the rendition.\n", attachment.name(), ID, VARIANT)
            .addAnnotation(AnnotationSpec.builder(FrontendClassNames.GET_MAPPING)
                .addMember(VALUE, "$S", "/{" + ID + "}/" + attachment.name() + "/variants/{" + VARIANT + "}")
                .build())
            .returns(ParameterizedTypeName.get(FrontendClassNames.RESPONSE_ENTITY,
                FrontendClassNames.STREAMING_RESPONSE_BODY))
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID, Modifier.FINAL)
                .addAnnotation(FrontendClassNames.PATH_VARIABLE)
                .build())
            .addParameter(ParameterSpec.builder(String.class, VARIANT, Modifier.FINAL)
                .addAnnotation(FrontendClassNames.PATH_VARIABLE)
                .build())
            .addStatement("final $T chosen", variantType)
            .beginControlFlow("try")
            .addStatement("chosen = $T.fromWireName($N)", variantType, VARIANT)
            .nextControlFlow("catch (final $T unknown)", IllegalArgumentException.class)
            .addStatement(NOT_FOUND_RESPONSE, FrontendClassNames.RESPONSE_ENTITY)
            .endControlFlow()
            .addStatement("final $T file", FrontendClassNames.CLIENT_FILE)
            .beginControlFlow("try")
            .addStatement("file = new $T($N).$L($N, chosen)", client, TRANSPORT,
                AttachmentMethodNames.of(attachment).downloadVariant(), ID)
            .nextControlFlow("catch (final $T refused)", FrontendClassNames.CLIENT_EXCEPTION)
            .beginControlFlow("if (refused.status() != null && refused.status() == $L)", NOT_FOUND)
            .addStatement(NOT_FOUND_RESPONSE, FrontendClassNames.RESPONSE_ENTITY)
            .endControlFlow()
            .addStatement("return $T.status($T.BAD_GATEWAY).build()", FrontendClassNames.RESPONSE_ENTITY,
                FrontendClassNames.HTTP_STATUS)
            .endControlFlow()
            // A record without a picture is answered 204 by the API; the page's image then fails quietly, with no
            // failed request to log for each row of a list.
            .beginControlFlow("if (file.size() == 0)")
            .addStatement("return $T.noContent().build()", FrontendClassNames.RESPONSE_ENTITY)
            .endControlFlow()
            .addStatement(
                "return $T.ok()\n    .contentType($T.parseMediaType(file.contentType()))\n"
                    + "    .header($T.CACHE_CONTROL, $S)\n    .body(out -> {\n        try (file) {\n"
                    + "            file.content().transferTo(out);\n        }\n    })",
                FrontendClassNames.RESPONSE_ENTITY, FrontendClassNames.MEDIA_TYPE, FrontendClassNames.HTTP_HEADERS,
                NO_CACHE_PRIVATE)
            .build();
    }
}
