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

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientMethod;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientRequest;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientResponse;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunHandle;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The typed client sends the reprocess route to the right place with the request as its body and answers what the
 * server states.
 */
@DisplayName("EmbeddingReprocessClient")
class EmbeddingReprocessClientTest {

    /** The status of an answer with a body. */
    private static final int OK = 200;

    /** The status of an answer with none. */
    private static final int NO_CONTENT = 204;

    /** The logical service. */
    private static final String SERVICE = "api";

    /** The name of the source. */
    private static final String NAME = "tracks";

    /** The run the fake server names. */
    private static final RunRef RUN = RunRef.of(new RunHandle(RunHandle.EMBEDDING, NAME, Instant.EPOCH, 1));

    /** What the fake server answers. */
    private final EmbeddingReprocessStarted answer = EmbeddingReprocessStarted
        .of(new EmbeddingReprocessResult(EmbeddingReprocessResult.Reason.QUEUED, 1, 1, 0, 0, null, null), RUN);

    /** The request the transport received. */
    private final AtomicReference<ClientRequest> sent = new AtomicReference<>();

    /** A transport that records the request and answers {@link #answer}. */
    private final ClientTransport transport = request -> {

        sent.set(request);
        return ClientResponse.of(OK, answer);
    };

    @Test
    @DisplayName("should post the request to the reprocess route of the named source and answer the result")
    void shouldPostTheRequestAndAnswerTheResult() {

        final EmbeddingReprocessRequest request = EmbeddingReprocessRequest.ofIds(List.of("42"));

        final EmbeddingReprocessStarted result
            = new EmbeddingReprocessClient(transport, SERVICE).reprocess(NAME, request);

        assertThat(result).isEqualTo(answer);
        assertThat(result.run()).isEqualTo(RUN);
        assertThat(result.result().batches()).isEqualTo(1);
        assertThat(sent.get().method()).isEqualTo(ClientMethod.POST);
        assertThat(sent.get().service()).isEqualTo(SERVICE);
        assertThat(sent.get().pathTemplate()).isEqualTo("/admin/embeddings/{name}/reprocess");
        assertThat(sent.get().pathVariables()).containsEntry("name", NAME);
        assertThat(sent.get().body()).isEqualTo(request);
        assertThat(sent.get().responseType()).isEqualTo(EmbeddingReprocessStarted.class);
    }

    @Test
    @DisplayName("should use the admin path the server configures")
    void shouldUseTheConfiguredAdminPath() {

        new EmbeddingReprocessClient(transport, SERVICE, "/api/admin").reprocess(NAME,
            EmbeddingReprocessRequest.all(null));

        assertThat(sent.get().pathTemplate()).isEqualTo("/api/admin/embeddings/{name}/reprocess");
    }

    @Test
    @DisplayName("should refuse a server that answers no body")
    void shouldRefuseAnAnswerWithNoBody() {

        final EmbeddingReprocessClient client
            = new EmbeddingReprocessClient(request -> ClientResponse.of(NO_CONTENT, null), SERVICE);

        assertThatThrownBy(() -> client.reprocess(NAME, EmbeddingReprocessRequest.all(null)))
            .isInstanceOf(NullPointerException.class);
    }
}
