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

package dev.daymor.ultimanexus.jvm.infrastructure.grpc;

import java.sql.SQLException;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionNotSupportedException;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;
import dev.daymor.ultimanexus.jvm.application.exception.SafeMessage;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAccessDeniedException;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAuthenticationRequiredException;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;
import dev.daymor.ultimanexus.jvm.application.exception.TransitionRejectedException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that a framework exception reaches a gRPC client as the
 * standard status its REST peer would have expressed as a status code.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcErrorMapperTest {

    /** The message a persistence layer wraps a refused statement in. */
    private static final String STATEMENT_FAILURE = "could not execute statement";

    /** The downstream answer a call failure carries, which must never reach the caller. */
    private static final String DOWNSTREAM_ANSWER = "billing answered 500 at http://billing.internal/invoices";

    /** The message a test exception carries. */
    private static final String MESSAGE = "No such order";

    /** The entity a not-found failure names. */
    private static final String ENTITY = "Order";

    /** The message a driver puts on a foreign-key violation, schema names and all. */
    private static final String FOREIGN_KEY_SQL
        = "insert or update on table \"orders\" violates foreign key constraint \"orders_customer_id_fkey\"";

    /** The message a driver puts on a check violation, schema names and all. */
    private static final String CHECK_SQL
        = "new row for relation \"orders\" violates check constraint \"orders_quantity_check\"";

    @Test
    void shouldReportNotFoundWhenEntityIsMissing() {

        final NotFoundException cause = new NotFoundException(ENTITY);

        final StatusRuntimeException exception = GrpcErrorMapper.toStatusException(cause);

        assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.NOT_FOUND);
        assertThat(exception.getStatus().getDescription()).isEqualTo(cause.getMessage()).contains(ENTITY);
    }

    @Test
    void shouldReportInvalidArgumentWhenInputIsRejected() {

        final StatusRuntimeException exception = GrpcErrorMapper.toStatusException(new InvalidInputException(MESSAGE));

        assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
    }

    @Test
    void shouldReportInvalidArgumentWhenTheMissingTenantArrivesWrapped() {

        final StatusRuntimeException exception = GrpcErrorMapper.toStatusException(
            new IllegalStateException("Could not open JPA EntityManager", new TenantRequiredException()));

        assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
        assertThat(exception.getTrailers()).isNotNull();
        assertThat(exception.getTrailers().get(GrpcErrorMapper.CODE_KEY))
            .isEqualTo(TenantRequiredException.TENANT_REQUIRED_CODE);
    }

    @Test
    void shouldReportFailedPreconditionWhenTransitionIsRejected() {

        final StatusRuntimeException exception
            = GrpcErrorMapper.toStatusException(new TransitionRejectedException(MESSAGE));

        assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.FAILED_PRECONDITION);
    }

    @Test
    void shouldReportUnimplementedWhenTheStoreCannotEvaluatePrecondition() {

        final StatusRuntimeException exception
            = GrpcErrorMapper.toStatusException(new PreconditionNotSupportedException(ENTITY));

        assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.UNIMPLEMENTED);
    }

    @Test
    void shouldReportPermissionDeniedWhenTheRowBelongsToAnotherOwner() {

        final StatusRuntimeException exception
            = GrpcErrorMapper.toStatusException(new RowOwnershipViolationException(ENTITY));

        assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.PERMISSION_DENIED);
    }

    @Test
    void shouldReportPermissionDeniedWhenSubjectAccessIsDenied() {

        final StatusRuntimeException exception = GrpcErrorMapper.toStatusException(new SubjectAccessDeniedException());

        assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.PERMISSION_DENIED);
    }

    @Test
    void shouldReportUnauthenticatedWhenNobodyIsSignedInToSubjectRequest() {

        final StatusRuntimeException exception
            = GrpcErrorMapper.toStatusException(new SubjectAuthenticationRequiredException());

        assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.UNAUTHENTICATED);
    }

    @Test
    void shouldReportInvalidArgumentWhenTheRequestNamesNoTenant() {

        final StatusRuntimeException exception = GrpcErrorMapper.toStatusException(new TenantRequiredException());

        assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
    }

    @Test
    void shouldCarryTheFrameworkCodeInTheTrailersWhenRecognised() {

        final NotFoundException cause = new NotFoundException(ENTITY);

        final StatusRuntimeException exception = GrpcErrorMapper.toStatusException(cause);

        assertThat(exception.getTrailers()).isNotNull();
        assertThat(exception.getTrailers().get(GrpcErrorMapper.CODE_KEY)).isEqualTo(cause.getCode());
    }

    @Test
    void shouldWithholdTheDetailWhenTheFailureIsUnrecognised() {

        final StatusRuntimeException exception
            = GrpcErrorMapper.toStatusException(new IllegalStateException("connection refused to 10.0.0.7:5432"));

        assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.INTERNAL);
        assertThat(exception.getStatus().getDescription()).isEqualTo(GrpcErrorMapper.GENERIC_MESSAGE);
    }

    @Test
    void shouldReportInvalidArgumentWhenTheStoreRefusesMissingValue() {

        final RuntimeException failure = new IllegalStateException(STATEMENT_FAILURE,
            new SQLException("null value in column \"reference\"", "23502"));

        final StatusRuntimeException exception = GrpcErrorMapper.toStatusException(failure);

        assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
        assertThat(exception.getStatus().getDescription()).isEqualTo(SafeMessage.MISSING_VALUE);
    }

    @Test
    void shouldReportAlreadyExistsWhenTheStoreRefusesRepeatedUniqueValue() {

        final RuntimeException failure
            = new IllegalStateException(STATEMENT_FAILURE, new SQLException("duplicate key", "23505"));

        final StatusRuntimeException exception = GrpcErrorMapper.toStatusException(failure);

        assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.ALREADY_EXISTS);
    }

    @Test
    void shouldReportFailedPreconditionWhenTheStoreRefusesBrokenReferenceDeepInCauseChain() {

        final RuntimeException failure = new IllegalStateException(STATEMENT_FAILURE,
            new IllegalStateException(new SQLException(FOREIGN_KEY_SQL, "23503")));

        final StatusRuntimeException exception = GrpcErrorMapper.toStatusException(failure);

        assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.FAILED_PRECONDITION);
        assertThat(exception.getStatus().getDescription()).isEqualTo(SafeMessage.BROKEN_REFERENCE)
            .doesNotContain("fkey");
    }

    @Test
    void shouldReportInvalidArgumentWhenTheStoreRefusesDisallowedValueDeepInCauseChain() {

        final RuntimeException failure = new IllegalStateException(STATEMENT_FAILURE,
            new IllegalStateException(new SQLException(CHECK_SQL, "23514")));

        final StatusRuntimeException exception = GrpcErrorMapper.toStatusException(failure);

        assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
        assertThat(exception.getStatus().getDescription()).isEqualTo(SafeMessage.DISALLOWED_VALUE)
            .doesNotContain("quantity");
    }

    @Test
    void shouldReportUnavailableWhenAnOutboundCallFailedDeepInCauseChain() {

        final RuntimeException failure
            = new IllegalStateException(STATEMENT_FAILURE, new HttpClientException(DOWNSTREAM_ANSWER));

        final StatusRuntimeException exception = GrpcErrorMapper.toStatusException(failure);

        assertThat(exception.getStatus().getCode()).isEqualTo(Status.Code.UNAVAILABLE);
    }

    @Test
    void shouldWithholdTheDownstreamAnswerWhenAnOutboundCallFailed() {

        final StatusRuntimeException exception
            = GrpcErrorMapper.toStatusException(new HttpClientException(DOWNSTREAM_ANSWER));

        assertThat(exception.getStatus().getDescription()).isEqualTo(SafeMessage.UPSTREAM_FAILURE);
    }
}
