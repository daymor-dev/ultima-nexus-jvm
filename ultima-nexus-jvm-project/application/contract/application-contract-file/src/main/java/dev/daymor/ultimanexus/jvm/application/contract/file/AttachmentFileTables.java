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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.util.List;

/**
 * Says where the storage keys of one {@code @StoreFile} attachment are recorded.
 *
 * <p>
 * The processor generates one bean of this type per attachment. A reconciliation collects every such bean to learn
 * which buckets hold files a row can refer to, and which tables hold those rows, so a stored object is an orphan
 * exactly when no table of its bucket holds its key. Several attachments may share a bucket: their tables are
 * pooled.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FileKeyTable
 * @see    FileInventoryPort
 * @since  0.9.0
 */
public interface AttachmentFileTables {

    /**
     * Names the attachment for reports.
     *
     * @return the attachment's name, such as {@code Recording} or {@code RecordingArtwork}.
     */
    String attachment();

    /**
     * Names the bucket the attachment's files are stored in.
     *
     * @return the bucket.
     */
    String bucket();

    /**
     * Lists the tables whose rows refer to the attachment's stored objects.
     *
     * @return the tables, never empty.
     */
    List<FileKeyTable> tables();

    /**
     * Whether every tenant keeps these tables in a schema of its own.
     *
     * <p>
     * The attachment of an entity declaring {@code @TenantScoped(strategy = "SCHEMA")} has its file rows, its current
     * upload table and its deduplication ledger once in each tenant's schema, so a reconciliation reads them once per
     * tenant, within that tenant's key prefix. Every other attachment keeps its tables once, shared by all tenants.
     * </p>
     *
     * @return {@code true} when the tables exist once per tenant schema; {@code false} by default.
     */
    default boolean perTenantSchema() {

        return false;
    }
}
