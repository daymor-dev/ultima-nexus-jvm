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

import org.jspecify.annotations.Nullable;

/**
 * Bundles the two type-hierarchy concerns of an entity — the
 * user-supplied base type the generated class extends or
 * implements, and the inheritance parent it descends from.
 *
 * <p>
 * Grouping these two related fields into one sub-record keeps
 * {@link EntityMetadata} within the seven-component ceiling while
 * leaving room for the DTO-context slot.
 * </p>
 *
 * {@snippet :
 *
 * TypeHierarchy standalone = TypeHierarchy.NONE;
 *
 * TypeHierarchy withBase
 *     = new TypeHierarchy(new BaseTypeInfo(ClassName.get("com.example", "Auditable"), true, List.of()), null);
 * }
 *
 * @param  baseTypeInfo the user-supplied base type (see
 *                      {@link BaseTypeInfo#NONE} when absent)
 * @param  parent       the inheritance parent link, or
 *                      {@code null} for standalone entities
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
public record TypeHierarchy(BaseTypeInfo baseTypeInfo, @Nullable ParentLink parent) {

    /** Standalone hierarchy — no base type and no parent. */
    public static final TypeHierarchy NONE = new TypeHierarchy(BaseTypeInfo.NONE, null);

    /**
     * Returns whether this entity is a child in an inheritance
     * hierarchy.
     *
     * @return {@code true} when a parent link is set
     */
    public boolean hasParent() {

        return parent != null;
    }
}
