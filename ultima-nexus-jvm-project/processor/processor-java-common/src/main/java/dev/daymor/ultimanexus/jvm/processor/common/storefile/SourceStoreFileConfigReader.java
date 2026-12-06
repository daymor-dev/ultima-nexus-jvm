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

package dev.daymor.ultimanexus.jvm.processor.common.storefile;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.annotation.Dedupe;
import dev.daymor.ultimanexus.jvm.annotation.Derive;
import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.annotation.ImageFormat;
import dev.daymor.ultimanexus.jvm.annotation.ImageRenditions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads {@code @StoreFile} off a language-neutral type.
 *
 * {@snippet :
 *
 * StoreFileConfig config = SourceStoreFileConfigReader.read(sourceType);
 * }
 *
 * @author Malcolm Rozé
 * @see    StoreFileConfig
 * @since  0.9.0
 */
public final class SourceStoreFileConfigReader {

    /** The {@code @StoreFile} annotation FQN. */
    private static final String STORE_FILE_FQN = "dev.daymor.ultimanexus.jvm.annotation.StoreFile";

    /** The container the language generates when {@code @StoreFile} is repeated. */
    private static final String STORE_FILES_FQN = "dev.daymor.ultimanexus.jvm.annotation.StoreFiles";

    /** The container's single attribute, holding the repeated declarations. */
    private static final String VALUE_ATTR = "value";

    /** The {@code name} attribute name. */
    private static final String NAME_ATTR = "name";

    /** The {@code bucket} attribute name. */
    private static final String BUCKET_ATTR = "bucket";

    /** The {@code maxSize} attribute name. */
    private static final String MAX_SIZE_ATTR = "maxSize";

    /** The {@code contentTypes} attribute name. */
    private static final String CONTENT_TYPES_ATTR = "contentTypes";

    /** The {@code disposition} attribute name. */
    private static final String DISPOSITION_ATTR = "disposition";

    /** The {@code single} attribute name. */
    private static final String SINGLE_ATTR = "single";

    /** The {@code derivedFrom} attribute name. */
    private static final String DERIVED_FROM_ATTR = "derivedFrom";

    /** The {@code derivation} attribute name. */
    private static final String DERIVATION_ATTR = "derivation";

    /** The {@code derive} attribute name. */
    private static final String DERIVE_ATTR = "derive";

    /** The {@code dedupe} attribute name. */
    private static final String DEDUPE_ATTR = "dedupe";

    /** The {@code inspectors} attribute name. */
    private static final String INSPECTORS_ATTR = "inspectors";

    /** How many {@code @StoreFile} a type declares when it declares one without repeating it. */
    private static final int ONE_DECLARATION = 1;

    /** The {@code image} attribute name. */
    private static final String IMAGE_ATTR = "image";

    /** The {@code aspect} attribute name of {@code @ImageRenditions}. */
    private static final String ASPECT_ATTR = "aspect";

    /** The {@code sizes} attribute name of {@code @ImageRenditions}. */
    private static final String SIZES_ATTR = "sizes";

    /** The {@code format} attribute name of {@code @ImageRenditions}. */
    private static final String FORMAT_ATTR = "format";

    /** The {@code quality} attribute name of {@code @ImageRenditions}. */
    private static final String QUALITY_ATTR = "quality";

    private SourceStoreFileConfigReader() {

        // Not instantiable
    }

    /**
     * Reads the first file-storage configuration a client uploads to.
     *
     * <p>
     * For a caller that handles one attachment. An entity declaring several is read here as its
     * first uploadable one, which keeps such a caller behaving as it did before attachments could
     * repeat — what it does not do is see the rest, and it never sees an attachment only the server
     * writes. Prefer {@link #readAll(SourceType)}.
     * </p>
     *
     * @param  type the annotated type
     * @return      the resolved config, or {@link StoreFileConfig#disabled()}
     *              when the annotation is absent
     */
    public static StoreFileConfig read(final SourceType type) {

        return readAll(type).firstUploadable();
    }

    /**
     * Reads every file-storage configuration declared on the type, in declaration order.
     *
     * <p>
     * Every spelling is read: one {@code @StoreFile} appears as itself, while two or more are
     * wrapped by the Java compiler into a {@code @StoreFiles} container and reported one by one by the
     * Kotlin one. A reader looking only for the single form finds nothing, or only the first, on a
     * repeated declaration, which would silently disable attachments on exactly the entity that
     * declared two.
     * </p>
     *
     * @param  type the annotated type
     * @return      the declared attachments, or {@link StoreFileConfigs#none()} when none is
     *              declared
     */
    public static StoreFileConfigs readAll(final SourceType type) {

        final List<SourceAnnotation> written = type.annotations()
            .stream()
            .filter(annotation -> STORE_FILE_FQN.equals(annotation.qualifiedName()))
            .toList();

        if (written.size() > ONE_DECLARATION) {

            return new StoreFileConfigs(written.stream().map(SourceStoreFileConfigReader::configFrom).toList());
        }

        return type.annotation(STORE_FILE_FQN)
            .map(single -> StoreFileConfigs.of(configFrom(single)))
            .orElseGet(() -> readContainer(type));
    }

    private static StoreFileConfigs readContainer(final SourceType type) {

        final Optional<SourceAnnotation> container = type.annotation(STORE_FILES_FQN);

        if (container.isEmpty()) {

            return StoreFileConfigs.none();
        }
        final List<StoreFileConfig> declared = new ArrayList<>();

        for (final SourceAnnotation repeated: container.get().annotationArrayValue(VALUE_ATTR)) {

            declared.add(configFrom(repeated));
        }

        return new StoreFileConfigs(declared);
    }

    private static StoreFileConfig configFrom(final SourceAnnotation storeFile) {

        return new StoreFileConfig(true, storeFile.stringValue(NAME_ATTR).orElse(StoreFileConfig.DEFAULT_NAME),
            storeFile.stringValue(BUCKET_ATTR).orElse(""), storeFile.stringValue(MAX_SIZE_ATTR).orElse(""),
            storeFile.stringArrayValue(CONTENT_TYPES_ATTR),
            storeFile.enumValue(DISPOSITION_ATTR)
                .map(constant -> Enum.valueOf(FileDisposition.class, constant))
                .orElse(FileDisposition.AUTO),
            roleFrom(storeFile));
    }

    // The class members are read only when written: a language model may report an unwritten member at
    // its default, and the default of a class member is a placeholder type rather than an absent one.
    private static AttachmentRole roleFrom(final SourceAnnotation storeFile) {

        final String derivation;

        if (storeFile.hasAttribute(DERIVATION_ATTR)) {

            derivation = storeFile.classValue(DERIVATION_ATTR).orElse("");
        } else {

            derivation = "";
        }
        final List<String> inspectors;

        if (storeFile.hasAttribute(INSPECTORS_ATTR)) {

            inspectors = storeFile.classArrayValue(INSPECTORS_ATTR);
        } else {

            inspectors = List.of();
        }

        return new AttachmentRole(storeFile.booleanValue(SINGLE_ATTR).orElse(false),
            storeFile.stringValue(DERIVED_FROM_ATTR).orElse(""), derivation, inspectors, imageFrom(storeFile),
            storeFile.enumValue(DERIVE_ATTR).map(Derive::valueOf).orElse(Derive.ON_UPLOAD),
            storeFile.enumValue(DEDUPE_ATTR).map(Dedupe::valueOf).orElse(Dedupe.NONE));
    }

    // Read only when written, like the class members: a language model may report the unwritten member at
    // its default, an @ImageRenditions listing no size, which is a declaration nobody made. Inside it, an
    // unwritten member reads as absent and takes the default the annotation declares.
    private static ImageRenditionConfig imageFrom(final SourceAnnotation storeFile) {

        if (!storeFile.hasAttribute(IMAGE_ATTR)) {

            return ImageRenditionConfig.absent();
        }

        return storeFile.annotationValue(IMAGE_ATTR)
            .map(image -> ImageRenditionConfig.of(image.stringValue(ASPECT_ATTR).orElse(""),
                image.intArrayValue(SIZES_ATTR),
                image.enumValue(FORMAT_ATTR).map(ImageFormat::valueOf).orElse(ImageFormat.WEBP),
                image.intValue(QUALITY_ATTR).orElse(ImageRenditions.DEFAULT_QUALITY)))
            .orElseGet(ImageRenditionConfig::absent);
    }
}
