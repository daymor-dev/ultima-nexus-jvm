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

/**
 * Which side of the contract a reader binds values from.
 *
 * <p>
 * A reader deployed alongside the backend holds the domain type directly. One
 * deployed separately only ever sees what crosses the wire, so it binds the
 * response type instead.
 * </p>
 *
 * {@snippet :
 *
 * ClassName model = DtoTypologyFactory.readTypeOf(sourceType, sourcePackage, className, ReadBinding.CLIENT);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum ReadBinding {

    /** The reader runs alongside the backend and binds the domain type. */
    SERVICE,

    /** The reader runs separately and binds the wire response type. */
    CLIENT;

    /**
     * Returns the binding matching a resolved client-bound decision.
     *
     * @param  clientBound whether the reader runs separately from the backend
     * @return             {@link #CLIENT} when client-bound, {@link #SERVICE}
     *                     otherwise
     */
    public static ReadBinding of(final boolean clientBound) {

        if (clientBound) {

            return CLIENT;
        }
        return SERVICE;
    }
}
