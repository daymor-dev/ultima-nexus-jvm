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

import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinTypeNames;

/**
 * Decides how a file-attachment operation is spelled on a multiplatform
 * client.
 *
 * <p>
 * Attachments are the one place the multiplatform client cannot simply mirror
 * the JVM typed client, because neither direction uses the JVM shape: a
 * downloaded body must not be decoded into a value, and an upload travels as a
 * neutral file the transport turns into a multipart part rather than as an
 * encoded body. Both decisions live here so {@link KmpClientGenerator} stays
 * about rendering functions. An operation is recognised by the
 * {@link ClientOperationKind} its planner set, never by its name: a named
 * attachment's {@code uploadArtworkFile} is as much an upload as
 * {@code uploadFile}.
 * </p>
 *
 * {@snippet :
 *
 * if (KmpFileOperations.isDownload(operation)) {
 *
 *     return "T";
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    KmpClientGenerator
 * @since  0.9.0
 */
final class KmpFileOperations {

    /** The consumer parameter a streamed download hands its body to. */
    static final String CONSUMER = "consume";

    /** The runtime type a streamed body arrives as. */
    static final String BYTE_STREAM = "KmpByteStream";

    /** The parameter an upload takes its file as. */
    static final String UPLOAD = "file";

    /** The runtime type one listed attachment arrives as. */
    static final String STORED_FILE = "KmpStoredFile";

    /** The runtime type a resolved reference arrives as. */
    static final String RESOLVED_REQUEST = "KmpResolvedRequest";

    /** The runtime type an uploaded file is supplied as. */
    private static final String FILE_UPLOAD = "KmpFileUpload";

    private KmpFileOperations() {

        // Not instantiable
    }

    /**
     * Whether the operation streams a file back.
     *
     * <p>
     * A downloaded file is the one response that must not be decoded:
     * collecting an arbitrarily large body into a string or a byte array is
     * exactly what a mobile client cannot afford. It is generated as a scoped
     * consumer over the byte stream instead, which is also the only shape the
     * underlying engine can honour — the connection is released when the block
     * returns.
     * </p>
     *
     * @param  operation the planned operation.
     * @return           {@code true} when it is the streamed download.
     */
    static boolean isDownload(final ClientOperationDescriptor operation) {

        return operation.kind() == ClientOperationKind.DOWNLOAD;
    }

    /**
     * Whether the operation uploads a multipart file.
     *
     * <p>
     * An upload is the one request whose body is not JSON, so it is spelled as
     * a neutral file on the request rather than an encoded body. The transport
     * turns it into the {@code multipart/form-data} part the generated file
     * controller binds, streaming the content so a large attachment is never
     * whole in memory — the upload peer of what the download already does.
     * </p>
     *
     * @param  operation the planned operation.
     * @return           {@code true} when it is the multipart upload.
     */
    static boolean isUpload(final ClientOperationDescriptor operation) {

        return operation.kind() == ClientOperationKind.UPLOAD;
    }

    /**
     * Whether the operation resolves a fetchable reference instead of sending.
     *
     * @param  operation the planned operation.
     * @return           {@code true} when it is the resolve-only companion of a
     *                   download.
     */
    static boolean isReference(final ClientOperationDescriptor operation) {

        return operation.kind() == ClientOperationKind.REFERENCE;
    }

    /**
     * The consumer parameter declaration a streamed download takes.
     *
     * @return the Kotlin parameter declaration.
     */
    static String consumerParameter() {

        return CONSUMER + ": suspend (" + BYTE_STREAM + ") -> T";
    }

    /**
     * The file parameter a multipart upload takes.
     *
     * @return the Kotlin parameter declaration.
     */
    static String uploadParameter() {

        return UPLOAD + ": " + FILE_UPLOAD;
    }

    /**
     * The companion of the streamed download: a reference something else fetches.
     *
     * <p>
     * Planned beside each download rather than instead of it, because
     * the two serve opposite callers. A caller that wants the bytes — caching
     * an attachment for offline use — reads them through the scoped stream. A
     * caller that hands the payload to a platform component that fetches for
     * itself — a media player, an image view, a download manager — needs the
     * URL and the credential instead, because such a component opens its own
     * connection and issues its own range requests, which a scoped block
     * cannot serve.
     * </p>
     *
     * <p>
     * Generated only for the multiplatform client. The JVM typed client is
     * built on a transport that has no notion of resolving without sending,
     * and its callers are on a server, where nothing else does the fetching.
     * </p>
     *
     * @param  indent    one level of indentation in the emitted source.
     * @param  operation the planned reference, addressing the same file as its
     *                   download.
     * @param  request   the request construction, built exactly as the
     *                   download's.
     * @return           the emitted Kotlin function.
     */
    static
        String fileUrlFunction(final String indent, final ClientOperationDescriptor operation, final String request) {

        final List<String> parameters = pathParametersOf(operation);
        final String requestBlock = request + indent + indent + "return transport.resolve(request)\n";
        final StringBuilder function = new StringBuilder(256);
        function.append(indent).append("public suspend fun ").append(operation.methodName()).append('(');

        if (!parameters.isEmpty()) {

            function.append('\n');

            for (final String parameter: parameters) {

                function.append(indent).append(indent).append(parameter).append(",\n");
            }
            function.append(indent);
        }

        return function.append("): ")
            .append(RESOLVED_REQUEST)
            .append(" {\n")
            .append(requestBlock)
            .append(indent)
            .append("}\n")
            .toString();
    }

    // The consumer parameter the download itself takes is deliberately absent: nothing is consumed
    // by a call that answers a reference rather than the bytes.
    private static List<String> pathParametersOf(final ClientOperationDescriptor operation) {

        final List<String> parameters = new ArrayList<>();

        for (final ClientParameter parameter: operation.pathParameters()) {

            parameters.add(parameter.name() + ": " + KotlinTypeNames.render(parameter.type()));
        }

        return parameters;
    }
}
