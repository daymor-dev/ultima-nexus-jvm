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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk;

import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;

/**
 * The parsed body of a body-driven {@code PATCH_ALL} request: the
 * per-item patch documents and their parallel-indexed target
 * identifiers, ready to hand to
 * {@code InputAdapterPatchAll.patchAll(...)}.
 *
 * <p>
 * {@link #request()} carries one {@link Patch} per item — the
 * already-deserialized merge-patch tree or JSON-Patch operation
 * list — together with the same envelope-level metadata as any
 * {@link BulkRequest} (per-item client identifiers, strategy
 * override, strict-handling flag). {@link #targetIds()} carries the
 * raw identifier values extracted from the envelope, parallel-indexed
 * with {@link BulkRequest#items()}; the controller still adapts
 * each value to its typed {@code I_ADAPTED} (e.g. {@link java.util.UUID}
 * via {@code UUID.fromString}) before calling the input adapter.
 * </p>
 *
 * <p>
 * The shape is identical for {@code MERGE_PATCH}, {@code JSON_PATCH},
 * and (future) {@code MERGE_DTO} payloads; the wire-format dispatch
 * happens once per item inside
 * {@link BulkRequestParser#parsePatchEnvelope}.
 * </p>
 *
 * {@snippet :
 *
 * PatchAllEnvelope envelope = bulkRequestParser.parsePatchEnvelope(httpBody, jacksonDeserializer,
 *     EnumSet.of(PatchStrategy.MERGE_PATCH), null);
 *
 * BulkRequest<Patch> request = envelope.request();
 *
 * List<Object> rawIds = envelope.targetIds(); // controller maps to I_ADAPTED.
 * }
 *
 * @param  request   the parsed per-item patch documents plus
 *                   envelope metadata.
 * @param  targetIds the raw identifier values, parallel-indexed
 *                   with {@code request.items()}.
 * @author           Malcolm Rozé
 * @see              BulkRequestParser#parsePatchEnvelope
 * @since            0.9.0
 */
public record PatchAllEnvelope(BulkRequest<Patch> request, List<Object> targetIds) {

    /**
     * Canonical constructor defensively copying {@code targetIds}
     * — the {@code BulkRequest} component already enforces its own
     * defensive copy in {@link BulkRequest#BulkRequest}.
     */
    public PatchAllEnvelope {

        targetIds = List.copyOf(targetIds);
    }
}
