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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.link;

import java.io.Serializable;
import java.util.Objects;

/**
 * Web-layer carrier for the {@code (ownerId, targetId)} pair
 * extracted from the URI path on a link / unlink / existsLink
 * endpoint.
 *
 * <p>
 * Generated controllers construct this record from the
 * {@code @PathVariable} arguments and forward it to the
 * {@link dev.daymor.ultimanexus.jvm.adapter.input.link.InputAdapterLink}
 * pipelines. The adapter resolves the owner / target entity
 * stubs and the composite key from these two ids.
 * </p>
 *
 * @param  ownerId  The owner-side identifier; never {@code null}.
 * @param  targetId The target-side identifier; never {@code null}.
 * @param  <I>      The shared id type for both owner and target.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record LinkPathParams<I extends Comparable<? super I> & Serializable>(I ownerId, I targetId) {

    /**
     * Canonical constructor performing null validation.
     */
    public LinkPathParams {

        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(targetId, "targetId");
    }
}
