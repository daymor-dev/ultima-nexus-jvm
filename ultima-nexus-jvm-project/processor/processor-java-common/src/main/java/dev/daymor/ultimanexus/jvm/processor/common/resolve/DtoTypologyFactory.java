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

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceTypeRef;

/**
 * Builds a {@link DtoTypology} for the CRUD codegen stack from the
 * resolved {@code @GenerateDto} and {@code @DtoNaming} configurations.
 *
 * <p>
 * Branches by mode:
 * </p>
 * <ul>
 * <li>{@link DtoConfig.Mode#NONE} — returns {@link DtoTypology#SAME}
 * (legacy single-type behaviour).</li>
 * <li>{@link DtoConfig.Mode#SINGLE} — one unified {@code {Entity}Dto}
 * record acts as both request and response.</li>
 * <li>{@link DtoConfig.Mode#SPLIT} — distinct request and response
 * records, plus an optional {@code {Entity}PatchRequest} record when
 * the entity declares {@code @Patch} (i.e. {@code patchSurface}
 * is {@code true}).</li>
 * </ul>
 *
 * <p>
 * The DTO package is derived from
 * {@link DtoNamingConfig.Packages#dto()} relative to the source-type
 * package. User-supplied class hatches on {@code @GenerateDto}
 * ({@code request}, {@code response}, {@code patch}, {@code dto},
 * {@code mapper}) override the auto-generated class names when set.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class DtoTypologyFactory {

    /** Suffix for the generated Domain↔Dto MapStruct mapper. */
    private static final String DTO_MAPPER_SUFFIX = "DtoMapper";

    /** Suffix for the generated Domain↔Entity MapStruct mapper. */
    private static final String ENTITY_MAPPER_SUFFIX = "EntityMapper";

    /** Fully qualified name of the framework's {@code Identifiable} marker interface. */
    private static final String IDENTIFIABLE_FQN = "dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable";

    private DtoTypologyFactory() {

        // Not instantiable
    }

    /**
     * Returns the type a reader binds values from: the response type for a
     * client-bound caller that only ever sees the wire contract, the domain
     * type otherwise.
     *
     * <p>
     * Resolves the type configuration from the declaration itself, because a
     * caller asking this question wants the answer, not the typology it is
     * derived from. No PATCH endpoint is in play — a reader never needs a
     * patch-request record.
     * </p>
     *
     * @param  sourceType    the source type
     * @param  sourcePackage the source type's package
     * @param  className     the source type's simple name
     * @param  binding       which side of the contract the reader binds from
     * @return               the type values are read from
     */
    public static ClassName readTypeOf(
        final SourceType sourceType, final String sourcePackage, final String className, final ReadBinding binding) {

        final DtoTypology typology = build(SourceDtoConfigReader.read(sourceType),
            SourceDtoConfigReader.readNaming(sourceType), sourcePackage, className, sourceType, PatchSurface.ABSENT);

        if (binding == ReadBinding.CLIENT) {

            return typology.responseTypeOr(sourceType.className());
        }
        return typology.domainTypeOr(sourceType.className());
    }

    /**
     * Builds the typology for a source type by reading its own
     * {@code @GenerateDto} / {@code @DtoNaming} declarations.
     *
     * <p>
     * The convenience form of {@link #build} for a caller that holds
     * only the source type — a generator that needs the domain type or
     * the entity mapper without also resolving the DTO configuration
     * itself. Resolving it here keeps every caller on one answer rather
     * than re-deriving the naming conventions independently.
     * </p>
     *
     * {@snippet :
     *
     * DtoTypology typology = DtoTypologyFactory.forSource(sourceType, packageName, simpleName);
     *
     * ClassName mapper = typology.entityMapperType();
     * }
     *
     * @param  sourceType    the source type.
     * @param  sourcePackage the source type's package.
     * @param  className     the source type's simple name.
     * @return               the resolved typology, never {@code null}.
     */
    public static
        DtoTypology forSource(final SourceType sourceType, final String sourcePackage, final String className) {

        return build(SourceDtoConfigReader.read(sourceType), SourceDtoConfigReader.readNaming(sourceType),
            sourcePackage, className, sourceType, PatchSurface.ABSENT);
    }

    /**
     * Builds the typology for the given source type and resolved
     * DTO / naming configuration.
     *
     * @param  dtoConfig     the resolved {@code @GenerateDto}
     *                       configuration
     * @param  dtoNaming     the resolved {@code @DtoNaming}
     *                       configuration
     * @param  sourcePackage the source type's package — used as
     *                       the base for the DTO sub-package
     *                       composition
     * @param  className     the source type's simple name
     * @param  sourceType    the source type — used to compute the
     *                       {@link ClassName} for the Domain
     *                       boundary
     * @param  patchSurface  whether a PATCH controller endpoint is
     *                       generated; controls whether SPLIT mode
     *                       emits an {@code {Entity}PatchRequest}
     * @return               {@link DtoTypology#SAME} for NONE
     *                       mode, a SINGLE typology for SINGLE
     *                       mode, a SPLIT typology for SPLIT mode
     */
    public static DtoTypology build(
        final DtoConfig dtoConfig, final DtoNamingConfig dtoNaming, final String sourcePackage, final String className,
        final SourceType sourceType, final PatchSurface patchSurface) {

        return switch (dtoConfig.mode()) {

            case NONE -> DtoTypology.SAME;
            case SINGLE -> buildSingle(dtoConfig, dtoNaming, sourcePackage, className, sourceType);
            case SPLIT -> buildSplit(dtoConfig, dtoNaming, sourcePackage, className, sourceType, patchSurface);
        };
    }

    private static DtoTypology buildSingle(
        final DtoConfig dtoConfig, final DtoNamingConfig dtoNaming, final String sourcePackage, final String className,
        final SourceType sourceType) {

        final String dtoPackage = computeDtoPackage(sourcePackage, dtoNaming.packages().dto());
        final ClassName domainType = resolveDomainType(sourceType, sourcePackage, className, dtoNaming);
        final ClassName dtoType
            = resolveSuppliedOrDefault(dtoConfig.dtoClass(), dtoPackage, className + dtoNaming.suffixes().dto());
        final ClassName dtoMapperType
            = resolveSuppliedOrDefault(dtoConfig.effectiveDtoMapperClass(), dtoPackage, className + DTO_MAPPER_SUFFIX);
        final String entityPackage = computeDtoPackage(sourcePackage, dtoNaming.packages().entity());
        final ClassName entityMapperType = resolveSuppliedOrDefault(dtoConfig.effectiveEntityMapperClass(),
            entityPackage, className + ENTITY_MAPPER_SUFFIX);
        return DtoTypology.single(dtoType, domainType, dtoMapperType, entityMapperType);
    }

    private static DtoTypology buildSplit(
        final DtoConfig dtoConfig, final DtoNamingConfig dtoNaming, final String sourcePackage, final String className,
        final SourceType sourceType, final PatchSurface patchSurface) {

        final String dtoPackage = computeDtoPackage(sourcePackage, dtoNaming.packages().dto());
        final ClassName domainType = resolveDomainType(sourceType, sourcePackage, className, dtoNaming);
        final ClassName requestType = resolveSuppliedOrDefault(dtoConfig.requestClass(), dtoPackage,
            className + dtoNaming.suffixes().request());
        final ClassName responseType = resolveSuppliedOrDefault(dtoConfig.responseClass(), dtoPackage,
            className + dtoNaming.suffixes().response());
        final ClassName patchRequestType;

        if (patchSurface.isPresent()) {

            patchRequestType = resolveSuppliedOrDefault(dtoConfig.patchClass(), dtoPackage,
                className + dtoNaming.suffixes().patch());
        } else {

            patchRequestType = null;
        }
        final ClassName dtoMapperType
            = resolveSuppliedOrDefault(dtoConfig.effectiveDtoMapperClass(), dtoPackage, className + DTO_MAPPER_SUFFIX);
        final String entityPackage = computeDtoPackage(sourcePackage, dtoNaming.packages().entity());
        final ClassName entityMapperType = resolveSuppliedOrDefault(dtoConfig.effectiveEntityMapperClass(),
            entityPackage, className + ENTITY_MAPPER_SUFFIX);
        return DtoTypology.split(requestType, responseType, patchRequestType, domainType, dtoMapperType,
            entityMapperType);
    }

    /**
     * Resolves the application-layer domain type for SINGLE and SPLIT
     * modes. When the source is a plain record that does not already
     * implement {@code Identifiable}, the framework generates a
     * standalone {@code {Source}Model} (in the model sub-package) and
     * binds that as the domain type; otherwise the source type itself
     * is the domain. Both topologies need an {@code Identifiable}-bound
     * domain type for the output ports, so a plain split record gets the
     * same generated model a plain single record does.
     *
     * @param  sourceType    the source type.
     * @param  sourcePackage the source package.
     * @param  className     the source simple name.
     * @param  dtoNaming     the resolved naming configuration.
     * @return               the domain {@link ClassName}.
     */
    private static ClassName resolveDomainType(
        final SourceType sourceType, final String sourcePackage, final String className,
        final DtoNamingConfig dtoNaming) {

        if (usesGeneratedModel(sourceType)) {

            final String modelPackage = computeDtoPackage(sourcePackage, dtoNaming.packages().model());
            return ClassName.get(modelPackage, className + dtoNaming.suffixes().model());
        }
        return sourceType.className();
    }

    /**
     * Returns {@code true} when the framework must generate a
     * standalone {@code {Source}Model} to act as the domain type — the
     * source is a {@code record} that does not already implement
     * {@code Identifiable}, so it cannot itself be bound to the
     * {@code Identifiable}-bounded output ports.
     *
     * @param  sourceType the source type.
     * @return            {@code true} when a generated model is
     *                    required.
     */
    public static boolean usesGeneratedModel(final SourceType sourceType) {

        return SourceKind.resolve(sourceType) == SourceKind.RECORD && !alreadyImplementsIdentifiable(sourceType);
    }

    private static boolean alreadyImplementsIdentifiable(final SourceType sourceType) {

        for (final SourceTypeRef iface: sourceType.interfaces()) {

            if (iface.qualifiedName().startsWith(IDENTIFIABLE_FQN)) {

                return true;
            }
        }

        return false;
    }

    private static String computeDtoPackage(final String sourcePackage, final String dtoSubPackage) {

        if (dtoSubPackage.isEmpty()) {

            return sourcePackage;
        }
        return sourcePackage + '.' + dtoSubPackage;
    }

    private static ClassName resolveSuppliedOrDefault(
        @Nullable final String userClass, final String defaultPackage, final String defaultSimpleName) {

        if (userClass != null && !userClass.isEmpty()) {

            return ClassName.bestGuess(userClass);
        }
        return ClassName.get(defaultPackage, defaultSimpleName);
    }
}
