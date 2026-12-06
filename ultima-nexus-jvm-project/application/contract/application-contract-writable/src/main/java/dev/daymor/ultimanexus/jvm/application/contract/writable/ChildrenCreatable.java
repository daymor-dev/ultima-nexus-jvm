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

package dev.daymor.ultimanexus.jvm.application.contract.writable;

import java.util.List;

/**
 * Contract for creating a parent together with its children in one unit of work.
 *
 * <p>
 * The use case stores the parent, then each child with the parent just stored as
 * its parent, and either stores all of them or none. A transport drives it with a
 * {@link ParentWithChildren} it has rebuilt.
 * </p>
 *
 * {@snippet :
 *
 * ChildrenCreatable<Shelf, Book> useCase = (shelf, books) -> shelfWithBooksService.create(shelf, books);
 *
 * useCase.create(command.parent(), command.children());
 * }
 *
 * @param  <P> The parent type.
 * @param  <C> The child type.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
@FunctionalInterface
public interface ChildrenCreatable<P, C> {

    /**
     * Creates the parent with its children.
     *
     * @param parent   The parent to create.
     * @param children The children to create under it, in order.
     */
    void create(P parent, List<C> children);
}
