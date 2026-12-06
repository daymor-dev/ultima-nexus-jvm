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

import java.util.List;

import com.squareup.javapoet.ClassName;

/**
 * Describes the linkage from a child entity to its parent in an
 * inheritance hierarchy.
 *
 * <p>
 * Carries the parent's generated-entity {@link ClassName}, its
 * inheritance strategy (so the child can emit the correct
 * discriminator-value / primary-key-join-column shape through the
 * registered backend extension), and the non-ID properties
 * declared on the parent so the child builder can surface them as
 * all-args parameters.
 * </p>
 *
 * {@snippet :
 *
 * ParentLink link = new ParentLink(parentEntityType, "SINGLE_TABLE", List.of());
 * }
 *
 * @param  entityType the parent's generated entity class name
 * @param  strategy   the parent's inheritance strategy
 * @param  properties the parent's non-ID properties (defensive
 *                    copy)
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record ParentLink(ClassName entityType, String strategy, List<PropertyDescriptor> properties) {

    /**
     * Creates a parent-link with a defensive copy of the
     * properties list.
     *
     * @param entityType the parent's entity class name
     * @param strategy   the parent's inheritance strategy
     * @param properties the parent's non-ID properties
     */
    public ParentLink {

        properties = List.copyOf(properties);
    }
}
