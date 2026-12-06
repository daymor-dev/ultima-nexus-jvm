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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.stream;

import java.util.Locale;

import org.jspecify.annotations.Nullable;
import org.springframework.http.codec.ServerSentEvent;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeEvent;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPort;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedRequest;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.SequencedChange;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.SequencedChangeFeedPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Serves a change feed as the Server-Sent Events both stream controller
 * bases emit, so the servlet and the reactive base share one wire format.
 *
 * <p>
 * The wire format, per event:
 * </p>
 * <ul>
 * <li>a change: SSE {@code event} is the lowercase lifecycle kind
 * ({@code created}, {@code updated}, {@code deleted}), SSE {@code id} is
 * the change's feed sequence number (a strictly increasing decimal
 * integer), SSE {@code data} is the JSON of the {@link ChangeEvent}
 * ({@code entityType}, {@code entityId}, {@code kind}, {@code payload});</li>
 * <li>a resync: SSE {@code event} is {@value #RESYNC_EVENT}, SSE {@code id}
 * is the feed's current head sequence, SSE {@code data} is the JSON of a
 * {@link StreamResync}. It tells the client that the {@code Last-Event-ID}
 * it sent can no longer be replayed and it must reload the entity state;
 * live changes continue after it.</li>
 * </ul>
 *
 * {@snippet :
 *
 * Flux<ServerSentEvent<Object>> events = StreamEvents.serve(port, request, "1790000000042");
 * }
 *
 * @author Malcolm Rozé
 * @see    MvcControllerStream
 * @since  0.9.0
 */
public final class StreamEvents {

    /** The SSE event name of the resynchronise signal. */
    public static final String RESYNC_EVENT = "resync";

    private StreamEvents() {

        // Not instantiable
    }

    /**
     * Opens the feed for a request, resuming after the sequence the
     * client's {@code Last-Event-ID} names.
     *
     * <p>
     * A port that cannot replay ({@code ChangeFeedPort} without
     * {@code SequencedChangeFeedPort}) streams live changes with the entity
     * id as the SSE id, the behaviour before sequences existed. A
     * {@code Last-Event-ID} that is not a sequence number (a leftover from
     * that older id, or garbage) is answered with a resync.
     * </p>
     *
     * @param  port        the change-feed port.
     * @param  request     the scope to follow.
     * @param  lastEventId the {@code Last-Event-ID} header value, or
     *                     {@code null} for a first connection.
     * @return             the server-sent events.
     */
    public static Flux<ServerSentEvent<Object>> serve(
        final ChangeFeedPort port, final ChangeFeedRequest request, final @Nullable String lastEventId) {

        if (port instanceof final SequencedChangeFeedPort sequenced) {

            return ReactorFlow.toFlux(sequenced.subscribeSequenced(request, sequenceOf(lastEventId)))
                .map(StreamEvents::toSse);
        }
        return ReactorFlow.toFlux(port.subscribe(request)).map(change -> toSse(change, change.entityId()));
    }

    /**
     * Renders a sequenced item as a server-sent event.
     *
     * @param  item the change or resync.
     * @return      the server-sent event.
     */
    public static ServerSentEvent<Object> toSse(final SequencedChange item) {

        final ChangeEvent change = item.event();

        if (item.resync() || change == null) {

            return ServerSentEvent.<Object>builder()
                .id(String.valueOf(item.sequence()))
                .event(RESYNC_EVENT)
                .data(new StreamResync(item.sequence(), StreamResync.REASON))
                .build();
        }
        return toSse(change, String.valueOf(item.sequence()));
    }

    private static ServerSentEvent<Object> toSse(final ChangeEvent change, final String id) {

        return ServerSentEvent.<Object>builder()
            .id(id)
            .event(change.kind().name().toLowerCase(Locale.ROOT))
            .data(change)
            .build();
    }

    // A first connection has no id and wants live changes only; an id that is no sequence cannot be replayed, and a
    // negative position is one the feed never holds, so it is answered with a resync.
    @Nullable
    private static Long sequenceOf(final @Nullable String lastEventId) {

        if (lastEventId == null || lastEventId.isBlank()) {

            return null;
        }

        try {

            return Long.parseLong(lastEventId.trim());
        } catch (final NumberFormatException ignored) {

            return -1L;
        }
    }
}
