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

package dev.daymor.ultimanexus.jvm.infrastructure.grpc;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;

/**
 * The service behind an interceptor under test: notes what the thread carries when the call starts, which is where
 * a client-streaming procedure runs, and on each listener callback, which is where a unary or server-streaming one
 * runs.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RecordingHandler implements ServerCallHandler<String, String> {

    /** What each point noted, in order. */
    private final List<String> notes = new CopyOnWriteArrayList<>();

    /** What a point notes. */
    private final Supplier<String> observation;

    /** Whether the start of the call is observed too. */
    private final boolean observeStart;

    RecordingHandler(final Supplier<String> observation) {

        this(observation, true);
    }

    RecordingHandler(final Supplier<String> observation, final boolean observeStart) {

        this.observation = observation;
        this.observeStart = observeStart;
    }

    List<String> seen() {

        return List.copyOf(notes);
    }

    @Override
    public ServerCall.Listener<String> startCall(final ServerCall<String, String> call, final Metadata headers) {

        if (observeStart) {

            notes.add(observation.get());
        }
        return new ServerCall.Listener<>() {

            @Override
            public void onMessage(final String message) {

                notes.add(observation.get());
            }

            @Override
            public void onHalfClose() {

                notes.add(observation.get());
            }

            @Override
            public void onCancel() {

                notes.add(observation.get());
            }

            @Override
            public void onComplete() {

                notes.add(observation.get());
            }

            @Override
            public void onReady() {

                notes.add(observation.get());
            }
        };
    }
}
