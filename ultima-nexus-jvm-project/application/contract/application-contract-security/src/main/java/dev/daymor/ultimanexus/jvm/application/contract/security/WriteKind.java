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

package dev.daymor.ultimanexus.jvm.application.contract.security;

/**
 * Whether a write creates a row or replaces part of a stored one.
 *
 * <p>
 * The two are checked differently: a create must carry every restricted field
 * a new row needs, while a replacement that leaves a field out keeps its stored
 * value, so its absence is never refused.
 * </p>
 *
 * {@snippet :
 *
 * writes.enforce(values::get, WriteKind.CREATE, viewer::canPerform);
 * }
 *
 * @author Malcolm Rozé
 * @see    RestrictedFieldWrites
 * @since  0.9.0
 */
public enum WriteKind {

    /** The write creates a new row. */
    CREATE,

    /** The write replaces all or part of a stored row. */
    REPLACE
}
