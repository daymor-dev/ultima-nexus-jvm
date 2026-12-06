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

/**
 * The data of a {@code resync} server-sent event: the feed could not
 * replay the position the client resumed from.
 *
 * <p>
 * The client discards what it knows of the entity, reloads it (for
 * instance from the entity's REST list), and keeps the stream open; the
 * live changes that follow carry sequences after {@code sequence}.
 * </p>
 *
 * {@snippet :
 *
 * // data: {"sequence":1790000000310,"reason":"replay-window-exceeded"}
 * StreamResync resync = new StreamResync(1_790_000_000_310L, StreamResync.REASON);
 * }
 *
 * @param  sequence the feed's current head sequence.
 * @param  reason   why the feed could not resume, always {@value #REASON}.
 * @author          Malcolm Rozé
 * @see             StreamEvents
 * @since           0.9.0
 */
public record StreamResync(long sequence, String reason) {

    /**
     * The reason a position cannot be replayed: it is older than the buffer, from an earlier run, or not a sequence.
     */
    public static final String REASON = "replay-window-exceeded";
}
