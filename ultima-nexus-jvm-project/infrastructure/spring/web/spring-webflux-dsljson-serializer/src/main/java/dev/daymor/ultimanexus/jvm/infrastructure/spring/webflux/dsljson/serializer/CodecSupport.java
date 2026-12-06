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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.dsljson.serializer;

import java.io.InputStream;

import org.springframework.core.io.Resource;
import org.springframework.core.io.buffer.DataBuffer;

/**
 * Decides which value types the DSL-JSON codecs claim.
 *
 * <p>
 * Shared by the encoder and the decoder so both decline exactly the same
 * types, which is what keeps a request and its response symmetric.
 * </p>
 *
 * {@snippet :
 *
 * boolean claimed = CodecSupport.isEncodable(Account.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    DslJsonEncoder
 * @since  0.9.0
 */
final class CodecSupport {

    private CodecSupport() {

        // Not instantiable
    }

    /**
     * Returns whether the DSL-JSON codecs handle the given value type.
     *
     * <p>
     * A {@code String} holding JSON is a pre-rendered document, not a
     * value to encode: serializing it would emit a quoted, escaped JSON
     * string and the receiver would parse a string where an object was
     * meant. Spring's own {@code CharSequenceEncoder} passes those through
     * verbatim, and the byte-oriented types are the raw and streaming
     * bodies the buffer codecs already own — so the codecs decline all of
     * them, matching the servlet converter's choice exactly.
     * </p>
     *
     * @param  clazz the value type.
     * @return       whether the codecs claim it.
     */
    static boolean isEncodable(final Class<?> clazz) {

        return !byte[].class.equals(clazz)
            && !String.class.equals(clazz)
            && !CharSequence.class.isAssignableFrom(clazz)
            && !InputStream.class.isAssignableFrom(clazz)
            && !DataBuffer.class.isAssignableFrom(clazz)
            && !Resource.class.isAssignableFrom(clazz);
    }
}
