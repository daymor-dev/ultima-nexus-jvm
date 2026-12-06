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
 * JPA inheritance-strategy configuration for a generated
 * entity.
 *
 * <p>
 * Describes the inheritance strategy for the current entity
 * (when it is the inheritance root) and the discriminator
 * column / value used by the persistence backend to distinguish
 * child rows. Parent linkage (what the current entity inherits
 * from) is carried separately by {@link ParentLink}.
 * </p>
 *
 * {@snippet :
 *
 * InheritanceInfo none = InheritanceInfo.NONE;
 *
 * InheritanceInfo single = new InheritanceInfo("SINGLE_TABLE", "dtype", "COMPANY");
 * }
 *
 * @param  strategy            the inheritance strategy
 *                             ({@code "NONE"},
 *                             {@code "SINGLE_TABLE"},
 *                             {@code "JOINED"},
 *                             {@code "TABLE_PER_CLASS"},
 *                             {@code "MAPPED_SUPERCLASS"})
 * @param  discriminatorColumn the discriminator column name
 * @param  discriminatorValue  the discriminator value for
 *                             child entities
 * @author                     Malcolm Rozé
 * @since                      0.9.0
 */
public record InheritanceInfo(String strategy, String discriminatorColumn, String discriminatorValue) {

    /** No inheritance. */
    public static final InheritanceInfo NONE = new InheritanceInfo("NONE", "dtype", "");
}
