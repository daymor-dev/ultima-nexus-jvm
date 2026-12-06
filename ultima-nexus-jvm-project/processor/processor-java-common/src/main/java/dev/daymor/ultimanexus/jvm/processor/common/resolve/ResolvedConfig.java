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

import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;

/**
 * Resolved entity configuration values extracted from an
 * {@code @EntityConfig} annotation.
 *
 * <p>
 * Empty strings indicate "not set" — the processor should
 * apply its own defaults (auto-derivation from class name,
 * etc.).
 * </p>
 *
 * @param naming      the resolved naming values
 * @param flags       the resolved persistence flags
 * @param inheritance the resolved inheritance info
 * @param parentFqn   the parent type FQN, or empty
 */
public record ResolvedConfig(
    NamingValues naming, PersistenceFlags flags, InheritanceInfo inheritance, String parentFqn) {

    /** Default configuration — all attributes unset. */
    public static final ResolvedConfig DEFAULTS
        = new ResolvedConfig(NamingValues.EMPTY, PersistenceFlags.NONE, new InheritanceInfo("", "", ""), "");

    /**
     * Returns the table name.
     *
     * @return the table name (empty when unset)
     */
    public String tableName() {

        return naming.tableName();
    }

    /**
     * Returns the entity suffix.
     *
     * @return the entity suffix (empty when unset)
     */
    public String entitySuffix() {

        return naming.entitySuffix();
    }

    /**
     * Returns the target package name.
     *
     * @return the package name (empty when unset)
     */
    public String packageName() {

        return naming.packageName();
    }

    /**
     * Returns whether {@code @Version} is requested.
     *
     * @return the versioned flag
     */
    public boolean versioned() {

        return flags.versioned();
    }

    /**
     * Returns whether auditing is requested.
     *
     * @return the auditable flag
     */
    public boolean auditable() {

        return flags.auditable();
    }

    /**
     * Returns whether {@code @SoftDelete} is requested.
     *
     * @return the soft-delete flag
     */
    public boolean softDelete() {

        return flags.softDelete();
    }

    /**
     * Returns the inheritance strategy name.
     *
     * @return the inheritance strategy (empty when unset)
     */
    public String inheritanceStrategy() {

        return inheritance.strategy();
    }

    /**
     * Returns the discriminator column.
     *
     * @return the discriminator column (empty when unset)
     */
    public String discriminatorColumn() {

        return inheritance.discriminatorColumn();
    }

    /**
     * Returns the discriminator value.
     *
     * @return the discriminator value (empty when unset)
     */
    public String discriminatorValue() {

        return inheritance.discriminatorValue();
    }
}
