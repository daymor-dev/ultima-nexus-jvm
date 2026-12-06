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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;

/**
 * Describes one side (left / right) of a {@code @ManyToMany}
 * join-table association consumed by
 * {@link JoinEntityClassGenerator}.
 *
 * {@snippet :
 *
 * JoinSide left = new JoinSide("Company", companyEntityType, TypeName.get(UUID.class), false);
 * }
 *
 * @param  simpleName the entity simple name (used for field
 *                    and class-name derivation)
 * @param  entityType the entity class name
 * @param  idType     the entity ID type
 * @param  softDelete whether the entity has
 *                    {@code @SoftDelete}
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record JoinSide(String simpleName, ClassName entityType, TypeName idType, boolean softDelete) {}
