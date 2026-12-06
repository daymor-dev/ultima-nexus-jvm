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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.history;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Path;
import jakarta.validation.Validator;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.history.AuditedRef;
import dev.daymor.ultimanexus.jvm.application.contract.history.HistoryRecord;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link HistoryRestoreRequests}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class HistoryRestoreRequestsTest {

    /** The order the tests restore. */
    private static final String ID = "7f3c1a52-1f6b-4a0f-9a55-0d6b4e0f0a11";

    /** The artist the order points at now, a relationship the trail does not record. */
    private static final String ARTIST = "1b2c3d4e-0000-4000-8000-000000000001";

    /** The reference an earlier revision recorded. */
    private static final String RESTORED_REFERENCE = "ORD-1";

    /** The note the order holds now. */
    private static final String CURRENT_NOTE = "current note";

    /** The discount the order holds now. */
    private static final int CURRENT_DISCOUNT = 10;

    /** The version the order is at now. */
    private static final long CURRENT_VERSION = 3L;

    /** A field the request no longer has. */
    private static final String RETIRED = "retired";

    /** The part of the refusal that says the recorded values do not fit. */
    private static final String NO_LONGER_FIT = "no longer fit";

    /** The restorable reference field. */
    private static final String REFERENCE = "reference";

    /** The restorable note field. */
    private static final String NOTE = "note";

    /** The restricted discount field. */
    private static final String DISCOUNT = "discount";

    /** A discount an earlier revision recorded, which a restore must not put back. */
    private static final int RECORDED_DISCOUNT = 50;

    /** The instant the revisions are recorded at. */
    private static final Instant AT = Instant.parse("2026-11-13T10:00:00Z");

    /** The application's mapper. */
    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    /** The bean validator. */
    @Mock
    private Validator validator;

    /** A violation the validator reports. */
    @Mock
    private ConstraintViolation<OrderRequest> violation;

    /** The path of the violated field. */
    @Mock
    private Path path;

    @Test
    void shouldPutBackRecordedFieldsAndKeepTheRestWhenRevisionIsRestored() {

        // Arrange
        final HistoryRestoreRequests requests = new HistoryRestoreRequests(objectMapper, validator);
        final OrderRequest expected = new OrderRequest(RESTORED_REFERENCE, null, UUID.fromString(ARTIST), null);
        given(validator.validate(expected)).willReturn(Set.of());

        // Act
        final OrderRequest request = requests.restoredRequest(current(), revision(EventType.UPDATED, clearedNote()),
            Set.of(REFERENCE, NOTE), Set.of(DISCOUNT), OrderRequest.class);

        // Assert
        assertThat(request).isEqualTo(expected);
    }

    @Test
    void shouldKeepTheCurrentValueWhenRevisionDidNotRecordTheField() {

        // Arrange
        final HistoryRestoreRequests requests = new HistoryRestoreRequests(objectMapper, validator);
        final OrderRequest expected = new OrderRequest(RESTORED_REFERENCE, CURRENT_NOTE, UUID.fromString(ARTIST), null);
        given(validator.validate(expected)).willReturn(Set.of());

        // Act
        final OrderRequest request
            = requests.restoredRequest(current(), revision(EventType.UPDATED, Map.of(REFERENCE, RESTORED_REFERENCE)),
                Set.of(REFERENCE, NOTE), Set.of(DISCOUNT), OrderRequest.class);

        // Assert
        assertThat(request).isEqualTo(expected);
    }

    @Test
    void shouldIgnoreResponseOnlyPropertiesWhenApplicationMapperRejectsUnknownProperties() {

        // Arrange
        final ObjectMapper strictMapper
            = JsonMapper.builder().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
        final HistoryRestoreRequests requests = new HistoryRestoreRequests(strictMapper, validator);
        final OrderRequest expected = new OrderRequest(RESTORED_REFERENCE, null, UUID.fromString(ARTIST), null);
        given(validator.validate(expected)).willReturn(Set.of());

        // Act
        final OrderRequest request = requests.restoredRequest(current(), revision(EventType.UPDATED, clearedNote()),
            Set.of(REFERENCE, NOTE), Set.of(DISCOUNT), OrderRequest.class);

        // Assert
        assertThat(request).isEqualTo(expected);
    }

    @Test
    void shouldStillRefuseRecordedFieldTheRequestNoLongerHasWhenApplicationMapperRejectsUnknownProperties() {

        // Arrange
        final ObjectMapper strictMapper
            = JsonMapper.builder().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
        final HistoryRestoreRequests requests = new HistoryRestoreRequests(strictMapper, validator);

        // Act + Assert
        assertThatThrownBy(() -> requests.restoredRequest(current(), revision(EventType.UPDATED, Map.of(RETIRED, "x")),
            Set.of(RETIRED), Set.of(DISCOUNT), OrderRequest.class)).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(NO_LONGER_FIT);
    }

    @Test
    void shouldRefuseWhenRevisionRecordsDelete() {

        // Arrange
        final HistoryRestoreRequests requests = new HistoryRestoreRequests(objectMapper, validator);

        // Act + Assert
        assertThatThrownBy(() -> requests.restoredRequest(current(), revision(EventType.DELETED, Map.of()),
            Set.of(REFERENCE), Set.of(), OrderRequest.class)).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining("records a delete");
        then(validator).should(never()).validate(any());
    }

    @Test
    void shouldRefuseWhenRestoredRequestIsNotValid() {

        // Arrange
        final HistoryRestoreRequests requests = new HistoryRestoreRequests(objectMapper, validator);
        given(path.toString()).willReturn(REFERENCE);
        given(violation.getPropertyPath()).willReturn(path);
        given(violation.getMessage()).willReturn("must not be blank");
        given(validator.validate(new OrderRequest("", CURRENT_NOTE, UUID.fromString(ARTIST), null)))
            .willReturn(Set.of(violation));

        // Act + Assert
        assertThatThrownBy(() -> requests.restoredRequest(current(), revision(EventType.UPDATED, Map.of(REFERENCE, "")),
            Set.of(REFERENCE), Set.of(DISCOUNT), OrderRequest.class)).isInstanceOf(InvalidInputException.class)
            .hasMessage("Revision 2 cannot be restored: reference must not be blank");
    }

    @Test
    void shouldRefuseWhenRecordedValueNoLongerFitsTheRequest() {

        // Arrange
        final HistoryRestoreRequests requests = new HistoryRestoreRequests(objectMapper, validator);

        // Act + Assert
        assertThatThrownBy(() -> requests.restoredRequest(current(),
            revision(EventType.UPDATED, Map.of(REFERENCE, Map.of(NOTE, CURRENT_NOTE))), Set.of(REFERENCE),
            Set.of(DISCOUNT), OrderRequest.class)).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(NO_LONGER_FIT);
    }

    @Test
    void shouldSkipValidationWhenApplicationValidatesNothing() {

        // Arrange
        final HistoryRestoreRequests requests = new HistoryRestoreRequests(objectMapper, null);

        // Act
        final OrderRequest request
            = requests.restoredRequest(current(), revision(EventType.UPDATED, Map.of(REFERENCE, "")), Set.of(REFERENCE),
                Set.of(DISCOUNT), OrderRequest.class);

        // Assert
        assertThat(request.reference()).isEmpty();
    }

    private static OrderResponse current() {

        return new OrderResponse(UUID.fromString(ID), "ORD-2", CURRENT_NOTE, UUID.fromString(ARTIST), CURRENT_DISCOUNT,
            CURRENT_VERSION);
    }

    private static HistoryRecord revision(final EventType kind, final Map<String, @Nullable Object> state) {

        return HistoryRecord.of(AuditedRef.of("Order", ID, null), 2, kind, "alice", AT, state);
    }

    private static Map<String, @Nullable Object> clearedNote() {

        final Map<String, @Nullable Object> state = new LinkedHashMap<>();
        state.put(REFERENCE, RESTORED_REFERENCE);
        state.put(NOTE, null);
        state.put(DISCOUNT, RECORDED_DISCOUNT);
        state.put("artist", "not-an-id");
        return state;
    }

    /**
     * The request the restore writes.
     *
     * @param reference the reference.
     * @param note      the note.
     * @param artist    the related artist.
     * @param discount  the restricted discount.
     */
    record OrderRequest(String reference, @Nullable String note, UUID artist, @Nullable Integer discount) {

    }

    /**
     * The entity as the caller reads it.
     *
     * @param id        the identifier.
     * @param reference the reference.
     * @param note      the note.
     * @param artist    the related artist.
     * @param discount  the restricted discount.
     * @param version   the version.
     */
    record OrderResponse(
        UUID id, String reference, @Nullable String note, UUID artist, Integer discount, Long version) {

    }
}
