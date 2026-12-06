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

package dev.daymor.ultimanexus.jvm.processor.common;

/**
 * Resolved configuration for the {@code @GenerateDto} annotation —
 * topology mode, user-supplied class hatches, and validation
 * groups.
 *
 * <p>
 * Naming and packaging are carried separately on
 * {@link DtoNamingConfig}, mirroring the annotation split (each
 * record stays at or near the framework's 7-component ceiling and
 * each carries a single concern). The user-supplied class hatches
 * are grouped under {@link UserSuppliedClasses} and the per-operation
 * validation groups under {@link ValidationGroupsConfig}, so this record
 * itself stays at three components.
 * </p>
 *
 * <p>
 * Lives in {@code processor-java-common} so every downstream
 * generator (entity, DTO, mapper, controller, adapter, service)
 * shares the same resolver and config shape.
 * </p>
 *
 * {@snippet :
 *
 * DtoConfig config = SourceDtoConfigReader.read(new JavacSourceType(typeElement));
 *
 * if (config.mode() == DtoConfig.Mode.NONE) {
 *
 *     // skip DTO codegen — entity flows through every layer
 * }
 * }
 *
 * @param  mode             the DTO topology mode
 * @param  userClasses      the user-supplied class hatches
 * @param  validationGroups the request-body validation groups, per
 *                          write operation
 * @author                  Malcolm Rozé
 * @see                     DtoNamingConfig
 * @since                   0.9.0
 */
public record DtoConfig(Mode mode, UserSuppliedClasses userClasses, ValidationGroupsConfig validationGroups) {

    /**
     * Default configuration — {@link Mode#SPLIT}, no user-supplied
     * class hatches, no validation groups. This is the value the
     * resolver returns when {@code @GenerateDto} is absent.
     */
    public static final DtoConfig DEFAULT
        = new DtoConfig(Mode.SPLIT, UserSuppliedClasses.NONE, ValidationGroupsConfig.NONE);

    /**
     * The user-supplied request DTO FQN, or empty for
     * auto-generated.
     *
     * @return the user-supplied request DTO FQN
     */
    public String requestClass() {

        return userClasses.request();
    }

    /**
     * The user-supplied response DTO FQN, or empty for
     * auto-generated.
     *
     * @return the user-supplied response DTO FQN
     */
    public String responseClass() {

        return userClasses.response();
    }

    /**
     * The user-supplied patch request DTO FQN, or empty for
     * auto-generated.
     *
     * @return the user-supplied patch DTO FQN
     */
    public String patchClass() {

        return userClasses.patch();
    }

    /**
     * The user-supplied unified DTO FQN ({@link Mode#SINGLE}
     * only), or empty for auto-generated.
     *
     * @return the user-supplied unified DTO FQN
     */
    public String dtoClass() {

        return userClasses.dto();
    }

    /**
     * The user-supplied combined Domain↔DTO + Domain↔Entity
     * mapper FQN, or empty for auto-generated.
     *
     * @return the user-supplied combined mapper FQN
     */
    public String mapperClass() {

        return userClasses.mapper();
    }

    /**
     * The user-supplied Domain↔DTO-only mapper FQN, or empty
     * for auto-generated. Ignored when {@link #mapperClass()}
     * is non-empty.
     *
     * @return the user-supplied Domain↔DTO mapper FQN
     */
    public String dtoMapperClass() {

        return userClasses.dtoMapper();
    }

    /**
     * The user-supplied Domain↔Entity-only mapper FQN, or empty
     * for auto-generated. Ignored when {@link #mapperClass()}
     * is non-empty.
     *
     * @return the user-supplied Domain↔Entity mapper FQN
     */
    public String entityMapperClass() {

        return userClasses.entityMapper();
    }

    /**
     * Resolves the effective Domain↔DTO mapper FQN, honouring the
     * precedence rule: combined {@code mapper} wins over split
     * {@code dtoMapper}.
     *
     * @return the effective Domain↔DTO mapper FQN, or empty when
     *         neither is set
     */
    public String effectiveDtoMapperClass() {

        if (!userClasses.mapper().isEmpty()) {

            return userClasses.mapper();
        }
        return userClasses.dtoMapper();
    }

    /**
     * Resolves the effective Domain↔Entity mapper FQN, honouring
     * the precedence rule: combined {@code mapper} wins over split
     * {@code entityMapper}.
     *
     * @return the effective Domain↔Entity mapper FQN, or empty when
     *         neither is set
     */
    public String effectiveEntityMapperClass() {

        if (!userClasses.mapper().isEmpty()) {

            return userClasses.mapper();
        }
        return userClasses.entityMapper();
    }

    /**
     * Topology selector — mirrors
     * {@code dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode}
     * in the processor-side type system. Kept as an internal enum
     * (rather than a direct reference to the source annotation
     * type) so processor-side code never touches the annotation
     * classes' enum constants by reflection.
     */
    public enum Mode {

        /**
         * Entity flows through every layer — no DTOs, no mappers
         * generated. Preserves the framework's pre-0.5.0
         * behaviour.
         */
        NONE,

        /**
         * One unified {@code {Entity}Dto} record acts as both
         * request and response. Two mappers generated: Domain↔Entity
         * and Domain↔Dto.
         */
        SINGLE,

        /**
         * Split request / response / patch request DTOs.
         * Two mappers generated: Domain↔Entity and Domain↔DTOs.
         * Recommended for production REST APIs and the default
         * for the zero-annotation baseline.
         */
        SPLIT
    }

    /**
     * Bundle of user-supplied class hatches from
     * {@code @GenerateDto}. Each component carries an empty string
     * when the corresponding annotation attribute is left at its
     * default {@code void.class}.
     *
     * <p>
     * The {@link #mapper()} attribute is mutually exclusive with
     * {@link #dtoMapper()} / {@link #entityMapper()}: when
     * {@code mapper} is non-empty the two split attributes are
     * ignored. The resolver emits a warning when the user sets
     * both.
     * </p>
     *
     * @param  request      the user-supplied request DTO FQN, or
     *                      empty
     * @param  response     the user-supplied response DTO FQN, or
     *                      empty
     * @param  patch        the user-supplied patch DTO FQN, or
     *                      empty
     * @param  dto          the user-supplied unified DTO FQN, or
     *                      empty
     * @param  mapper       the user-supplied combined mapper FQN
     *                      ({@code Domain↔DTO + Domain↔Entity}), or
     *                      empty
     * @param  dtoMapper    the user-supplied Domain↔DTO mapper FQN,
     *                      or empty
     * @param  entityMapper the user-supplied Domain↔Entity mapper
     *                      FQN, or empty
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record UserSuppliedClasses(
        String request, String response, String patch, String dto, String mapper, String dtoMapper,
        String entityMapper) {

        /** The empty bundle — every component is the empty string. */
        public static final UserSuppliedClasses NONE = new UserSuppliedClasses("", "", "", "", "", "", "");
    }
}
