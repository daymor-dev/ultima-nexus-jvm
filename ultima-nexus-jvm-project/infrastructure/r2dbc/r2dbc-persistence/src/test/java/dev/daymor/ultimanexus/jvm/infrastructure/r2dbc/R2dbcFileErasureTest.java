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

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.reactive.TransactionContext;
import org.springframework.transaction.reactive.TransactionContextManager;
import org.springframework.transaction.reactive.TransactionSynchronization;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.file.ByteRange;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileContent;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStorageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests {@link R2dbcFileErasure}: the files' rows go before the owner's, the objects only after a commit.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcFileErasureTest {

    /** The event recorded when the rows are erased. */
    private static final String ERASE = "erase";

    /** The prefix of the event recorded when an object is deleted. */
    private static final String DELETE = "delete:";

    /** The prefix of the event recorded when a row's files are detached. */
    private static final String DETACH = "detach:";

    /** The key of the first object. */
    private static final String FIRST_KEY = "first";

    /** The key of the second object. */
    private static final String SECOND_KEY = "second";

    /** The event recorded when the first object is deleted. */
    private static final String DELETED_FIRST = DELETE + FIRST_KEY;

    /** The bucket of the fixture objects. */
    private static final String BUCKET = "bucket";

    /** The first fixture object. */
    private static final FileRef FIRST = new FileRef(BUCKET, FIRST_KEY);

    /** The second fixture object. */
    private static final FileRef SECOND = new FileRef(BUCKET, SECOND_KEY);

    @Test
    void shouldRemoveTheFilesOfEveryRowBeforeErasingTheRows() {

        final List<String> events = new ArrayList<>();
        final RecordingStorage storage = new RecordingStorage(events);
        final Function<String, Mono<List<FileRef>>> detacher = id -> Mono.fromSupplier(() -> {

            events.add(DETACH + id);
            return List.of(new FileRef(BUCKET, id));
        });

        final Long erased
            = R2dbcFileErasure.erase(storage, Mono.just(List.of("a", "b")), List.of(detacher), Mono.fromSupplier(() -> {

                events.add(ERASE);
                return 2L;
            })).block();

        assertThat(erased).isEqualTo(2L);
        assertThat(events).containsExactly(DETACH + "a", DETACH + "b", ERASE, DELETE + "a", DELETE + "b");
    }

    @Test
    void shouldKeepTheObjectsUntilTheTransactionCommits() {

        final List<String> events = new ArrayList<>();
        final RecordingStorage storage = new RecordingStorage(events);
        final AtomicReference<TransactionContext> opened = new AtomicReference<>();
        final Mono<Long> erasure = R2dbcFileErasure.erase(storage, Mono.just(List.of("a")),
            List.of(id -> Mono.just(List.of(FIRST))), Mono.just(1L));

        TransactionContextManager.currentContext().doOnNext(context -> {

            context.setSynchronizations(new LinkedHashSet<>());
            opened.set(context);
        })
            .then(erasure)
            .contextWrite(TransactionContextManager.getOrCreateContext())
            .contextWrite(TransactionContextManager.getOrCreateContextHolder())
            .block();
        final TransactionContext context = opened.get();

        assertThat(events).as("nothing is deleted while the transaction is open").isEmpty();

        for (final TransactionSynchronization synchronization: context.getSynchronizations()) {

            synchronization.afterCommit().block();
        }

        assertThat(events).containsExactly(DELETED_FIRST);
    }

    @Test
    void shouldTryEveryObjectBeforeReportingFailure() {

        final List<String> events = new ArrayList<>();
        final RecordingStorage storage = new RecordingStorage(events);
        storage.failing = FIRST;
        final Mono<Long> erasure = R2dbcFileErasure.erase(storage, Mono.just(List.of("a")),
            List.of(id -> Mono.just(List.of(FIRST, SECOND))), Mono.just(1L));

        assertThatThrownBy(erasure::block).isInstanceOf(IllegalStateException.class);
        assertThat(events).containsExactly(DELETE + SECOND_KEY);
    }

    @Test
    void shouldNotTouchTheStoreWhenTheOwnerHasNoFiles() {

        final List<String> events = new ArrayList<>();

        final Long erased
            = R2dbcFileErasure
                .erase(new RecordingStorage(events), Mono.just(List.<String>of()), List.of(id -> Mono.just(List.of())),
                    Mono.just(0L))
                .block();

        assertThat(erased).isZero();
        assertThat(events).isEmpty();
    }

    @Test
    void shouldDetachTheFilesOnlyAfterTheRowIsDeleted() {

        final List<String> events = new ArrayList<>();
        final RecordingStorage storage = new RecordingStorage(events);
        final Function<String, Mono<List<FileRef>>> detacher = id -> Mono.fromSupplier(() -> {

            events.add(DETACH + id);
            return List.of(FIRST);
        });

        R2dbcFileErasure.cascade(storage, "a", List.of(detacher), Mono.fromRunnable(() -> events.add(ERASE))).block();

        assertThat(events).containsExactly(ERASE, DETACH + "a", DELETED_FIRST);
    }

    @Test
    void shouldLeaveTheFilesAloneWhenTheRowCannotBeDeleted() {

        final List<String> events = new ArrayList<>();
        final RecordingStorage storage = new RecordingStorage(events);
        final Mono<Void> cascade = R2dbcFileErasure.cascade(storage, "a", List.of(id -> Mono.just(List.of(FIRST))),
            Mono.<Void>error(new IllegalStateException("not found")));

        assertThatThrownBy(cascade::block).isInstanceOf(IllegalStateException.class);
        assertThat(events).isEmpty();
    }

    @Test
    void shouldNotFailTheDeleteWhenAnObjectCannotBeDeleted() {

        final List<String> events = new ArrayList<>();
        final RecordingStorage storage = new RecordingStorage(events);
        storage.failing = FIRST;

        R2dbcFileErasure.cascade(storage, "a", List.of(id -> Mono.just(List.of(FIRST, SECOND))), Mono.<Void>empty())
            .block();

        assertThat(events).containsExactly(DELETE + SECOND_KEY);
    }

    /** A port recording the objects it was asked to delete. */
    private static final class RecordingStorage implements ReactiveFileStoragePort {

        /** Where each deletion is recorded. */
        private final List<String> events;

        /** An object whose deletion fails. */
        private FileRef failing;

        RecordingStorage(final List<String> events) {

            this.events = events;
        }

        @Override
        public Flow.Publisher<FileRef> store(final ReactiveFileStorageRequest request) {

            throw new UnsupportedOperationException();
        }

        @Override
        public Flow.Publisher<ReactiveFileContent> retrieve(final FileRef ref) {

            throw new UnsupportedOperationException();
        }

        @Override
        public Flow.Publisher<ReactiveFileContent> retrieve(final FileRef ref, final ByteRange range) {

            throw new UnsupportedOperationException();
        }

        @Override
        public Flow.Publisher<Void> delete(final FileRef ref) {

            return ReactorFlow.toFlow(Mono.defer(() -> {

                if (ref.equals(failing)) {

                    return Mono.<Void>error(new IllegalStateException("unreachable"));
                }
                events.add(DELETE + ref.key());
                return Mono.<Void>empty();
            }));
        }
    }
}
