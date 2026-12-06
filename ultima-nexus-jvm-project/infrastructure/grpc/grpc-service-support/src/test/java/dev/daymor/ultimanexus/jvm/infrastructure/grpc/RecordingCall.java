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

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import io.grpc.Attributes;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import io.grpc.ServerCall;
import io.grpc.Status;
import org.jspecify.annotations.Nullable;

/**
 * A server call that records how it was closed.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RecordingCall extends ServerCall<String, String> {

    /** The method the call is for. */
    private static final MethodDescriptor<String,
        String> METHOD = MethodDescriptor.<String, String>newBuilder()
            .setType(MethodDescriptor.MethodType.UNARY)
            .setFullMethodName("example.TicketService/GetTicket")
            .setRequestMarshaller(new TextMarshaller())
            .setResponseMarshaller(new TextMarshaller())
            .build();

    /** The status the call was closed with, {@code null} while open. */
    private @Nullable Status closed;

    /** The trailers the call was closed with. */
    private @Nullable Metadata trailers;

    Status.@Nullable Code closedWith() {

        if (closed == null) {

            return null;
        }
        return closed.getCode();
    }

    @Nullable
    String code() {

        if (trailers == null) {

            return null;
        }
        return trailers.get(GrpcErrorMapper.CODE_KEY);
    }

    @Override
    public void request(final int numMessages) {

        // The interceptor never asks for messages itself.
    }

    @Override
    public void sendHeaders(final Metadata headers) {

        // Nothing is sent before the service answers.
    }

    @Override
    public void sendMessage(final String message) {

        // The recording service sends nothing.
    }

    @Override
    public void close(final Status status, final Metadata closingTrailers) {

        closed = status;
        trailers = closingTrailers;
    }

    @Override
    public boolean isCancelled() {

        return false;
    }

    @Override
    public Attributes getAttributes() {

        return Attributes.EMPTY;
    }

    @Override
    public MethodDescriptor<String, String> getMethodDescriptor() {

        return METHOD;
    }

    /** Carries a text message as its UTF-8 bytes. */
    private static final class TextMarshaller implements MethodDescriptor.Marshaller<String> {

        @Override
        public InputStream stream(final String value) {

            return new ByteArrayInputStream(value.getBytes(StandardCharsets.UTF_8));
        }

        @Override
        public String parse(final InputStream stream) {

            try {

                return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            } catch (final IOException failure) {

                throw new UncheckedIOException(failure);
            }
        }
    }
}
