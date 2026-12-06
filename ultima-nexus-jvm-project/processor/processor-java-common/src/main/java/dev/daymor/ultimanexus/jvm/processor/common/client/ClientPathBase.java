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

package dev.daymor.ultimanexus.jvm.processor.common.client;

/**
 * What a {@link ClientOperationDescriptor}'s path template is relative to.
 *
 * <p>
 * Almost every operation hangs off the entity's own collection path, so a
 * template such as {@code /{id}} is appended to it. An operation the entity
 * serves under another resource's path — a child created under its parent,
 * {@code POST /shelves/{shelfId}/books} — names the whole path instead, from
 * the service root.
 * </p>
 *
 * {@snippet :
 *
 * String path = base == ClientPathBase.ENTITY ? entityPath + template : template;
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientOperationDescriptor
 * @since  0.9.0
 */
public enum ClientPathBase {

    /** The template is appended to the entity's collection path. */
    ENTITY,

    /** The template is the whole path from the service root. */
    SERVICE
}
