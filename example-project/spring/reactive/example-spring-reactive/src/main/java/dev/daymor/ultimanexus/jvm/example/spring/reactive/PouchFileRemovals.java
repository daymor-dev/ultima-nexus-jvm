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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentRemoved;

/**
 * Keeps the recent files removed from a pouch, so the owner-scoped removal can be shown to announce a removal only
 * when the caller was allowed to make it.
 *
 * <p>
 * A removal refused because the pouch is another courier's, or shared and the caller no dispatcher, never reaches the
 * attachment service, so no {@link AttachmentRemoved} is published for it.
 * </p>
 *
 * {@snippet :
 *
 * List<AttachmentRemoved> removed = removals.recent();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
class PouchFileRemovals {

    /** How many announcements are kept. */
    private static final int KEPT = 100;

    /** The recent announcements, oldest first. */
    private final List<AttachmentRemoved> removed = new CopyOnWriteArrayList<>();

    /**
     * Records a file removed from a pouch.
     *
     * @param event the announcement.
     */
    @EventListener(condition = "#event.entity == 'Pouch'")
    void onRemoved(final AttachmentRemoved event) {

        removed.add(event);

        while (removed.size() > KEPT) {

            removed.removeFirst();
        }
    }

    /**
     * The recent announcements, oldest first.
     *
     * @return a snapshot.
     */
    List<AttachmentRemoved> recent() {

        return List.copyOf(removed);
    }
}
