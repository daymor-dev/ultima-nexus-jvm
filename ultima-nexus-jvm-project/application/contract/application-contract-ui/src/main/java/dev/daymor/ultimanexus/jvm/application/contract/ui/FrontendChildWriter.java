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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

/**
 * Writes one child of an ordered list the editor stores.
 *
 * {@snippet :
 *
 * FrontendChildren.sync("books", stored, book -> book.getId().toString(), rows, writer);
 * }
 *
 * @param  <M> the child's type.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface FrontendChildWriter<M> {

    /**
     * Stores a child not stored yet.
     *
     * @param row   the submitted row.
     * @param index the row's place in the list, from {@code 0}.
     */
    void create(UiChildRow row, int index);

    /**
     * Stores the submitted row over a child already stored.
     *
     * @param stored the child as stored.
     * @param row    the submitted row.
     * @param index  the row's place in the list, from {@code 0}.
     */
    void update(M stored, UiChildRow row, int index);

    /**
     * Removes a child that is no longer in the list.
     *
     * @param stored the child as stored.
     */
    void delete(M stored);
}
