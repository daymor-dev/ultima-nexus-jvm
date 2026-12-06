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

import com.squareup.javapoet.ClassName;

/**
 * Identity of the class produced by a generator — its target
 * package and all related class names, plus the per-layer
 * type bundle that drives boundary-type selection when
 * {@code @GenerateDto} is enabled.
 *
 * {@snippet :
 *
 * ClassNaming naming = new ClassNaming("com.example", "Company", ClassName.get("com.example", "Company"),
 *     ClassName.get("com.example", "CompanyEntity"), DtoTypology.SAME);
 * }
 *
 * @param  packageName      the package for the generated class
 * @param  entitySimpleName the simple name of the source type
 * @param  sourceTypeName   the source type's class name
 * @param  entityTypeName   the generated entity's class name
 * @param  dtoTypology      the per-layer type bundle;
 *                          {@link DtoTypology#SAME} for the
 *                          legacy NONE mode where all boundary
 *                          types collapse to the entity type
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
public record ClassNaming(
    String packageName, String entitySimpleName, ClassName sourceTypeName, ClassName entityTypeName,
    DtoTypology dtoTypology) {}
