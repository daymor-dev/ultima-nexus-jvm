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

package dev.daymor.ultimanexus.jvm.processor.common.openapi;

import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the §7.2 status-code matrix implemented by
 * {@link DefaultResponseCodeRegistry}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DefaultResponseCodeRegistryTest {

    /** Shared registry instance — stateless. */
    private static final ResponseCodeRegistry REGISTRY = DefaultResponseCodeRegistry.INSTANCE;

    /** {@code 200 OK}. */
    private static final int OK = 200;

    /** {@code 201 Created}. */
    private static final int CREATED = 201;

    /** {@code 204 No Content}. */
    private static final int NO_CONTENT = 204;

    /** {@code 207 Multi-Status} — RFC 4918 bulk-outcome envelope. */
    private static final int MULTI_STATUS = 207;

    /** {@code 400 Bad Request}. */
    private static final int BAD_REQUEST = 400;

    /** {@code 401 Unauthorized}. */
    private static final int UNAUTHORIZED = 401;

    /** {@code 403 Forbidden}. */
    private static final int FORBIDDEN = 403;

    /** {@code 304 Not Modified} (RFC 7232 §4.1). */
    private static final int NOT_MODIFIED = 304;

    /** {@code 404 Not Found}. */
    private static final int NOT_FOUND = 404;

    /** {@code 405 Method Not Allowed}. */
    private static final int METHOD_NOT_ALLOWED = 405;

    /** {@code 409 Conflict}. */
    private static final int CONFLICT = 409;

    /** {@code 412 Precondition Failed}. */
    private static final int PRECONDITION_FAILED = 412;

    /** {@code 415 Unsupported Media Type}. */
    private static final int UNSUPPORTED_MEDIA_TYPE = 415;

    /** {@code 422 Unprocessable Entity}. */
    private static final int UNPROCESSABLE_ENTITY = 422;

    /** {@code 500 Internal Server Error}. */
    private static final int INTERNAL_SERVER_ERROR = 500;

    /**
     * Returns a descriptor with every boolean trigger flipped off
     * for the supplied operation kind.
     *
     * @param  kind the operation kind under test.
     * @return      the corresponding all-false descriptor.
     */
    private static OperationDescriptor bareDescriptor(final OperationKind kind) {

        return new OperationDescriptor(kind, false, false, false, false, false, false);
    }

    /**
     * Projects a response-code set onto its set of HTTP statuses.
     *
     * @param  codes the response codes.
     * @return       the matching status set.
     */
    private static Set<Integer> statuses(final Set<ResponseCode> codes) {

        return codes.stream().map(ResponseCode::status).collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Verifies the per-kind success codes from the §7.2 matrix.
     */
    @Nested
    class SuccessCodes {

        @Test
        void shouldEmitOkForFindById() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.FIND_BY_ID)))).contains(OK);
        }

        @Test
        void shouldEmitOkForFindAll() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.FIND_ALL)))).contains(OK);
        }

        @Test
        void shouldEmitOkForCount() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.COUNT)))).contains(OK);
        }

        @Test
        void shouldEmitOkForAggregate() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.AGGREGATE)))).contains(OK);
        }

        @Test
        void shouldEmitCreatedForSave() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.SAVE)))).contains(CREATED);
        }

        @Test
        void shouldEmitMultiStatusForSaveAll() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.SAVE_ALL)))).contains(MULTI_STATUS);
        }

        @Test
        void shouldEmitMultiStatusForUpdateAll() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.UPDATE_ALL)))).contains(MULTI_STATUS);
        }

        @Test
        void shouldEmitMultiStatusForPatchAll() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.PATCH_ALL)))).contains(MULTI_STATUS);
        }

        @Test
        void shouldEmitMultiStatusForUpdateFiltered() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.UPDATE_FILTERED))))
                .contains(MULTI_STATUS);
        }

        @Test
        void shouldEmitMultiStatusForPatchFiltered() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.PATCH_FILTERED))))
                .contains(MULTI_STATUS);
        }

        @Test
        void shouldEmitOkForUpdate() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.UPDATE)))).contains(OK);
        }

        @Test
        void shouldEmitOkForPatch() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.PATCH)))).contains(OK);
        }

        @Test
        void shouldEmitNoContentForDeleteById() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.DELETE_BY_ID)))).contains(NO_CONTENT);
        }

        @Test
        void shouldEmitMultiStatusForDeleteAllById() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.DELETE_ALL_BY_ID))))
                .contains(MULTI_STATUS);
        }

        @Test
        void shouldEmitMultiStatusForDeleteFiltered() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.DELETE_FILTERED))))
                .contains(MULTI_STATUS);
        }
    }

    /**
     * Verifies the conditional error codes from the §7.2 matrix.
     */
    @Nested
    class ErrorCodes {

        @Test
        void shouldEmitBadRequestWhenBodyValidated() {

            final OperationDescriptor descriptor
                = new OperationDescriptor(OperationKind.SAVE, false, true, false, false, false, false);
            assertThat(statuses(REGISTRY.codesFor(descriptor))).contains(BAD_REQUEST);
        }

        @Test
        void shouldNotEmitBadRequestWhenBodyNotValidated() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.FIND_BY_ID))))
                .doesNotContain(BAD_REQUEST);
        }

        @Test
        void shouldEmitUnauthorizedWhenSecurityEnabled() {

            final OperationDescriptor descriptor
                = new OperationDescriptor(OperationKind.FIND_BY_ID, true, false, false, true, false, false);
            assertThat(statuses(REGISTRY.codesFor(descriptor))).contains(UNAUTHORIZED);
        }

        @Test
        void shouldEmitForbiddenWhenGatingPresent() {

            final OperationDescriptor descriptor
                = new OperationDescriptor(OperationKind.FIND_BY_ID, true, false, false, true, true, false);
            assertThat(statuses(REGISTRY.codesFor(descriptor))).contains(FORBIDDEN);
        }

        @Test
        void shouldEmitNotFoundWhenPathIdPresent() {

            final OperationDescriptor descriptor
                = new OperationDescriptor(OperationKind.FIND_BY_ID, true, false, false, false, false, false);
            assertThat(statuses(REGISTRY.codesFor(descriptor))).contains(NOT_FOUND);
        }

        @Test
        void shouldNotEmitNotFoundOnFindAll() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.FIND_ALL)))).doesNotContain(NOT_FOUND);
        }

        @Test
        void shouldEmitConflictOnEveryByIdAndBulkWrite() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.SAVE)))).contains(CONFLICT);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.UPDATE)))).contains(CONFLICT);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.PATCH)))).contains(CONFLICT);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.SAVE_ALL)))).contains(CONFLICT);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.UPDATE_ALL)))).contains(CONFLICT);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.PATCH_ALL)))).contains(CONFLICT);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.UPDATE_FILTERED)))).contains(CONFLICT);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.PATCH_FILTERED)))).contains(CONFLICT);
        }

        @Test
        void shouldNotEmitConflictOnDeleteOrRead() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.DELETE_BY_ID))))
                .doesNotContain(CONFLICT);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.DELETE_ALL_BY_ID))))
                .doesNotContain(CONFLICT);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.DELETE_FILTERED))))
                .doesNotContain(CONFLICT);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.FIND_BY_ID)))).doesNotContain(CONFLICT);
        }

        @Test
        void shouldEmitPreconditionFailedOnEtagWrite() {

            final OperationDescriptor descriptor
                = new OperationDescriptor(OperationKind.UPDATE, true, true, true, false, false, false);
            assertThat(statuses(REGISTRY.codesFor(descriptor))).contains(PRECONDITION_FAILED);
        }

        @Test
        void shouldNotEmitPreconditionFailedOnEtagRead() {

            final OperationDescriptor descriptor
                = new OperationDescriptor(OperationKind.FIND_BY_ID, true, false, true, false, false, false);
            assertThat(statuses(REGISTRY.codesFor(descriptor))).doesNotContain(PRECONDITION_FAILED);
        }

        @Test
        void shouldEmitNotModifiedOnFindByIdWithEtagSupport() {

            final OperationDescriptor descriptor
                = new OperationDescriptor(OperationKind.FIND_BY_ID, true, false, true, false, false, false);
            assertThat(statuses(REGISTRY.codesFor(descriptor))).contains(NOT_MODIFIED);
        }

        @Test
        void shouldNotEmitNotModifiedOutsideFindByIdWithEtagSupport() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.FIND_BY_ID))))
                .as("FIND_BY_ID without etag")
                .doesNotContain(NOT_MODIFIED);
            assertThat(statuses(REGISTRY
                .codesFor(new OperationDescriptor(OperationKind.FIND_ALL, false, false, true, false, false, false))))
                .as("FIND_ALL with etag — collections have no stable per-resource validator")
                .doesNotContain(NOT_MODIFIED);
            assertThat(statuses(REGISTRY
                .codesFor(new OperationDescriptor(OperationKind.AGGREGATE, false, false, true, false, false, false))))
                .as("AGGREGATE with etag — aggregate result has no per-resource validator")
                .doesNotContain(NOT_MODIFIED);
            assertThat(statuses(REGISTRY
                .codesFor(new OperationDescriptor(OperationKind.UPDATE, true, true, true, false, false, false))))
                .as("UPDATE with etag — writes get 412 not 304")
                .doesNotContain(NOT_MODIFIED);
        }

        @Test
        void shouldEmitUnsupportedMediaTypeOnBodyAcceptingWrites() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.SAVE))))
                .contains(UNSUPPORTED_MEDIA_TYPE);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.UPDATE))))
                .contains(UNSUPPORTED_MEDIA_TYPE);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.PATCH))))
                .contains(UNSUPPORTED_MEDIA_TYPE);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.DELETE_ALL_BY_ID))))
                .contains(UNSUPPORTED_MEDIA_TYPE);
        }

        @Test
        void shouldNotEmitUnsupportedMediaTypeOnBodylessWrites() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.DELETE_BY_ID))))
                .doesNotContain(UNSUPPORTED_MEDIA_TYPE);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.DELETE_FILTERED))))
                .doesNotContain(UNSUPPORTED_MEDIA_TYPE);
        }

        @Test
        void shouldNotEmitUnsupportedMediaTypeOnReads() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.FIND_BY_ID))))
                .doesNotContain(UNSUPPORTED_MEDIA_TYPE);
        }

        @Test
        void shouldEmitUnprocessableEntityOnSaveUpdatePatch() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.SAVE)))).contains(UNPROCESSABLE_ENTITY);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.UPDATE))))
                .contains(UNPROCESSABLE_ENTITY);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.PATCH)))).contains(UNPROCESSABLE_ENTITY);
        }

        @Test
        void shouldNotEmitUnprocessableEntityOutsideSingleResourceAndFilteredWrites() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.DELETE_BY_ID))))
                .as("DELETE_BY_ID has no body to semantically validate")
                .doesNotContain(UNPROCESSABLE_ENTITY);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.SAVE_ALL))))
                .as("bulk SAVE_ALL returns per-item outcomes in a 207 envelope")
                .doesNotContain(UNPROCESSABLE_ENTITY);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.UPDATE_ALL))))
                .doesNotContain(UNPROCESSABLE_ENTITY);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.PATCH_ALL))))
                .doesNotContain(UNPROCESSABLE_ENTITY);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.DELETE_ALL_BY_ID))))
                .doesNotContain(UNPROCESSABLE_ENTITY);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.FIND_BY_ID))))
                .as("read operations have no body to semantically validate")
                .doesNotContain(UNPROCESSABLE_ENTITY);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.FIND_ALL))))
                .doesNotContain(UNPROCESSABLE_ENTITY);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.COUNT))))
                .doesNotContain(UNPROCESSABLE_ENTITY);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.AGGREGATE))))
                .doesNotContain(UNPROCESSABLE_ENTITY);
        }

        @Test
        void shouldEmitMethodNotAllowedOnImmutableWrite() {

            final OperationDescriptor descriptor
                = new OperationDescriptor(OperationKind.SAVE, false, false, false, false, false, true);
            assertThat(statuses(REGISTRY.codesFor(descriptor))).contains(METHOD_NOT_ALLOWED);
        }

        @Test
        void shouldAlwaysEmitInternalServerError() {

            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.FIND_BY_ID))))
                .contains(INTERNAL_SERVER_ERROR);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.SAVE)))).contains(INTERNAL_SERVER_ERROR);
            assertThat(statuses(REGISTRY.codesFor(bareDescriptor(OperationKind.DELETE_BY_ID))))
                .contains(INTERNAL_SERVER_ERROR);
        }
    }

    /**
     * Verifies the returned set is deterministic and immutable.
     */
    @Nested
    class Determinism {

        @Test
        void shouldReturnImmutableSet() {

            final Set<ResponseCode> codes = REGISTRY.codesFor(bareDescriptor(OperationKind.FIND_BY_ID));
            assertThat(codes).isUnmodifiable();
        }

        @Test
        void shouldReturnAscendingStatusOrder() {

            final OperationDescriptor descriptor
                = new OperationDescriptor(OperationKind.UPDATE, true, true, true, true, true, false);
            final int[] codeStatuses = REGISTRY.codesFor(descriptor).stream().mapToInt(ResponseCode::status).toArray();

            for (int index = 1; index < codeStatuses.length; index++) {

                assertThat(codeStatuses[index]).isGreaterThanOrEqualTo(codeStatuses[index - 1]);
            }
        }

        @Test
        void shouldBeRepeatable() {

            final OperationDescriptor descriptor
                = new OperationDescriptor(OperationKind.UPDATE, true, true, true, true, true, false);
            assertThat(REGISTRY.codesFor(descriptor)).isEqualTo(REGISTRY.codesFor(descriptor));
        }
    }
}
