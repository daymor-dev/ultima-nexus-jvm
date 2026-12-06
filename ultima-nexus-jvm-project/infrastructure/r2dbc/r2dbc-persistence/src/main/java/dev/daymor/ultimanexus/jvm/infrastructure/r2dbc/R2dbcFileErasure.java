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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.NoTransactionException;
import org.springframework.transaction.reactive.TransactionSynchronization;
import org.springframework.transaction.reactive.TransactionSynchronizationManager;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStoragePort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Erases an owner's rows together with the stored files hanging off them: the files' rows go first, then
 * the owner's rows, and the stored objects are deleted only once the transaction has committed.
 *
 * <p>
 * A row removal rolls back with its transaction; an object deletion does not. Deleting the objects while
 * the transaction is still open would lose them for good when it rolls back and leave rows pointing at
 * nothing, so their deletion is registered to run after the commit. Outside a transaction there is nothing
 * to wait for and they are deleted at once. Every object is tried even when one fails, and the failure is
 * signalled once all were tried: the rows are already gone by then, so it names objects to clean up, never
 * data to recover. Nothing here opens a transaction: the returned publisher joins the subscriber's.
 * </p>
 *
 * {@snippet :
 *
 * Mono<Long> erased = R2dbcFileErasure.erase(fileStoragePort, ids, List.of(audioFileAttachments::detachAll), erasure);
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcOwnerErasure
 * @since  0.9.0
 */
public final class R2dbcFileErasure {

    /** Where an object left behind is reported. */
    private static final Logger LOGGER = LoggerFactory.getLogger(R2dbcFileErasure.class);

    /** The name of the object store argument. */
    private static final String STORAGE = "storage";

    /** The name of the detachers argument. */
    private static final String DETACHERS = "detachers";

    private R2dbcFileErasure() {

        // Not instantiable
    }

    /**
     * Removes the files of every owned row, erases the rows, then schedules the unused objects for deletion.
     *
     * @param  <K>       the owned entity's id type.
     * @param  storage   where the objects live.
     * @param  ids       the ids of the owner's rows, read before anything is removed.
     * @param  detachers per attachment, removes a row's files and answers the objects left unused.
     * @param  erasure   erases the owner's rows; subscribed to only after the files' rows are gone.
     * @return           how many owned rows were erased.
     */
    public static <K> Mono<Long> erase(
        final ReactiveFileStoragePort storage, final Mono<List<K>> ids,
        final List<Function<K, Mono<List<FileRef>>>> detachers, final Mono<Long> erasure) {

        Objects.requireNonNull(storage, STORAGE);
        Objects.requireNonNull(ids, "ids");
        Objects.requireNonNull(detachers, DETACHERS);
        Objects.requireNonNull(erasure, "erasure");

        return ids.flatMapMany(Flux::fromIterable)
            .concatMap(id -> Flux.fromIterable(detachers).concatMap(detacher -> detacher.apply(id)))
            .flatMapIterable(Function.identity())
            .collectList()
            .flatMap(abandoned -> erasure.flatMap(erased -> deleteAfterCommit(storage, abandoned).thenReturn(erased)));
    }

    /**
     * Deletes one row, then removes its files: their rows in the same transaction, the unused objects once it
     * has committed.
     *
     * <p>
     * The row is deleted first, so an id that addresses no row or a refused write leaves the attachments
     * untouched. An object the store cannot delete is logged and does not fail the returned publisher: the
     * row is gone for good by then.
     * </p>
     *
     * @param  <K>       the owned entity's id type.
     * @param  storage   where the objects live.
     * @param  id        the id of the row being deleted.
     * @param  detachers per attachment, removes a row's files and answers the objects left unused.
     * @param  deletion  deletes the row.
     * @return           completion once the row and the files' rows are gone.
     */
    public static <K> Mono<Void> cascade(
        final ReactiveFileStoragePort storage, final K id, final List<Function<K, Mono<List<FileRef>>>> detachers,
        final Mono<Void> deletion) {

        Objects.requireNonNull(storage, STORAGE);
        Objects.requireNonNull(detachers, DETACHERS);
        Objects.requireNonNull(deletion, "deletion");

        return deletion
            .then(Mono.defer(() -> Flux.fromIterable(detachers)
                .concatMap(detacher -> detacher.apply(id))
                .flatMapIterable(Function.identity())
                .collectList()))
            .flatMap(abandoned -> runAfterCommit(abandoned.isEmpty(), deleteAllLogged(storage, abandoned)));
    }

    private static Mono<Void> deleteAfterCommit(final ReactiveFileStoragePort storage, final List<FileRef> objects) {

        return runAfterCommit(objects.isEmpty(), deleteAll(storage, objects));
    }

    private static Mono<Void> runAfterCommit(final boolean nothing, final Mono<Void> removal) {

        if (nothing) {

            return Mono.empty();
        }
        return TransactionSynchronizationManager.forCurrentTransaction()
            .doOnNext(transaction -> transaction.registerSynchronization(new TransactionSynchronization() {

                @Override
                public Mono<Void> afterCommit() {

                    return removal;
                }
            }))
            .then()
            .onErrorResume(NoTransactionException.class, absent -> removal);
    }

    private static Mono<Void> deleteAllLogged(final ReactiveFileStoragePort storage, final List<FileRef> objects) {

        return deleteAll(storage, objects).onErrorResume(failure -> {

            LOGGER.error("Deleting the stored objects of removed rows failed; some of these may remain in storage: {}",
                objects, failure);
            return Mono.empty();
        });
    }

    private static Mono<Void> deleteAll(final ReactiveFileStoragePort storage, final List<FileRef> objects) {

        return Flux.fromIterable(objects)
            .concatMapDelayError(object -> ReactorFlow.toMono(storage.delete(object)))
            .then();
    }
}
