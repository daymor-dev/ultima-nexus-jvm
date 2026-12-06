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

package dev.daymor.ultimanexus.jvm.application.exception;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SubjectAccessDeniedException} and {@link SubjectAuthenticationRequiredException}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SubjectAccessExceptionsTest {

    @Test
    void shouldCarryTheFixedDeniedCodeWhenAccessIsDenied() {

        final SubjectAccessDeniedException exception = new SubjectAccessDeniedException();

        assertThat(exception.getCode()).isEqualTo(SubjectAccessDeniedException.SUBJECT_ACCESS_DENIED_CODE);
        assertThat(exception.getCause()).isNull();
    }

    @Test
    void shouldCarryTheFixedAuthenticationCodeWhenNobodyIsSignedIn() {

        final SubjectAuthenticationRequiredException exception = new SubjectAuthenticationRequiredException();

        assertThat(exception.getCode()).isEqualTo(SubjectAuthenticationRequiredException.SUBJECT_AUTH_REQUIRED_CODE);
    }

    @Test
    void shouldKeepTheTwoCodesDistinctSoSigningInIsToldApartFromBeingRefused() {

        assertThat(SubjectAccessDeniedException.SUBJECT_ACCESS_DENIED_CODE)
            .isNotEqualTo(SubjectAuthenticationRequiredException.SUBJECT_AUTH_REQUIRED_CODE);
    }
}
