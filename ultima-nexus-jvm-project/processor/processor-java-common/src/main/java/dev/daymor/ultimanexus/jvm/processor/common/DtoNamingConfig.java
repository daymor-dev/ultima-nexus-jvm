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
 * Resolved configuration for the {@code @DtoNaming} annotation —
 * suffixes for the generated DTO / model classes and the
 * sub-packages for the generated DTOs, persistence entity, and
 * model-impl class.
 *
 * <p>
 * Cosmetic counterpart of {@link DtoConfig}. Carried separately
 * so each resolved-config record stays focused on a single
 * concern. Composed of two nested records ({@link Suffixes} and
 * {@link Packages}) so each constituent record stays well under
 * the framework's record-component ceiling.
 * </p>
 *
 * <p>
 * Defaults match the {@code @DtoNaming} annotation defaults —
 * production-correct out of the box.
 * </p>
 *
 * {@snippet :
 *
 * DtoNamingConfig naming = SourceDtoConfigReader.readNaming(new JavacSourceType(typeElement));
 *
 * final String dtoSimpleName = "Company" + naming.suffixes().request(); // "CompanyRequest"
 *
 * final String entitySubPackage = naming.packages().entity();           // "persistence"
 * }
 *
 * @param  suffixes the suffixes for the generated DTO / model
 *                  class names
 * @param  packages the sub-packages for the generated DTOs,
 *                  entity, and model impl
 * @author          Malcolm Rozé
 * @see             DtoConfig
 * @since           0.9.0
 */
public record DtoNamingConfig(Suffixes suffixes, Packages packages) {

    /**
     * Default naming configuration — matches the
     * {@code @DtoNaming} annotation defaults. This is the value
     * the resolver returns when {@code @DtoNaming} is absent.
     */
    public static final DtoNamingConfig DEFAULT = new DtoNamingConfig(Suffixes.DEFAULT, Packages.DEFAULT);

    /**
     * Suffixes for the generated DTO / model class names.
     *
     * @param  request  suffix for the generated request DTO
     * @param  response suffix for the generated response DTO
     * @param  patch    suffix for the generated patch DTO
     * @param  dto      suffix for the generated unified DTO
     *                  ({@link DtoConfig.Mode#SINGLE} only)
     * @param  model    suffix for the generated model-impl class
     *                  (interface / abstract-class user types
     *                  only)
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    public record Suffixes(String request, String response, String patch, String dto, String model) {

        /** Default suffixes matching the {@code @DtoNaming} annotation defaults. */
        public static final Suffixes DEFAULT = new Suffixes("Request", "Response", "PatchRequest", "Dto", "Model");
    }

    /**
     * Sub-packages for the generated classes, relative to the
     * user-type package. Empty string means "same package."
     *
     * @param  dto    sub-package for the generated DTOs
     * @param  entity sub-package for the generated persistence
     *                entity
     * @param  model  sub-package for the generated model impl
     *                (empty = same package as the user type)
     * @author        Malcolm Rozé
     * @since         0.9.0
     */
    public record Packages(String dto, String entity, String model) {

        /** Default sub-packages matching the {@code @DtoNaming} annotation defaults. */
        public static final Packages DEFAULT = new Packages("dto", "persistence", "");
    }
}
