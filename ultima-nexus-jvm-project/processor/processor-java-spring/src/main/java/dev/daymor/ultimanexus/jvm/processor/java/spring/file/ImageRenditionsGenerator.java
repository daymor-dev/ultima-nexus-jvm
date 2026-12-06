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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.ImageRenditionConfig;

/**
 * Generates the derivation of an attachment declaring {@code image = @ImageRenditions(…)}.
 *
 * <p>
 * The generated class is a bean implementing {@code FileDerivation}, so the attachment service of the
 * source injects and calls it exactly as it would a hand-written derivation, on both stacks. It holds the
 * declared rendition set as its {@code SPEC} constant and hands every upload to the deployment's
 * {@code ImageRenditionPort}, encoded at the quality
 * {@code ultima-nexus.file.image.renditions.<entity>.<attachment>.quality} configures — the declared one
 * when the deployment sets none. It also publishes the name of each rendition as a constant —
 * {@code VARIANT_144 = "144.webp"} — so a screen, a client or a test addresses
 * {@code …/variants/144.webp} without spelling the name out.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile renditions = new ImageRenditionsGenerator(ClassName.get("com.example", "AlbumCoverImageRenditions"),
 *     attachment.role().image(), processorName, "Album", "coverRendition").generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    AttachmentShape
 * @since  0.9.0
 */
public final class ImageRenditionsGenerator {

    /** The suffix of a generated image-renditions class, after the attachment's type-name stem. */
    public static final String SUFFIX = "ImageRenditions";

    /** The name of the constant holding the rendition set. */
    public static final String SPEC_CONSTANT = "SPEC";

    /** The prefix of the constant naming one rendition, before its size. */
    private static final String VARIANT_PREFIX = "VARIANT_";

    /** The field the image renderer is injected as. */
    private static final String PORT_FIELD = "imageRenditionPort";

    /** The derivation's parameter. */
    private static final String SOURCE_PARAM = "source";

    /** The annotation member carrying an annotation's value. */
    private static final String VALUE_MEMBER = "value";

    /** The quality constructor parameter, bound from the deployment's configuration. */
    private static final String QUALITY_PARAM = "quality";

    /** The field holding the set as the deployment encodes it. */
    private static final String SPEC_FIELD = "spec";

    /** The property prefix a rendition set's quality is configured under. */
    private static final String QUALITY_PROPERTY_PREFIX = "ultima-nexus.file.image.renditions.";

    /** The generated class. */
    private final ClassName type;

    /** The declared rendition set. */
    private final ImageRenditionConfig image;

    /** The processor name written to {@code @Generated}. */
    private final String processorName;

    /** The property the deployment sets the encoding quality under. */
    private final String qualityProperty;

    /**
     * Creates the generator.
     *
     * @param type          the class to generate.
     * @param image         the declared rendition set; validated beforehand.
     * @param processorName the processor name written to {@code @Generated}.
     * @param entity        the owning entity's simple name, which names the quality property.
     * @param attachment    the rendition attachment's name, which names the quality property.
     */
    public ImageRenditionsGenerator(
        final ClassName type, final ImageRenditionConfig image, final String processorName, final String entity,
        final String attachment) {

        this.type = type;
        this.image = image;
        this.processorName = processorName;
        this.qualityProperty = QUALITY_PROPERTY_PREFIX
            + NamingConventions.toKebabCase(entity)
            + '.'
            + NamingConventions.toKebabCase(attachment)
            + ".quality";
    }

    /**
     * The name of the constant a generated image-renditions class publishes for the rendition of a size.
     *
     * {@snippet :
     *
     * String constant = ImageRenditionsGenerator.variantConstant(144); // "VARIANT_144"
     * }
     *
     * @param  size the rendition's size.
     * @return      the constant's name.
     */
    public static String variantConstant(final int size) {

        return VARIANT_PREFIX + size;
    }

    /**
     * Generates the derivation.
     *
     * @return the generated Java file.
     */
    public JavaFile generate() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder(type.simpleName())
            .addModifiers(Modifier.PUBLIC)
            .addSuperinterface(SpringFileClassNames.FILE_DERIVATION)
            .addAnnotation(SpringFileClassNames.COMPONENT)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE_MEMBER, "$S", processorName)
                .build())
            .addJavadoc("Renders the image renditions its attachment declares, through the deployment's image "
                + "renderer.\n");

        for (final int size: image.sizes()) {

            builder.addField(
                FieldSpec.builder(String.class, variantConstant(size), Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL)
                    .addJavadoc("The variant the $L-pixel rendition is stored and read under.\n", size)
                    .initializer("$S", image.format().variantName(size))
                    .build());
        }
        builder.addField(FieldSpec
            .builder(SpringFileClassNames.IMAGE_RENDITION_SPEC, SPEC_CONSTANT, Modifier.PUBLIC, Modifier.STATIC,
                Modifier.FINAL)
            .addJavadoc("The rendition set as declared: aspect, sizes, format and the default quality.\n")
            .initializer(specInitializer())
            .build());
        builder.addField(SpringFileClassNames.IMAGE_RENDITION_PORT, PORT_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .addField(SpringFileClassNames.IMAGE_RENDITION_SPEC, SPEC_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .addMethod(MethodSpec.constructorBuilder()
                .addModifiers(Modifier.PUBLIC)
                .addParameter(ParameterSpec.builder(SpringFileClassNames.IMAGE_RENDITION_PORT, PORT_FIELD)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addParameter(ParameterSpec.builder(int.class, QUALITY_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .addAnnotation(AnnotationSpec.builder(SpringFileClassNames.SPRING_VALUE)
                        .addMember(VALUE_MEMBER, "$S", "${" + qualityProperty + ":" + image.quality() + "}")
                        .build())
                    .build())
                .addStatement("this.$N = $N", PORT_FIELD, PORT_FIELD)
                .addStatement("this.$N = $N.withQuality($N)", SPEC_FIELD, SPEC_CONSTANT, QUALITY_PARAM)
                .build())
            .addMethod(MethodSpec.methodBuilder("derive")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ParameterizedTypeName.get(ClassName.get(List.class), SpringFileClassNames.DERIVED_FILE))
                .addParameter(ParameterSpec.builder(SpringFileClassNames.UPLOADED_FILE, SOURCE_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
                .addStatement("return $N.render($N, $N)", PORT_FIELD, SOURCE_PARAM, SPEC_FIELD)
                .build());

        return JavaFile.builder(type.packageName(), builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private CodeBlock specInitializer() {

        final CodeBlock.Builder sizes = CodeBlock.builder();

        for (final int size: image.sizes()) {

            sizes.add(", $L", size);
        }

        return CodeBlock.of("$T.of($S, $T.$L, $L$L)", SpringFileClassNames.IMAGE_RENDITION_SPEC, image.aspect(),
            ClassName.get(ImageFormat.class), image.format().name(), image.quality(), sizes.build());
    }
}
