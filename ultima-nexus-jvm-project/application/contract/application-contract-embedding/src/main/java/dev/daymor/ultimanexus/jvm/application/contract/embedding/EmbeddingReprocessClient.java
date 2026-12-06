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

package dev.daymor.ultimanexus.jvm.application.contract.embedding;

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientMethod;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientRequest;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport;

/**
 * The typed client of the embedding collection reprocess route, over whatever {@link ClientTransport} the application
 * uses.
 *
 * <p>
 * It calls {@code POST <adminPath>/embeddings/{name}/reprocess} and answers the {@link EmbeddingReprocessStarted} the
 * server states:
 * the rows and batches (one embedding request each) queued, and what the quota left out; {@code PAUSED} while the
 * collection is switched off. The route is the operator's: a caller without the role is answered {@code 403} and the
 * transport throws its
 * {@code ClientException}.
 * </p>
 *
 * {@snippet :
 *
 * EmbeddingReprocessClient client = new EmbeddingReprocessClient(transport, "api");
 *
 * EmbeddingReprocessStarted started = client.reprocess("name", EmbeddingReprocessRequest.all(null));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EmbeddingReprocessClient {

    /** The admin path of a server that does not configure {@code ultima-nexus.admin.path}. */
    public static final String DEFAULT_ADMIN_PATH = "/admin";

    /** The transport the request goes through. */
    private final ClientTransport transport;

    /** The logical service the transport resolves to a base URL. */
    private final String service;

    /** The path template of the route. */
    private final String pathTemplate;

    /**
     * Creates the client for a server on the default admin path.
     *
     * @param clientTransport the transport.
     * @param serviceName     the logical service the transport resolves to the server's base URL.
     */
    public EmbeddingReprocessClient(final ClientTransport clientTransport, final String serviceName) {

        this(clientTransport, serviceName, DEFAULT_ADMIN_PATH);
    }

    /**
     * Creates the client.
     *
     * @param clientTransport the transport.
     * @param serviceName     the logical service the transport resolves to the server's base URL.
     * @param adminPath       the server's {@code ultima-nexus.admin.path}, starting with a slash.
     */
    public EmbeddingReprocessClient(
        final ClientTransport clientTransport, final String serviceName, final String adminPath) {

        this.transport = Objects.requireNonNull(clientTransport, "transport");
        this.service = Objects.requireNonNull(serviceName, "service");
        this.pathTemplate = Objects.requireNonNull(adminPath, "adminPath") + "/embeddings/{name}/reprocess";
    }

    /**
     * Has the server redo rows.
     *
     * {@snippet :
     *
     * EmbeddingReprocessStarted started = client.reprocess("name", EmbeddingReprocessRequest.ofIds(List.of("42")));
     * }
     *
     * @param  name    the name of the embedding collection.
     * @param  request the rows to redo.
     * @return         what the server queued and the run that follows it.
     */
    public EmbeddingReprocessStarted reprocess(final String name, final EmbeddingReprocessRequest request) {

        final ClientRequest call = ClientRequest.builder(ClientMethod.POST, service, pathTemplate)
            .pathVariable("name", name)
            .body(Objects.requireNonNull(request, "request"))
            .responseType(EmbeddingReprocessStarted.class)
            .build();

        return EmbeddingReprocessStarted.class
            .cast(Objects.requireNonNull(transport.send(call).body(), "The server answered no body."));
    }
}
