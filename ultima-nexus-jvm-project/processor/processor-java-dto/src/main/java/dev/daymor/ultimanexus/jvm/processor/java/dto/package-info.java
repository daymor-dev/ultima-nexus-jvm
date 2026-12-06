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

/**
 * Domain-model impl, DTO record, and MapStruct mapper generation for
 * user-annotated types.
 *
 * <p>
 * When the user's annotated type is an {@code interface} or
 * {@code abstract class}, the runtime needs an instantiable concrete
 * domain class. {@code ModelImplGenerator} emits one alongside the
 * generated entity so the mapper layer has a target it can construct.
 * Records and concrete classes are already instantiable and skip
 * generation.
 * </p>
 *
 * <p>
 * The generated class name and sub-package are controlled by the
 * {@link dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig}
 * resolved from the {@code @DtoNaming} annotation
 * ({@code modelSuffix} and {@code modelPackage}).
 * </p>
 *
 * <p>
 * This module is vendor-neutral: no
 * {@code jakarta.persistence.*}, no
 * {@code org.hibernate.*}, no {@code org.springframework.*}. The
 * generated class is pure domain Java that implements or extends the
 * user's type and exposes record-style fields plus delegating
 * getters.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.java.dto;

import org.jspecify.annotations.NullMarked;
