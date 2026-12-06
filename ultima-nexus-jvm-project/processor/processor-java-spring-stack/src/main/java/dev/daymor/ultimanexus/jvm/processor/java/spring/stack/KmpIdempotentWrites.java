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

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;

/**
 * Decides which operations of a generated multiplatform client carry an {@code Idempotency-Key}, and renders the
 * pieces that do it.
 *
 * <p>
 * Every write ({@code POST}, {@code PUT}, {@code PATCH}, {@code DELETE}, business actions included) takes an optional
 * {@code idempotencyKey}. A caller that queues a write, such as the offline repository, passes the key it minted when
 * it queued the write, on every retry of that write; the server replays the stored result of a key it already ran
 * instead of running the write again. The argument is optional, so a caller that wants no replay protection is
 * unchanged, and a server that does not use the key ignores the header. A file upload is left out: the server hashes
 * the whole body to compare a retry, which a streamed upload must not buffer.
 * </p>
 *
 * {@snippet :
 *
 * if (KmpIdempotentWrites.applies(operation)) {
 *
 *     parameters.add(KmpIdempotentWrites.PARAMETER);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    KmpConditionalWrites
 * @since  0.9.0
 */
final class KmpIdempotentWrites {

    /** The optional key parameter declaration. */
    static final String PARAMETER = "idempotencyKey: String? = null";

    /** The headers expression contributed by the key. */
    private static final String HEADERS = "idempotencyKeyHeaders(idempotencyKey)";

    /** The headers expression contributed by a precondition. */
    private static final String IF_MATCH_HEADERS = "ifMatchHeaders(ifMatch)";

    /** The HTTP methods that change state. */
    private static final Set<String> WRITE_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    private KmpIdempotentWrites() {

        // Not instantiable
    }

    /**
     * Returns whether the operation takes an idempotency key.
     *
     * @param  operation the operation.
     * @return           whether it is a write other than a file upload.
     */
    static boolean applies(final ClientOperationDescriptor operation) {

        return WRITE_METHODS.contains(operation.method()) && !KmpFileOperations.isUpload(operation);
    }

    /**
     * Adds the key parameter when the operation takes one.
     *
     * @param parameters the parameter declarations being built.
     * @param operation  the operation.
     */
    static void addParameter(final List<String> parameters, final ClientOperationDescriptor operation) {

        if (applies(operation)) {

            parameters.add(PARAMETER);
        }
    }

    /**
     * Renders the request's {@code headers} argument: the precondition and the key, whichever apply.
     *
     * @param  metadata  the entity.
     * @param  operation the operation.
     * @return           the argument without indentation or trailing comma, or an empty string when none applies.
     */
    static String headersArgument(final EntityMetadata metadata, final ClientOperationDescriptor operation) {

        final List<String> terms = new ArrayList<>();

        if (KmpConditionalWrites.applies(metadata, operation)) {

            terms.add(IF_MATCH_HEADERS);
        }

        if (applies(operation)) {

            terms.add(HEADERS);
        }

        if (terms.isEmpty()) {

            return "";
        }
        return "headers = " + String.join(" + ", terms);
    }
}
