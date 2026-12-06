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

package dev.daymor.ultimanexus.jvm.application.contract.client;

/**
 * Marks a serialization as a client's own wire exchange with a remote service.
 *
 * <p>
 * A client encodes the request body its caller built and decodes the response a server already authorised, so neither
 * direction is a disclosure or a write by the client's own principal. A codec over a mapper that applies
 * field-level security (masking a restricted field for a principal that cannot read it, refusing a restricted field
 * from a principal that cannot write it) sets {@link #ATTRIBUTE} on every encode and decode, and that security layer
 * stands aside when it finds it. Without the mark a client running in a process whose current principal lacks the
 * role would put a masked value on the wire, and the server would store it.
 * </p>
 *
 * {@snippet :
 *
 * String wire = mapper.writer().withAttribute(ClientWire.ATTRIBUTE, Boolean.TRUE).writeValueAsString(body);
 * }
 *
 * @author Malcolm Rozé
 * @see    ClientCodec
 * @since  0.9.0
 */
public final class ClientWire {

    /** The serialization attribute a client codec sets to {@link Boolean#TRUE} on its own encode and decode. */
    public static final String ATTRIBUTE = "ultima-nexus.client.wire";

    private ClientWire() {

        // Not instantiable
    }
}
