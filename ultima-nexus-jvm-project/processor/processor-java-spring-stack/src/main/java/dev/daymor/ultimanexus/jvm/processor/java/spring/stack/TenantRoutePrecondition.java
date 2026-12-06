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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.SourceStoreFileConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Refuses the generated routes of a {@code @TenantScoped} entity that would serve rows of another tenant.
 *
 * <p>
 * Two route families sit beside the entity's own reads and key their data by the entity's identifier alone. Both are
 * served only after the entity's own by-identifier read, which every store confines to the caller's tenant, has
 * found the row, so an entity without that read cannot be asked and its routes are refused:
 * </p>
 * <ul>
 * <li>the audit trail ({@code /{id}/history});</li>
 * <li>the attachment routes ({@code /{id}/<attachment>}: the listing, downloads, uploads, removals, the derivation
 * status and the many-owner lookup), whose file rows are keyed by the row's identifier.</li>
 * </ul>
 *
 * <p>
 * Attachments are accepted under both strategies and with {@code dedupe = Dedupe.CHECKSUM}, because the file storage
 * is the tenant's own wherever it could span tenants: every object is stored under its tenant's key prefix, so no
 * two tenants share an object; the deduplication ledger is one per tenant (a row per tenant and checksum under the
 * row-level strategy, the table of the tenant's own schema under the schema strategy), so whether a file already
 * exists tells a tenant nothing about another; and {@code files reconcile} reads each schema-isolated tenant's tables
 * with that tenant bound, within its prefix. What stays refused is an attachment the routes cannot confine: one on
 * an entity without the by-identifier read they confine the row through.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = TenantRoutePrecondition.checkAttachments(metadata, type, environment)
 *     && TenantRoutePrecondition.checkHistory(metadata, history, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantScopePrecondition
 * @since  0.9.0
 */
public final class TenantRoutePrecondition {

    /** Opens every attachment refusal. */
    private static final String ATTACHMENT_PREFIX = "@StoreFile on a @TenantScoped entity ";

    private TenantRoutePrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that the attachments of a tenant-scoped entity can be confined to the caller's tenant.
     *
     * <p>
     * Every refusal that applies is reported, so one compilation names them all.
     * </p>
     *
     * @param  metadata    the entity's resolved metadata.
     * @param  type        the source entity declaration, for diagnostics.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when the entity is not tenant-scoped, declares no attachment, or its
     *                     attachments can be confined.
     */
    public static boolean checkAttachments(
        final EntityMetadata metadata, final SourceType type, final SourceEnvironment environment) {

        final StoreFileConfigs attachments = SourceStoreFileConfigReader.readAll(type);

        if (!metadata.tenantScope().enabled() || !attachments.enabled()) {

            return true;
        }
        final List<String> refusals = new ArrayList<>();

        if (!metadata.operations().hasFindById()) {

            refusals.add(ATTACHMENT_PREFIX
                + "serves the files over HTTP only for rows of the caller's tenant, which it decides through the "
                + "entity's own by-id read, and this entity has no FIND_BY_ID operation. Add FIND_BY_ID to its "
                + "operations.");
        }
        refusals.forEach(refusal -> environment.error(refusal, type));
        return refusals.isEmpty();
    }

    /**
     * Verifies that a tenant-scoped entity serving its audit trail over HTTP can confine it to the caller's tenant.
     *
     * <p>
     * The trail is keyed by identifier alone; the generated history controller reads the row through the entity's
     * own by-identifier read before it serves a revision, and that read is confined to the caller's tenant on every
     * store. An entity without the read cannot be asked, and its trail would reach every tenant's revisions.
     * </p>
     *
     * @param  metadata    the resolved entity metadata.
     * @param  history     the entity's resolved {@code @History} configuration.
     * @param  origin      the declaration to anchor diagnostics on.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code false} when the entity is tenant-scoped, serves its trail and has no by-id read.
     */
    public static boolean checkHistory(
        final EntityMetadata metadata, final HistoryConfig history, final SourceElement origin,
        final SourceEnvironment environment) {

        if (!metadata.tenantScope().enabled()
            || !history.enabled()
            || !history.exposed()
            || metadata.operations().hasFindById()) {

            return true;
        }
        environment.error("@History on a @TenantScoped entity serves the trail over HTTP only for rows of the "
            + "caller's tenant, which it decides through the entity's own by-id read, and this entity has no "
            + "FIND_BY_ID operation. Add FIND_BY_ID to its operations, or set @History(exposed = false).", origin);
        return false;
    }
}
