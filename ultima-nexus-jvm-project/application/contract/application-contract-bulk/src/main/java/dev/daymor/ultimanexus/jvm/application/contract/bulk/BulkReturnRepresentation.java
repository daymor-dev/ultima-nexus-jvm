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

package dev.daymor.ultimanexus.jvm.application.contract.bulk;

/**
 * The body shape a bulk response should take, selected by the
 * {@code Prefer: return=…} request directive.
 *
 * <p>
 * Mirrors the PostgREST / RFC 8276 vocabulary: {@code FULL}
 * returns the per-item outcomes (or affected-row summary),
 * {@code MINIMAL} returns only the summary counts with no
 * {@code outcomes[].item} payloads, and {@code HEADERS_ONLY}
 * returns an empty body with the summary projected onto response
 * headers. The default is {@code FULL}.
 * </p>
 *
 * <p>
 * This is a vendor-neutral representation directive: it names
 * <em>which fields</em> the response carries, a concern the
 * adapter layer resolves via {@link BulkResponseShaper}. The HTTP
 * transport mapping (status codes, response headers) is layered
 * on top by the infrastructure web layer.
 * </p>
 *
 * {@snippet :
 *
 * // Prefer: return=minimal
 * BulkReturnRepresentation rep = BulkReturnRepresentation.MINIMAL;
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkResponseShaper
 * @since  0.9.0
 */
public enum BulkReturnRepresentation {

    /**
     * Return the full envelope — per-item outcomes (body-driven) or
     * the affected-row summary (filtered). The default.
     */
    FULL,

    /**
     * Return only the summary counts; {@code outcomes[].item}
     * payloads are omitted ({@code Prefer: return=minimal}).
     */
    MINIMAL,

    /**
     * Return an empty body; the summary is projected onto response
     * headers ({@code Prefer: return=headers-only}).
     */
    HEADERS_ONLY
}
