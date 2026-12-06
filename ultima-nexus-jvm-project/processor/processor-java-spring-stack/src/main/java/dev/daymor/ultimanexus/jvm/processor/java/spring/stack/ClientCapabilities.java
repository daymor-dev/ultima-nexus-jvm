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

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.PersonalDataConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.common.webhook.WebhookSubscribableConfig;

/**
 * What a typed client can do beyond the entity's own CRUD surface.
 *
 * <p>
 * Each component is an opt-in companion annotation that adds methods to the
 * generated client rather than changing the ones CRUD already produces, so
 * they travel as one value: a client is CRUD plus whichever of these the
 * entity declared. Each defaults to its absent form.
 * </p>
 *
 * {@snippet :
 *
 * ClientCapabilities capabilities = ClientCapabilities.none();
 * }
 *
 * @param  storeFiles the resolved file-attachment configurations, one per declared attachment.
 * @param  export     the resolved export configuration; each declared format
 *                    becomes a download method.
 * @param  history    the resolved audit-history configuration gating the
 *                    trail-read methods.
 * @param  privacy    the resolved personal-data configuration; the data
 *                    subject also gets the access and erasure methods.
 * @param  webhook    the resolved managed-webhook configuration gating the
 *                    subscription-registry methods.
 * @param  bulkSave   whether the client also offers the bulk create of the
 *                    entity's {@code SAVE_ALL} endpoint.
 * @author            Malcolm Rozé
 * @see               TypedClientGenerator
 * @since             0.9.0
 */
public record ClientCapabilities(
    StoreFileConfigs storeFiles, ExportConfig export, HistoryConfig history, PersonalDataConfig privacy,
    WebhookSubscribableConfig webhook, boolean bulkSave) {

    /** The shared empty capabilities returned by {@link #none()}. */
    private static final ClientCapabilities NONE
        = new ClientCapabilities(StoreFileConfigs.none(), ExportConfig.disabled(), HistoryConfig.disabled(),
            PersonalDataConfig.disabled(), WebhookSubscribableConfig.disabled());

    /**
     * Creates the capability set without a bulk create.
     *
     * @param storeFiles the file-attachment configurations, one per declared attachment.
     * @param export     the export configuration.
     * @param history    the audit-history configuration.
     * @param privacy    the personal-data configuration.
     * @param webhook    the managed-webhook configuration.
     */
    public ClientCapabilities(
        final StoreFileConfigs storeFiles, final ExportConfig export, final HistoryConfig history,
        final PersonalDataConfig privacy, final WebhookSubscribableConfig webhook) {

        this(storeFiles, export, history, privacy, webhook, false);
    }

    /**
     * Creates the capability set, rejecting a {@code null} component.
     *
     * @param storeFiles the file-attachment configurations, one per declared attachment.
     * @param export     the export configuration.
     * @param history    the audit-history configuration.
     * @param privacy    the personal-data configuration.
     * @param webhook    the managed-webhook configuration.
     * @param bulkSave   whether the client offers the bulk create.
     */
    public ClientCapabilities {

        Objects.requireNonNull(storeFiles, "storeFiles");
        Objects.requireNonNull(export, "export");
        Objects.requireNonNull(history, "history");
        Objects.requireNonNull(privacy, "privacy");
        Objects.requireNonNull(webhook, "webhook");
    }

    /**
     * Returns the capabilities of a client offering CRUD alone.
     *
     * @return the shared empty capabilities.
     */
    public static ClientCapabilities none() {

        return NONE;
    }

    /**
     * Returns the capabilities of a client offering CRUD plus file
     * attachments.
     *
     * @param  storeFiles the resolved file-attachment configurations.
     * @return            the capabilities.
     */
    public static ClientCapabilities ofStoreFiles(final StoreFileConfigs storeFiles) {

        return new ClientCapabilities(storeFiles, ExportConfig.disabled(), HistoryConfig.disabled(),
            PersonalDataConfig.disabled(), WebhookSubscribableConfig.disabled());
    }

    /**
     * Returns the first attachment a client uploads to.
     *
     * <p>
     * For the emitters that still handle one attachment: a generated test fixture uploads a probe file to
     * the entity's primary attachment, and a gate asks only whether the entity has any. An attachment only
     * the server writes is skipped, since no probe could be uploaded to it.
     * </p>
     *
     * @return the first uploadable attachment, or a disabled configuration when there is none.
     */
    public StoreFileConfig storeFile() {

        return storeFiles.firstUploadable();
    }

    /**
     * Returns these capabilities with the bulk create offered.
     *
     * <p>
     * The caller decides whether the entity's server surface has one ({@link KmpBulkSave#offered}): a client calling
     * an endpoint the server does not generate would compile and fail on every call.
     * </p>
     *
     * @return the capabilities including {@code saveAll}.
     */
    public ClientCapabilities withBulkSave() {

        return new ClientCapabilities(storeFiles, export, history, privacy, webhook, true);
    }
}
