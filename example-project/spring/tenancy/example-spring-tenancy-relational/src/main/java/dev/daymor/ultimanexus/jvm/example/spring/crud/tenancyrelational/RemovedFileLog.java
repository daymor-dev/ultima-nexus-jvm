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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyrelational;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentRemoved;

/**
 * Reacts to every file removed from the manifests and invoices: the application's own listener on the framework's
 * announcement.
 *
 * <p>
 * The generated attachment service publishes an {@link AttachmentRemoved} once a detached file's rows and object are
 * gone; a removal the route refuses, another tenant's included, never reaches it. This one keeps the recent
 * announcements, which is all an example needs to show the hook.
 * </p>
 *
 * {@snippet :
 *
 * List<AttachmentRemoved> removed = log.recent();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
public class RemovedFileLog {

    /** How many announcements are kept. */
    private static final int KEPT = 100;

    /** The recent announcements, oldest first. */
    private final List<AttachmentRemoved> removed = new CopyOnWriteArrayList<>();

    /**
     * Records a removed file.
     *
     * @param event the announcement.
     */
    @EventListener
    public void onRemoved(final AttachmentRemoved event) {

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
    public List<AttachmentRemoved> recent() {

        return List.copyOf(removed);
    }
}
