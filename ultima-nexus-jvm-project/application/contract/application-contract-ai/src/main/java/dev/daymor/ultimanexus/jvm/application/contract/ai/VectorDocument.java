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

package dev.daymor.ultimanexus.jvm.application.contract.ai;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * A vendor-neutral document held in a vector store.
 *
 * <p>
 * The immutable carrier exchanged with {@link VectorStorePort}. It names a
 * stable {@code id}, the {@code text} content (the active backend embeds it
 * when adding and returns it on a search hit), {@code metadata} used for
 * filtering and provenance, and the {@code tenant} the document belongs to.
 * The vector itself is never carried here — the backend owns embedding and
 * storage — so no AI-library or vector-database type leaks into the core.
 * </p>
 *
 * <p>
 * A store keeps each tenant's documents apart: a document is identified by its
 * tenant and its id, so two tenants may use the same id, and it is found,
 * listed, counted, replaced and deleted only through a call that names its
 * tenant. A document without a tenant is shared and is never seen by a call
 * that names one.
 * </p>
 *
 * {@snippet :
 *
 * VectorDocument doc = VectorDocument.of("doc-1", article.body());
 *
 * VectorDocument acmeDoc = new VectorDocument("doc-1", article.body(), Map.of(), "acme");
 *
 * vectorStorePort.add(List.of(doc, acmeDoc));
 * }
 *
 * @param  id       the stable document id; {@code null} lets the backend
 *                  assign one on add.
 * @param  text     the document text content.
 * @param  metadata the document metadata, keyed by name; never {@code null},
 *                  possibly empty, iteration-order preserved.
 * @param  tenant   the tenant the document belongs to, {@code null} for a
 *                  shared document; never blank.
 * @author          Malcolm Rozé
 * @see             VectorStorePort
 * @since           0.9.0
 */
public record VectorDocument(@Nullable String id, String text, Map<String, Object> metadata, @Nullable String tenant) {

    /**
     * Canonical constructor enforcing a non-null text, a defensive,
     * order-preserving copy of the metadata and a tenant that is not blank.
     *
     * @param id       the document id, or {@code null}.
     * @param text     the document text.
     * @param metadata the document metadata.
     * @param tenant   the tenant, or {@code null} for a shared document.
     */
    public VectorDocument {

        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(metadata, "metadata");
        metadata = Collections.unmodifiableMap(new LinkedHashMap<>(metadata));
        requireTenant(tenant);
    }

    /**
     * Creates a shared document, one that belongs to no tenant.
     *
     * @param id       the document id, or {@code null}.
     * @param text     the document text.
     * @param metadata the document metadata.
     */
    public VectorDocument(final @Nullable String id, final String text, final Map<String, Object> metadata) {

        this(id, text, metadata, null);
    }

    static void requireTenant(final @Nullable String tenant) {

        if (tenant != null && tenant.isBlank()) {

            throw new IllegalArgumentException("A tenant must not be blank; a shared document has no tenant");
        }
    }

    /**
     * Creates a document with no metadata.
     *
     * @param  id   the stable document id, or {@code null} to let the backend
     *              assign one.
     * @param  text the document text content.
     * @return      the document.
     */
    public static VectorDocument of(final @Nullable String id, final String text) {

        return new VectorDocument(id, text, Map.of());
    }
}
