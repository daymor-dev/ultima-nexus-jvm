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

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Centralised {@link ClassName} constants for the framework's vendor-neutral
 * typed-client contract emitted into a generated client.
 *
 * <p>
 * Mirrors the {@code SpringHttpClassNames} convention: the typed-client
 * generator references these constants rather than inlining
 * {@code ClassName.get(package, name)} string pairs. The generated
 * {@code {Entity}Client} depends only on these neutral contract types, so it
 * runs against any {@code ClientTransport} backend.
 * </p>
 *
 * {@snippet :
 * FieldSpec.builder(ClientClassNames.CLIENT_TRANSPORT, "transport").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    "dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport"
 * @since  0.9.0
 */
@Internal
@SuppressWarnings("PMD.DataClass")
public final class ClientClassNames {

    /** {@code ClientTransport} — the neutral send seam injected into the client. */
    public static final ClassName CLIENT_TRANSPORT = ClassName.get(Packages.CONTRACT_CLIENT, "ClientTransport");

    /** {@code ClientRequest} — the neutral request carrier the client builds. */
    public static final ClassName CLIENT_REQUEST = ClassName.get(Packages.CONTRACT_CLIENT, "ClientRequest");

    /** {@code ClientResponse} — the neutral response carrier the transport returns. */
    public static final ClassName CLIENT_RESPONSE = ClassName.get(Packages.CONTRACT_CLIENT, "ClientResponse");

    /** {@code ClientMethod} — the neutral request-method enum. */
    public static final ClassName CLIENT_METHOD = ClassName.get(Packages.CONTRACT_CLIENT, "ClientMethod");

    /** {@code ClientException} — the neutral failure carrying the response status. */
    public static final ClassName CLIENT_EXCEPTION = ClassName.get(Packages.CONTRACT_CLIENT, "ClientException");

    /** {@code ClientPage} — the neutral paged-result carrier. */
    public static final ClassName CLIENT_PAGE = ClassName.get(Packages.CONTRACT_CLIENT, "ClientPage");

    /** {@code ClientChildEditor} — the ordered-children editor a parent's editor endpoints answer. */
    public static final ClassName CLIENT_CHILD_EDITOR = ClassName.get(Packages.CONTRACT_CLIENT, "ClientChildEditor");

    /** {@code ClientChildRow} — one row of an ordered-children editor, as a list of them is sent back. */
    public static final ClassName CLIENT_CHILD_ROW = ClassName.get(Packages.CONTRACT_CLIENT, "ClientChildRow");

    /** {@code java.util.List} — the container for a plain collection response. */
    public static final ClassName LIST = ClassName.get("java.util", "List");

    /** {@code ClientFile} — the neutral streamed file uploaded or downloaded. */
    public static final ClassName CLIENT_FILE = ClassName.get(Packages.CONTRACT_CLIENT, "ClientFile");

    /** The {@code StoredFile} attachment-listing contract. */
    public static final ClassName STORED_FILE
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.file", "StoredFile");

    /** The {@code JobStatus} contract a background derivation's state is read as. */
    public static final ClassName JOB_STATUS
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.job", "JobStatus");

    /**
     * The runtime's reference to a related record, rendered fully qualified
     * because the generated Kotlin names every type that way.
     */
    public static final String KMP_REFERENCE = "dev.daymor.ultimanexus.kmp.client.KmpReference";

    /** {@code HistoryRevisionView} — the flat audit-revision shape a history client method decodes into. */
    public static final ClassName HISTORY_REVISION_VIEW
        = ClassName.get(Packages.CONTRACT_HISTORY, "HistoryRevisionView");

    /** {@code SubjectExport} — everything held about a data subject, as an access client method decodes it. */
    public static final ClassName SUBJECT_EXPORT = ClassName.get(Packages.CONTRACT_PRIVACY, "SubjectExport");

    /** {@code ErasureReport} — the record of what an erasure removed, as an erasure client method decodes it. */
    public static final ClassName ERASURE_REPORT = ClassName.get(Packages.CONTRACT_PRIVACY, "ErasureReport");

    /** {@code ErasureRequest} — the strategy body an erasure client method sends. */
    public static final ClassName ERASURE_REQUEST = ClassName.get(Packages.CONTRACT_PRIVACY, "ErasureRequest");

    /** {@code SubscriptionRequest} — the endpoint body a registration client method sends. */
    public static final ClassName SUBSCRIPTION_REQUEST
        = ClassName.get(Packages.CONTRACT_WEBHOOK, "SubscriptionRequest");

    /** {@code WebhookRegistration} — the subscription and one-time secret a registration returns. */
    public static final ClassName WEBHOOK_REGISTRATION
        = ClassName.get(Packages.CONTRACT_WEBHOOK, "WebhookRegistration");

    /** {@code WebhookSecret} — the fresh one-time secret a rotation returns. */
    public static final ClassName WEBHOOK_SECRET = ClassName.get(Packages.CONTRACT_WEBHOOK, "WebhookSecret");

    /** {@code WebhookSubscription} — one registered endpoint as a client method decodes it. */
    public static final ClassName WEBHOOK_SUBSCRIPTION
        = ClassName.get(Packages.CONTRACT_WEBHOOK, "WebhookSubscription");

    /** {@code WebhookDelivery} — one delivery and its attempts as a client method decodes it. */
    public static final ClassName WEBHOOK_DELIVERY = ClassName.get(Packages.CONTRACT_WEBHOOK, "WebhookDelivery");

    private ClientClassNames() {

        // Not instantiable
    }

    /**
     * Package-name constants used by the outer class fields. Nested to mirror
     * the {@code SpringHttpClassNames.Packages} convention.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    static final class Packages {

        /** Application-layer typed-client contract package. */
        static final String CONTRACT_CLIENT = "dev.daymor.ultimanexus.jvm.application.contract.client";

        /** Application-layer audit-history contract package. */
        static final String CONTRACT_HISTORY = "dev.daymor.ultimanexus.jvm.application.contract.history";

        /** Application-layer data-privacy contract package. */
        static final String CONTRACT_PRIVACY = "dev.daymor.ultimanexus.jvm.application.contract.privacy";

        /** The managed-webhook contract package. */
        static final String CONTRACT_WEBHOOK = "dev.daymor.ultimanexus.jvm.application.contract.webhook";

        private Packages() {

            // Not instantiable
        }
    }
}
