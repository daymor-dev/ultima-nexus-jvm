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

package dev.daymor.ultimanexus.jvm.infrastructure.event.outbox;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessagePublisher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link OutboxRelay}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class OutboxRelayTest {

    /** Batch size the relay is configured with. */
    private static final int BATCH_SIZE = 50;

    /** Mock JDBC template the relay claims and marks rows through. */
    @Mock
    private JdbcTemplate jdbcTemplate;

    /** Mock transaction manager the drain runs under. */
    @Mock
    private PlatformTransactionManager transactionManager;

    /** Mock broker the relay forwards messages to. */
    @Mock
    private EventMessagePublisher delegate;

    @Test
    void shouldForwardNothingAndReturnZeroWhenNoUnprocessedRows() {

        final OutboxRelay relay = new OutboxRelay(jdbcTemplate, transactionManager, delegate, BATCH_SIZE);
        given(transactionManager.getTransaction(any())).willReturn(new SimpleTransactionStatus());
        doReturn(List.of()).when(jdbcTemplate).query(anyString(), ArgumentMatchers.<RowMapper<Object>>any(), any());

        final int forwarded = relay.drain();

        assertThat(forwarded).as("forwarded count").isZero();
        then(delegate).should(never()).send(any());
    }

    @Test
    void shouldRejectNonPositiveBatchSizeWhenConstructed() {

        assertThatThrownBy(() -> new OutboxRelay(jdbcTemplate, transactionManager, delegate, 0))
            .as("non-positive batch size rejected")
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("batchSize must be strictly positive");
    }

    @Test
    void shouldRejectNullDelegateWhenConstructed() {

        assertThatThrownBy(() -> new OutboxRelay(jdbcTemplate, transactionManager, null, BATCH_SIZE))
            .as("null delegate rejected")
            .isInstanceOf(NullPointerException.class)
            .hasMessage("delegate");
    }
}
