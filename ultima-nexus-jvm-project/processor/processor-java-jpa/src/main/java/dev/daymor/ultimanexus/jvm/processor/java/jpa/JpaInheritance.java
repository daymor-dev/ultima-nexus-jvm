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

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.ParentLink;

/**
 * Bundles the JPA inheritance strategy (for the current entity)
 * and the optional parent linkage (when this entity inherits
 * from another).
 *
 * {@snippet :
 *
 * JpaInheritance none = JpaInheritance.NONE;
 *
 * JpaInheritance child = new JpaInheritance(new InheritanceInfo("SINGLE_TABLE", "dtype", "COMPANY"), parentLink);
 * }
 *
 * @param  info   the inheritance info for the current entity
 * @param  parent the parent linkage, or {@code null} when the
 *                entity is standalone
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record JpaInheritance(InheritanceInfo info, @Nullable ParentLink parent) {

    /** No inheritance, no parent. */
    public static final JpaInheritance NONE = new JpaInheritance(InheritanceInfo.NONE, null);

    /**
     * Returns whether this entity has a parent in a JPA
     * inheritance hierarchy.
     *
     * @return {@code true} when the parent link is set
     */
    public boolean hasParent() {

        return parent != null;
    }

    /**
     * Returns the inheritance strategy name.
     *
     * @return the strategy
     */
    public String strategy() {

        return info.strategy();
    }

    /**
     * Returns the discriminator column name.
     *
     * @return the discriminator column
     */
    public String discriminatorColumn() {

        return info.discriminatorColumn();
    }

    /**
     * Returns the discriminator value for child entities.
     *
     * @return the discriminator value
     */
    public String discriminatorValue() {

        return info.discriminatorValue();
    }
}
