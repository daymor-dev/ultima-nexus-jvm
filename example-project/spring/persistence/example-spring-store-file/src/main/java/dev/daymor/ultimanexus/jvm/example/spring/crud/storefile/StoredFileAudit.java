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

package dev.daymor.ultimanexus.jvm.example.spring.crud.storefile;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentRemoved;
import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentStored;

/**
 * Reacts to every file stored for, or removed from, a recording: the application's own listener on the framework's
 * announcements.
 *
 * <p>
 * The generated attachment services publish an {@link AttachmentStored} once a file is recorded and current, so
 * a reaction — probing an audio file, enqueuing its conversion — starts from a file that is really there, and an
 * {@link AttachmentRemoved} once a detached file's rows and objects are gone, so a reaction forgets what it derived
 * from it. This one keeps the recent ones, which is all an example needs to show the hooks.
 * </p>
 *
 * {@snippet :
 *
 * List<AttachmentStored> stored = audit.recent();
 *
 * List<AttachmentRemoved> removed = audit.recentlyRemoved();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
public class StoredFileAudit {

    /** How many announcements are kept. */
    private static final int KEPT = 100;

    /** The recent announcements, oldest first. */
    private final List<AttachmentStored> stored = new CopyOnWriteArrayList<>();

    /** The recent removal announcements, oldest first. */
    private final List<AttachmentRemoved> removed = new CopyOnWriteArrayList<>();

    /**
     * Records a stored recording file.
     *
     * @param event the announcement.
     */
    @EventListener(condition = "#event.entity == 'Recording'")
    public void onStored(final AttachmentStored event) {

        keep(stored, event);
    }

    /**
     * Records a file removed from a recording.
     *
     * @param event the announcement.
     */
    @EventListener(condition = "#event.entity == 'Recording'")
    public void onRemoved(final AttachmentRemoved event) {

        keep(removed, event);
    }

    /**
     * The recent announcements, oldest first.
     *
     * @return a snapshot.
     */
    public List<AttachmentStored> recent() {

        return List.copyOf(stored);
    }

    /**
     * The recent removal announcements, oldest first.
     *
     * @return a snapshot.
     */
    public List<AttachmentRemoved> recentlyRemoved() {

        return List.copyOf(removed);
    }

    private static <E> void keep(final List<E> kept, final E event) {

        kept.add(event);

        while (kept.size() > KEPT) {

            kept.removeFirst();
        }
    }
}
