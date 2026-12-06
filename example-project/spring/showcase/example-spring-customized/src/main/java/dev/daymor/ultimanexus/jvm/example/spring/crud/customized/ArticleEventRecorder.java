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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

/**
 * Hand-written consumer that records the {@code Article} domain events
 * the generated service publishes, so the functional test can assert
 * they fired after each write committed.
 *
 * <p>
 * Listening on {@code EntityEvent<?>} catches the generated
 * {@code ArticleCreatedEvent} / {@code ArticleUpdatedEvent} /
 * {@code ArticleDeletedEvent} records uniformly. The
 * {@link TransactionalEventListener} default phase is
 * {@code AFTER_COMMIT}, so a recorded event proves the write committed.
 * </p>
 *
 * {@snippet :
 *
 * List<EventType> seen = recorder.received();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
public class ArticleEventRecorder {

    /** The event types received after commit, in arrival order. */
    private final List<EventType> receivedTypes = new CopyOnWriteArrayList<>();

    /**
     * Records the type of each {@code Article} event delivered after
     * its write transaction commits.
     *
     * @param event the published article event.
     */
    @TransactionalEventListener
    public void onArticleEvent(final EntityEvent<?> event) {

        if (event.entity() instanceof ArticleEntity) {

            receivedTypes.add(event.type());
        }
    }

    /**
     * Returns the event types received so far, in arrival order.
     *
     * @return the recorded event types.
     */
    public List<EventType> received() {

        return List.copyOf(receivedTypes);
    }

    /**
     * Clears the recorded events between test cases.
     */
    public void clear() {

        receivedTypes.clear();
    }
}
