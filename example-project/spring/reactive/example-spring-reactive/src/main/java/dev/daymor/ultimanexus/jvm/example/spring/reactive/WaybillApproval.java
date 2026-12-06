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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.concurrent.Flow;

import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.statemachine.ReactiveTransitionHandler;
import dev.daymor.ultimanexus.jvm.application.contract.statemachine.TransitionContext;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The side effect of approving a {@link Waybill}: it records the approval in its own table.
 *
 * <p>
 * The framework calls it from the generated {@code approve} use case after the new state is written and
 * before the transaction commits, so the approval row and the state change commit together or not at all.
 * A waybill whose reference starts with {@code WB-FAIL} is refused here, which rolls the whole transition
 * back.
 * </p>
 *
 * {@snippet :
 *
 * // @Transition(from = "DRAFT", on = "approve", to = "APPROVED", handler = "waybillApproval")
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component("waybillApproval")
public final class WaybillApproval implements ReactiveTransitionHandler<WaybillEntity> {

    /** The reference prefix a waybill must not have to be approved. */
    private static final String REFUSED_PREFIX = "WB-FAIL";

    /** Writes the approval row on the connection of the transition's transaction. */
    private final DatabaseClient database;

    /**
     * Creates the handler.
     *
     * @param databaseClient the R2DBC client.
     */
    public WaybillApproval(final DatabaseClient databaseClient) {

        this.database = databaseClient;
    }

    @Override
    public Flow.Publisher<Void> handle(final TransitionContext<WaybillEntity> context) {

        // The row is written first, then a refused waybill fails: the rollback has to take the row back too.
        final Mono<Void> approval = database.sql("INSERT INTO waybill_approval (waybill_id) VALUES (:id)")
            .bind("id", context.after().getId())
            .then();

        if (context.after().getReference().startsWith(REFUSED_PREFIX)) {

            return ReactorFlow.toFlow(approval.then(Mono.<Void>error(new IllegalStateException("approval refused"))));
        }
        return ReactorFlow.toFlow(approval);
    }
}
