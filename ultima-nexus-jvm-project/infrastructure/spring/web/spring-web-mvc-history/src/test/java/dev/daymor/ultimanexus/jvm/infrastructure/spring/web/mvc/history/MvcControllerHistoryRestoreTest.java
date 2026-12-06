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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.history;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.history.AuditedRef;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryQuery;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryStrategy;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.history.HistoryRestoreRequests;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.readable.MvcControllerFindById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable.MvcControllerUpdateById;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willReturn;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link MvcControllerHistoryRestore}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class MvcControllerHistoryRestoreTest {

    /** The identifier of the order the tests restore. */
    private static final Long ID = 42L;

    /** The revision the tests restore. */
    private static final long REVISION = 2L;

    /** The version the caller last read. */
    private static final String IF_MATCH = "\"3\"";

    /** The audited entity's name. */
    private static final String ENTITY = "Order";

    /** The reference the revision recorded. */
    private static final String RESTORED = "ORD-1";

    /** The restorable field. */
    private static final String REFERENCE = "reference";

    /** The restricted field. */
    private static final String DISCOUNT = "discount";

    /** The revision as recorded. */
    private static final HistoryRecord RECORDED = HistoryRecord.of(AuditedRef.of(ENTITY, "42", null), REVISION,
        EventType.UPDATED, "alice", Instant.parse("2026-11-13T10:00:00Z"), Map.of(REFERENCE, RESTORED));

    /** The trail. */
    @Mock
    private HistoryPort historyPort;

    /** The restore request builder. */
    @Mock
    private HistoryRestoreRequests restoreRequests;

    /** The entity's read. */
    @Mock
    private MvcControllerFindById<Long, Long, Order> reader;

    /** The entity's replace. */
    @Mock
    private MvcControllerUpdateById<Long, Long, OrderRequest, Order> writer;

    @Test
    void shouldReplaceTheEntityWithTheRecordedFieldsWhenRevisionExists() {

        // Arrange
        final Order current = new Order(ID, "ORD-2");
        final OrderRequest request = new OrderRequest(RESTORED);
        final ResponseEntity<?> replaced = ResponseEntity.ok(new Order(ID, RESTORED));
        given(historyPort.findRevision(HistoryQuery.ofRevision(RECORDED.ref(), REVISION)))
            .willReturn(Optional.of(RECORDED));
        willReturn(ResponseEntity.ok(current)).given(reader).findById(ID, null, null);
        given(
            restoreRequests.restoredRequest(current, RECORDED, Set.of(REFERENCE), Set.of(DISCOUNT), OrderRequest.class))
            .willReturn(request);
        willReturn(replaced).given(writer).updateById(ID, request, IF_MATCH, null);

        // Act
        final ResponseEntity<?> answer = controller().restoreRevision("42", REVISION, IF_MATCH, null);

        // Assert
        assertThat(answer).isSameAs(replaced);
    }

    @Test
    void shouldAnswerNotFoundWithoutWritingWhenRevisionWasNeverRecorded() {

        // Arrange
        given(historyPort.findRevision(HistoryQuery.ofRevision(RECORDED.ref(), REVISION))).willReturn(Optional.empty());

        // Act
        final ResponseEntity<?> answer = controller().restoreRevision("42", REVISION, null, null);

        // Assert
        assertThat(answer.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        then(writer).should(never()).updateById(any(), any(), any(), any());
    }

    @Test
    void shouldAnswerTheReadWhenEntityCannotBeReadNow() {

        // Arrange
        final ResponseEntity<?> gone = ResponseEntity.notFound().build();
        given(historyPort.findRevision(HistoryQuery.ofRevision(RECORDED.ref(), REVISION)))
            .willReturn(Optional.of(RECORDED));
        willReturn(gone).given(reader).findById(ID, null, null);

        // Act
        final ResponseEntity<?> answer = controller().restoreRevision("42", REVISION, null, null);

        // Assert
        assertThat(answer).isSameAs(gone);
        then(writer).should(never()).updateById(any(), any(), any(), any());
    }

    @Test
    void shouldReadNothingWhenTrailIsNotReadable() {

        // Arrange
        final MvcControllerHistoryRestore<Long, OrderRequest> controller = new Controller(true);

        // Act + Assert
        assertThatIllegalStateException().isThrownBy(() -> controller.restoreRevision("42", REVISION, null, null));
        then(historyPort).shouldHaveNoInteractions();
    }

    private MvcControllerHistoryRestore<Long, OrderRequest> controller() {

        return new Controller(false);
    }

    /**
     * The entity.
     *
     * @param id        the identifier.
     * @param reference the reference.
     */
    record Order(Long id, String reference) implements Identifiable<Long> {

        @Override
        public Long getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<Long> other) {

            return id.compareTo(other.getId());
        }
    }

    /**
     * The entity's replace request.
     *
     * @param reference the reference.
     */
    record OrderRequest(String reference) {

    }

    /** A controller over the test's collaborators. */
    private final class Controller implements MvcControllerHistoryRestore<Long, OrderRequest> {

        /** Whether the trail is refused to the caller. */
        private final boolean refused;

        Controller(final boolean refused) {

            this.refused = refused;
        }

        @Override
        public HistoryPort getHistoryPort() {

            return historyPort;
        }

        @Override
        public String historyEntityType() {

            return ENTITY;
        }

        @Override
        public void requireTrailReadable(final String id) {

            if (refused) {

                throw new IllegalStateException("not yours");
            }
        }

        @Override
        public HistoryStrategy historyStrategy() {

            return HistoryStrategy.SNAPSHOT;
        }

        @Override
        public HistoryRestoreRequests getHistoryRestoreRequests() {

            return restoreRequests;
        }

        @Override
        public MvcControllerFindById<Long, ?, ?> restoreReader() {

            return reader;
        }

        @Override
        public MvcControllerUpdateById<Long, ?, OrderRequest, ?> restoreWriter() {

            return writer;
        }

        @Override
        public Long restoreIdentifier(final String id) {

            return Long.valueOf(id);
        }

        @Override
        public Set<String> restorableFields() {

            return Set.of(REFERENCE);
        }

        @Override
        public Set<String> withheldFields() {

            return Set.of(DISCOUNT);
        }

        @Override
        public Class<OrderRequest> restoreRequestType() {

            return OrderRequest.class;
        }
    }
}
