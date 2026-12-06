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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig.UserSuppliedClasses;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads the DTO-generation annotations off a language-neutral declaration.
 *
 * <p>
 * A declaration carrying no {@code @GenerateDto} resolves to
 * {@link DtoConfig#DEFAULT}, and one carrying no {@code @DtoNaming} to
 * {@link DtoNamingConfig#DEFAULT}, so an unannotated type still yields a
 * usable configuration.
 * </p>
 *
 * {@snippet :
 *
 * DtoConfig config = SourceDtoConfigReader.read(sourceType);
 *
 * DtoNamingConfig naming = SourceDtoConfigReader.readNaming(sourceType);
 * }
 *
 * @author Malcolm Rozé
 * @see    DtoConfig
 * @since  0.9.0
 */
public final class SourceDtoConfigReader {

    /** The fully qualified name of the {@code @GenerateDto} annotation. */
    private static final String GENERATE_DTO_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateDto";

    /** The fully qualified name of the {@code @DtoNaming} annotation. */
    private static final String DTO_NAMING_FQN = "dev.daymor.ultimanexus.jvm.annotation.DtoNaming";

    /** The {@code mode} attribute name. */
    private static final String MODE_ATTR = "mode";

    /** The {@code request} attribute name. */
    private static final String REQUEST_ATTR = "request";

    /** The {@code response} attribute name. */
    private static final String RESPONSE_ATTR = "response";

    /** The {@code patch} attribute name. */
    private static final String PATCH_ATTR = "patch";

    /** The {@code dto} attribute name. */
    private static final String DTO_ATTR = "dto";

    /** The {@code mapper} attribute name. */
    private static final String MAPPER_ATTR = "mapper";

    /** The {@code dtoMapper} attribute name. */
    private static final String DTO_MAPPER_ATTR = "dtoMapper";

    /** The {@code entityMapper} attribute name. */
    private static final String ENTITY_MAPPER_ATTR = "entityMapper";

    /** The {@code validationGroups} attribute name. */
    private static final String VALIDATION_GROUPS_ATTR = "validationGroups";

    /** The {@code createGroups} attribute name. */
    private static final String CREATE_GROUPS_ATTR = "createGroups";

    /** The {@code replaceGroups} attribute name. */
    private static final String REPLACE_GROUPS_ATTR = "replaceGroups";

    /** The {@code requestSuffix} attribute name. */
    private static final String REQUEST_SUFFIX_ATTR = "requestSuffix";

    /** The {@code responseSuffix} attribute name. */
    private static final String RESPONSE_SUFFIX_ATTR = "responseSuffix";

    /** The {@code patchSuffix} attribute name. */
    private static final String PATCH_SUFFIX_ATTR = "patchSuffix";

    /** The {@code dtoSuffix} attribute name. */
    private static final String DTO_SUFFIX_ATTR = "dtoSuffix";

    /** The {@code modelSuffix} attribute name. */
    private static final String MODEL_SUFFIX_ATTR = "modelSuffix";

    /** The {@code dtoPackage} attribute name. */
    private static final String DTO_PACKAGE_ATTR = "dtoPackage";

    /** The {@code entityPackage} attribute name. */
    private static final String ENTITY_PACKAGE_ATTR = "entityPackage";

    /** The {@code modelPackage} attribute name. */
    private static final String MODEL_PACKAGE_ATTR = "modelPackage";

    /** The primitive void type name a user-class attribute defaults to. */
    private static final String PRIMITIVE_VOID = "void";

    /** The boxed void type name a user-class attribute defaults to. */
    private static final String BOXED_VOID = "java.lang.Void";

    private SourceDtoConfigReader() {

        // Not instantiable
    }

    /**
     * Reads the {@code @GenerateDto} configuration from a language-neutral
     * declaration.
     *
     * {@snippet :
     *
     * DtoConfig config = SourceDtoConfigReader.read(sourceType);
     * }
     *
     * @param  sourceType the annotated declaration.
     * @return            the resolved config, or {@link DtoConfig#DEFAULT}
     *                    when {@code @GenerateDto} is absent.
     */
    public static DtoConfig read(final SourceType sourceType) {

        if (!SourceAnnotations.hasAnnotation(sourceType, GENERATE_DTO_FQN)) {

            return DtoConfig.DEFAULT;
        }
        final UserSuppliedClasses userClasses = new UserSuppliedClasses(readUserClass(sourceType, REQUEST_ATTR),
            readUserClass(sourceType, RESPONSE_ATTR), readUserClass(sourceType, PATCH_ATTR),
            readUserClass(sourceType, DTO_ATTR), readUserClass(sourceType, MAPPER_ATTR),
            readUserClass(sourceType, DTO_MAPPER_ATTR), readUserClass(sourceType, ENTITY_MAPPER_ATTR));
        return new DtoConfig(readMode(sourceType), userClasses, readValidationGroups(sourceType));
    }

    private static ValidationGroupsConfig readValidationGroups(final SourceType sourceType) {

        return new ValidationGroupsConfig(
            SourceAnnotations.readClassArray(sourceType, GENERATE_DTO_FQN, VALIDATION_GROUPS_ATTR),
            SourceAnnotations.readClassArray(sourceType, GENERATE_DTO_FQN, CREATE_GROUPS_ATTR),
            SourceAnnotations.readClassArray(sourceType, GENERATE_DTO_FQN, REPLACE_GROUPS_ATTR));
    }

    /**
     * Reads the {@code @DtoNaming} configuration from a language-neutral
     * declaration.
     *
     * {@snippet :
     *
     * DtoNamingConfig naming = SourceDtoConfigReader.readNaming(sourceType);
     * }
     *
     * @param  sourceType the annotated declaration.
     * @return            the resolved naming config, or
     *                    {@link DtoNamingConfig#DEFAULT} when
     *                    {@code @DtoNaming} is absent.
     */
    public static DtoNamingConfig readNaming(final SourceType sourceType) {

        if (!SourceAnnotations.hasAnnotation(sourceType, DTO_NAMING_FQN)) {

            return DtoNamingConfig.DEFAULT;
        }
        final DtoNamingConfig.Suffixes suffixes = new DtoNamingConfig.Suffixes(
            readSuffix(sourceType, REQUEST_SUFFIX_ATTR, DtoNamingConfig.Suffixes.DEFAULT.request()),
            readSuffix(sourceType, RESPONSE_SUFFIX_ATTR, DtoNamingConfig.Suffixes.DEFAULT.response()),
            readSuffix(sourceType, PATCH_SUFFIX_ATTR, DtoNamingConfig.Suffixes.DEFAULT.patch()),
            readSuffix(sourceType, DTO_SUFFIX_ATTR, DtoNamingConfig.Suffixes.DEFAULT.dto()),
            readSuffix(sourceType, MODEL_SUFFIX_ATTR, DtoNamingConfig.Suffixes.DEFAULT.model()));
        final DtoNamingConfig.Packages packages = new DtoNamingConfig.Packages(
            readPackage(sourceType, DTO_PACKAGE_ATTR, DtoNamingConfig.Packages.DEFAULT.dto()),
            readPackage(sourceType, ENTITY_PACKAGE_ATTR, DtoNamingConfig.Packages.DEFAULT.entity()),
            readPackage(sourceType, MODEL_PACKAGE_ATTR, DtoNamingConfig.Packages.DEFAULT.model()));
        return new DtoNamingConfig(suffixes, packages);
    }

    private static DtoConfig.Mode readMode(final SourceType sourceType) {

        final String raw = SourceAnnotations.readEnum(sourceType, GENERATE_DTO_FQN, MODE_ATTR);

        if (raw.isEmpty()) {

            return DtoConfig.DEFAULT.mode();
        }
        return DtoConfig.Mode.valueOf(raw);
    }

    private static String readUserClass(final SourceType sourceType, final String attribute) {

        final String raw = SourceAnnotations.readClass(sourceType, GENERATE_DTO_FQN, attribute);

        if (raw.isEmpty() || PRIMITIVE_VOID.equals(raw) || BOXED_VOID.equals(raw)) {

            return "";
        }
        return raw;
    }

    private static String readSuffix(final SourceType sourceType, final String attribute, final String defaultValue) {

        final String raw = SourceAnnotations.readString(sourceType, DTO_NAMING_FQN, attribute);

        if (raw.isEmpty()) {

            return defaultValue;
        }
        return raw;
    }

    private static String readPackage(final SourceType sourceType, final String attribute, final String defaultValue) {

        if (!SourceAnnotations.hasExplicitAttribute(sourceType, DTO_NAMING_FQN, attribute)) {

            return defaultValue;
        }
        return SourceAnnotations.readString(sourceType, DTO_NAMING_FQN, attribute);
    }
}
