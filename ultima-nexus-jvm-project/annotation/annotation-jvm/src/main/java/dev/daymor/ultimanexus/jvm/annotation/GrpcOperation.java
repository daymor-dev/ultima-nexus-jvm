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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * One remote procedure a {@link ExposeGrpc} surface may carry.
 *
 * <p>
 * Each constant names one {@code rpc} in the generated {@code .proto}
 * service. Unlike the GraphQL surface, which splits reads and writes into
 * {@code Query} and {@code Mutation} roots, a gRPC service is a flat list
 * of procedures — so these map one-to-one onto the entity's use cases.
 * Naming a subset publishes only those procedures, letting an entity offer
 * full CRUD over REST while exposing reads alone over gRPC.
 * </p>
 *
 * {@snippet :
 * @ExposeGrpc(operations = {
 *     GrpcOperation.FIND_BY_ID, GrpcOperation.FIND_ALL
 * })
 * public record Order(@Nullable UUID id, String reference) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    ExposeGrpc
 * @since  0.9.0
 */
public enum GrpcOperation {

    /**
     * The single-entity read, published as a unary {@code rpc} taking the
     * identifier and returning the entity.
     */
    FIND_BY_ID,

    /**
     * The read by the natural identifier an entity declares with {@code @BusinessKey}, published as a unary
     * {@code rpc} named {@code Get<Entity>ByBusinessKey} whose request carries one field per key property and which
     * returns the entity.
     *
     * <p>
     * A row the caller may not read (another owner's, another tenant's, a soft-deleted one) is answered
     * {@code NOT_FOUND}, exactly as an absent key is. It is published only for an entity that declares a business
     * key.
     * </p>
     */
    FIND_BY_BUSINESS_KEY,

    /**
     * The collection read, published as a <em>server-streaming</em>
     * {@code rpc} that emits one message per entity.
     *
     * <p>
     * Streaming rather than returning a repeated field is what keeps a
     * large result set from having to be materialised in full on either
     * side: the server writes each row as it is read and the client
     * consumes them as they arrive. It is also the procedure that maps
     * onto the reactive stack without an impedance mismatch.
     * </p>
     */
    FIND_ALL,

    /** The create write, published as a unary {@code rpc}. */
    SAVE,

    /**
     * The full-replacement write, published as a unary {@code rpc} taking
     * the identifier and the complete new state.
     */
    UPDATE_BY_ID,

    /**
     * The delete write, published as a unary {@code rpc} returning whether
     * a row was removed.
     */
    DELETE_BY_ID,

    /**
     * The batch create, published as a <em>client-streaming</em>
     * {@code rpc} that takes one message per row and answers once with the
     * batch outcome.
     *
     * <p>
     * Client-streaming is the shape a batch write actually has: the caller
     * pushes rows as it produces them instead of building one enormous
     * request, while the server still applies the whole batch under a
     * single safety policy, transaction, and idempotency key — which is
     * what distinguishes a bulk write from a loop of single writes.
     * </p>
     *
     * <p>
     * Published only for an entity whose bulk surface enables the batch
     * create; naming it on an entity without one has no effect, because
     * there is no use case behind it.
     * </p>
     */
    SAVE_ALL
}
