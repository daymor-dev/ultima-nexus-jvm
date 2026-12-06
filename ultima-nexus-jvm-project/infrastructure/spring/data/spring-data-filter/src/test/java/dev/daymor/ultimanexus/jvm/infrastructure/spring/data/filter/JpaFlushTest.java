/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.sql.SQLException;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;

import org.hibernate.exception.DataException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.jpa.JpaSystemException;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;

/**
 * Unit tests for {@link JpaFlush}: the provider's failure at a flush reaches the caller as a data-access failure.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class JpaFlushTest {

    /** The SQL state of a value too long for its column. */
    private static final String VALUE_TOO_LONG = "22001";

    /** The entity manager the adapter flushes. */
    @Mock
    private EntityManager entityManager;

    @Test
    void shouldTranslateValueTooLongForItsColumnIntoDataIntegrityViolation() {

        willThrow(new DataException("could not execute batch", new SQLException("value too long", VALUE_TOO_LONG)))
            .given(entityManager)
            .flush();

        assertThatThrownBy(() -> JpaFlush.flush(entityManager)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldReportFailureTheDialectDoesNotKnowAsDataAccessFailure() {

        willThrow(new PersistenceException("unknown")).given(entityManager).flush();

        assertThatThrownBy(() -> JpaFlush.flush(entityManager)).isInstanceOf(JpaSystemException.class)
            .isInstanceOf(DataAccessException.class);
    }

    @Test
    void shouldFlushTheContextWhenNothingFails() {

        assertThatCode(() -> JpaFlush.flush(entityManager)).doesNotThrowAnyException();
        then(entityManager).should().flush();
    }
}
