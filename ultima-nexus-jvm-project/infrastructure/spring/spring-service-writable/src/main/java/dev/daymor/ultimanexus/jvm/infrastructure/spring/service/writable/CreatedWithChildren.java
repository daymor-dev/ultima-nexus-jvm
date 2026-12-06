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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable;

import java.util.List;
import java.util.Objects;

/**
 * A parent stored together with its children by one use case.
 *
 * <p>
 * What a generated create-with-children use case answers: the parent as it was
 * stored, and the children as they were stored, in the order they were given.
 * </p>
 *
 * {@snippet :
 *
 * CreatedWithChildren<PlaylistModel, EntryModel> created = service.create(playlist, entries);
 *
 * UUID id = created.parent().getId();
 * }
 *
 * @param  parent   the stored parent.
 * @param  children the stored children, in the order they were given.
 * @param  <P>      the parent type.
 * @param  <C>      the child type.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record CreatedWithChildren<P, C>(P parent, List<C> children) {

    /**
     * Creates the result, keeping the children as an unmodifiable list.
     *
     * @param parent   the stored parent.
     * @param children the stored children.
     */
    public CreatedWithChildren {

        Objects.requireNonNull(parent, "parent");
        children = List.copyOf(children);
    }
}
