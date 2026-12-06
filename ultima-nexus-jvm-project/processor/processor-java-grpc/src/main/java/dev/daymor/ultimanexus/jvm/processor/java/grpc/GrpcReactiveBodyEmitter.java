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

package dev.daymor.ultimanexus.jvm.processor.java.grpc;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;

import dev.daymor.ultimanexus.jvm.annotation.GrpcOperation;

/**
 * Emits the procedure bodies that drive a reactive use case.
 *
 * <p>
 * A reactive service answers with a publisher rather than a value, so a
 * procedure cannot write its result and complete inline — the call
 * terminates when the publisher does. That inverts the shape of every
 * body, which is why the reactive emission lives here rather than
 * branching inside each blocking one.
 * </p>
 *
 * <p>
 * The wire contract is unchanged: the same {@code .proto} serves both
 * stacks, so a client cannot tell which one is behind it.
 * </p>
 *
 * {@snippet :
 *
 * GrpcReactiveBodyEmitter.append(method, operation, responseType, context);
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcServiceClassGenerator
 * @since  0.9.0
 */
final class GrpcReactiveBodyEmitter {

    /** The pump entry point expanding each published page into its rows. */
    private static final String PAGES = "streamPages";

    /** The pump entry point answering a unary read with its one element, or {@code NOT_FOUND} when there is none. */
    private static final String UNARY = "single";

    private GrpcReactiveBodyEmitter() {

        // Not instantiable
    }

    /**
     * Appends the reactive body of the given procedure.
     *
     * <p>
     * No try/catch surrounds it: a reactive failure surfaces on the
     * subscriber's thread, where a catch around the assembly call would
     * never see it. The pump maps it to a status instead.
     * </p>
     *
     * @param method       the procedure being built.
     * @param operation    the operation the procedure serves.
     * @param responseType the message each element is emitted as.
     * @param context      the shared emission helpers and names.
     */
    static void append(
        final MethodSpec.Builder method, final GrpcOperation operation, final ClassName responseType,
        final GrpcBodyContext context) {

        switch (operation) {

            case FIND_BY_ID -> {

                context.appendDecodeId(method);
                appendPump(method, responseType, context,
                    CodeBlock.of("$N.findById($N)", GrpcBodyContext.SERVICE_FIELD, GrpcBodyContext.ID), UNARY);
            }
            case FIND_BY_BUSINESS_KEY -> {

                context.appendBusinessKey(method);
                appendPump(method, responseType, context, CodeBlock.of("$N.findByBusinessKey($N)",
                    GrpcBodyContext.SERVICE_FIELD, GrpcBodyContext.BUSINESS_KEY), UNARY);
            }
            case FIND_ALL -> appendFindAll(method, responseType, context);
            case SAVE -> {

                context.appendBuildModel(method, false);
                appendPump(method, responseType, context,
                    CodeBlock.of("$N.save($N)", GrpcBodyContext.SERVICE_FIELD, GrpcBodyContext.MODEL), UNARY);
            }
            case UPDATE_BY_ID -> {

                context.appendDecodeId(method);
                context.appendBuildModel(method, true);
                appendPump(method, responseType, context, CodeBlock.of("$N.updateById($N, $N)",
                    GrpcBodyContext.SERVICE_FIELD, GrpcBodyContext.ID, GrpcBodyContext.MODEL), UNARY);
            }
            default -> appendDeleteById(method, responseType, context);
        }
    }

    /**
     * Streams the page's rows, flattening the publisher of pages the
     * reactive read returns.
     *
     * @param method       the procedure being built.
     * @param responseType the message each row is emitted as.
     * @param context      the shared emission helpers and names.
     */
    private static void appendFindAll(
        final MethodSpec.Builder method, final ClassName responseType, final GrpcBodyContext context) {

        context.appendPageSizeFallback(method);
        appendPump(method, responseType, context,
            CodeBlock.of("$N.findAllPage($T.empty(), $T.of($T.ofSize(size), $T.unsorted()))",
                GrpcBodyContext.SERVICE_FIELD, GrpcClassNames.FILTER_REQUEST, GrpcClassNames.FIND_ALL_QUERY,
                GrpcClassNames.PAGE_REQUEST, GrpcClassNames.ORDER),
            PAGES);
    }

    /**
     * Completes the call from an empty publisher.
     *
     * <p>
     * A reactive delete publishes nothing, so there is no element to map —
     * the acknowledgement is written when the publisher completes.
     * </p>
     *
     * @param method       the procedure being built.
     * @param responseType the acknowledgement message.
     * @param context      the shared emission helpers and names.
     */
    private static void appendDeleteById(
        final MethodSpec.Builder method, final ClassName responseType, final GrpcBodyContext context) {

        context.appendDecodeId(method);
        method.addStatement("$T.acknowledge($N.deleteById($N), $N, () -> $T.newBuilder().$N(true).build())",
            GrpcClassNames.GRPC_PUBLISHER_PUMP, GrpcBodyContext.SERVICE_FIELD, GrpcBodyContext.ID,
            GrpcBodyContext.OBSERVER, responseType, GrpcNames.setter(GrpcProtoRenderer.DELETED_FIELD, false));
    }

    /**
     * Pumps a publisher's elements onto the response observer.
     *
     * @param method       the procedure being built.
     * @param responseType the message each element is emitted as.
     * @param context      the shared emission helpers and names.
     * @param source       the expression producing the publisher.
     * @param pump         the pump entry point: a unary read answering one element or {@code NOT_FOUND}, a stream of
     *                     elements, or a stream of pages flattened into rows.
     */
    private static void appendPump(
        final MethodSpec.Builder method, final ClassName responseType, final GrpcBodyContext context,
        final CodeBlock source, final String pump) {

        method.addStatement("$T.$N($L, $N, $N -> $T.newBuilder().$N($L).build())", GrpcClassNames.GRPC_PUBLISHER_PUMP,
            pump, source, GrpcBodyContext.OBSERVER, GrpcBodyContext.RESULT, responseType,
            GrpcNames.setter(GrpcProtoRenderer.PAYLOAD_FIELD, false), context.messageOf(GrpcBodyContext.RESULT));
    }
}
