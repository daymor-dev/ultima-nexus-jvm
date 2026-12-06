/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.enrichment;

import java.util.Objects;

/**
 * The value a model answered for one row of a batch.
 *
 * {@snippet :
 *
 * EnrichedItem<TrackTags> item = new EnrichedItem<>("42", new TrackTags(List.of("jazz")));
 * }
 *
 * @param  <R>   the value type.
 * @param  id    the identifier of the row, as the batch showed it to the model.
 * @param  value the value the model gave for that row.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public record EnrichedItem<R>(String id, R value) {

    /**
     * Rejects {@code null} components.
     *
     * @param id    the identifier of the row.
     * @param value the value.
     */
    public EnrichedItem {

        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(value, "value");
    }
}
