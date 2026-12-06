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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.graphql;

import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.springframework.validation.BindException;

import dev.daymor.ultimanexus.jvm.application.contract.graphql.GraphQlError;
import dev.daymor.ultimanexus.jvm.application.contract.graphql.GraphQlErrorType;
import dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException;
import dev.daymor.ultimanexus.jvm.application.exception.SafeMessage;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAccessDeniedException;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAuthenticationRequiredException;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GraphQlErrorMapper}, focused on the
 * classification a client branches on and on not leaking internal
 * detail.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GraphQlErrorMapperTest {

    /** The entity name used in the not-found cases. */
    private static final String ENTITY = "Order";

    /** The downstream answer a call failure carries, which must never reach the caller. */
    private static final String DOWNSTREAM_ANSWER = "billing answered 500 at http://billing.internal/invoices";

    /** The message a persistence layer wraps a refused statement in. */
    private static final String STATEMENT_FAILURE = "could not execute statement";

    /** The message a driver puts on a foreign-key violation, schema names and all. */
    private static final String FOREIGN_KEY_SQL
        = "insert or update on table \"orders\" violates foreign key constraint \"orders_customer_id_fkey\"";

    /** The message a driver puts on a check violation, schema names and all. */
    private static final String CHECK_SQL
        = "new row for relation \"orders\" violates check constraint \"orders_quantity_check\"";

    @Test
    void shouldClassifyAsNotFoundWhenTheEntityIsMissing() {

        final GraphQlError error = GraphQlErrorMapper.toError(new NotFoundException(ENTITY));

        assertThat(error.type()).isEqualTo(GraphQlErrorType.NOT_FOUND);
    }

    @Test
    void shouldClassifyAsForbiddenWhenRestrictedFieldIsWritten() {

        final GraphQlError error = GraphQlErrorMapper.toError(new RestrictedFieldWriteException("secret"));

        assertThat(error.type()).isEqualTo(GraphQlErrorType.FORBIDDEN);
    }

    @Test
    void shouldClassifyAsForbiddenWhenSubjectAccessIsDenied() {

        final GraphQlError error = GraphQlErrorMapper.toError(new SubjectAccessDeniedException());

        assertThat(error.type()).isEqualTo(GraphQlErrorType.FORBIDDEN);
    }

    @Test
    void shouldClassifyAsUnauthorizedWhenNobodyIsSignedInToSubjectRequest() {

        final GraphQlError error = GraphQlErrorMapper.toError(new SubjectAuthenticationRequiredException());

        assertThat(error.type()).isEqualTo(GraphQlErrorType.UNAUTHORIZED);
    }

    @Test
    void shouldClassifyAsBadRequestWhenTheRequestNamesNoTenant() {

        final GraphQlError error = GraphQlErrorMapper.toError(new TenantRequiredException());

        assertThat(error.type()).isEqualTo(GraphQlErrorType.BAD_REQUEST);
    }

    @Test
    void shouldClassifyAsBadRequestWhenTheMissingTenantArrivesWrapped() {

        final GraphQlError error = GraphQlErrorMapper
            .toError(new IllegalStateException("Could not open JPA EntityManager", new TenantRequiredException()));

        assertThat(error.type()).isEqualTo(GraphQlErrorType.BAD_REQUEST);
        assertThat(error.extensions()).containsEntry(GraphQlErrorMapper.CODE_EXTENSION,
            TenantRequiredException.TENANT_REQUIRED_CODE);
    }

    @Test
    void shouldCarryTheFrameworkCodeWhenTheExceptionIsRecognised() {

        final GraphQlError error = GraphQlErrorMapper.toError(new NotFoundException(ENTITY));

        assertThat(error.extensions()).containsKey(GraphQlErrorMapper.CODE_EXTENSION);
    }

    @Test
    void shouldReportBadRequestInSafeWordingWhenAnArgumentDoesNotConvert() {

        final BindException failure = new BindException(new Object(), "input");
        failure.reject("typeMismatch", "Failed to convert 'not-a-uuid' to java.util.UUID");

        final GraphQlError error = GraphQlErrorMapper.toError(failure);

        // The binder's message names the rejected value and the target type, neither of which the caller should see.
        assertThat(error).extracting(GraphQlError::type, GraphQlError::message)
            .containsExactly(GraphQlErrorType.BAD_REQUEST, SafeMessage.BAD_REQUEST);
    }

    @Test
    void shouldReplaceTheMessageWhenTheExceptionIsUnrecognised() {

        final GraphQlError error
            = GraphQlErrorMapper.toError(new IllegalStateException("connection to 10.0.0.4:5432 refused"));

        // An arbitrary exception's message is how host names, SQL fragments, and stack detail leak to a caller.
        assertThat(error.type()).isEqualTo(GraphQlErrorType.INTERNAL_ERROR);
        assertThat(error.message()).isEqualTo(GraphQlErrorMapper.GENERIC_MESSAGE);
    }

    @Test
    void shouldKeepTheFrameworkMessageWhenTheExceptionIsRecognised() {

        final GraphQlError error = GraphQlErrorMapper.toError(new NotFoundException(ENTITY));

        assertThat(error.message()).contains(ENTITY);
    }

    @Test
    void shouldReportBadRequestWhenTheStoreRefusesMissingValue() {

        final RuntimeException failure = new IllegalStateException(STATEMENT_FAILURE,
            new SQLException("null value in column \"reference\"", "23502"));

        final GraphQlError error = GraphQlErrorMapper.toError(failure);

        assertThat(error.type()).isEqualTo(GraphQlErrorType.BAD_REQUEST);
        assertThat(error.message()).isEqualTo(SafeMessage.MISSING_VALUE);
    }

    @Test
    void shouldReportConflictWhenTheStoreRefusesBrokenReferenceDeepInCauseChain() {

        final RuntimeException failure = new IllegalStateException(STATEMENT_FAILURE,
            new IllegalStateException(new SQLException(FOREIGN_KEY_SQL, "23503")));

        final GraphQlError error = GraphQlErrorMapper.toError(failure);

        assertThat(error.type()).isEqualTo(GraphQlErrorType.CONFLICT);
        assertThat(error.message()).isEqualTo(SafeMessage.BROKEN_REFERENCE).doesNotContain("fkey");
    }

    @Test
    void shouldReportBadRequestWhenTheStoreRefusesDisallowedValueDeepInCauseChain() {

        final RuntimeException failure = new IllegalStateException(STATEMENT_FAILURE,
            new IllegalStateException(new SQLException(CHECK_SQL, "23514")));

        final GraphQlError error = GraphQlErrorMapper.toError(failure);

        assertThat(error.type()).isEqualTo(GraphQlErrorType.BAD_REQUEST);
        assertThat(error.message()).isEqualTo(SafeMessage.DISALLOWED_VALUE).doesNotContain("quantity");
    }

    @Test
    void shouldClassifyAsUnavailableWhenAnOutboundCallFailedDeepInCauseChain() {

        final GraphQlError error = GraphQlErrorMapper
            .toError(new IllegalStateException(STATEMENT_FAILURE, new HttpClientException(DOWNSTREAM_ANSWER)));

        assertThat(error.type()).isEqualTo(GraphQlErrorType.UNAVAILABLE);
    }

    @Test
    void shouldWithholdTheDownstreamAnswerWhenAnOutboundCallFailed() {

        final GraphQlError error = GraphQlErrorMapper.toError(new HttpClientException(DOWNSTREAM_ANSWER));

        assertThat(error.message()).isEqualTo(SafeMessage.UPSTREAM_FAILURE);
    }
}
