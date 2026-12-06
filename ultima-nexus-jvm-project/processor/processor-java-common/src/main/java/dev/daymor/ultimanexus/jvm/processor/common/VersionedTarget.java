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
 * A versioned entity that a relationship reaches, directly or through the relationships of the entities in between.
 *
 * <p>
 * A mapper that converts an entity also converts, through MapStruct's nested conversions, every entity reachable from
 * it. A versioned one in that reach needs a conversion of its own, because its {@code version} has no counterpart on
 * the other side of the nested mapping.
 * </p>
 *
 * {@snippet :
 *
 * VersionedTarget tag = new VersionedTarget(tagSource, tagEntity, tagModel);
 * }
 *
 * @param  sourceType the user-declared source type of the versioned entity.
 * @param  entityType the generated entity class.
 * @param  modelType  the domain model the entity maps to; the entity itself when it generates no distinct model.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record VersionedTarget(ClassName sourceType, ClassName entityType, ClassName modelType) {}
