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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

/**
 * Tells a rendered screen who is looking at it.
 *
 * <p>
 * The seam a generated view or controller is handed through its constructor, so
 * it names no security framework: the default implementation reads the
 * framework's own principal accessor when one is configured and answers
 * {@link UiViewer#anonymous()} otherwise, and an application supplies its own
 * source to say something else — a frontend-only deployment that signs its
 * viewers in some other way, for instance.
 * </p>
 *
 * <p>
 * A caller asks once per rendering and keeps the answer for that rendering. A
 * server-rendered page asks on its request thread; a Vaadin view asks while it is
 * being built, which is also a request, rather than from a later push or
 * background callback, where no request — and so no signed-in principal — is
 * bound.
 * </p>
 *
 * {@snippet :
 *
 * UiViewerSource source = () -> UiViewer.signedIn("alice", Set.of("USER"));
 *
 * UiViewer viewer = source.currentViewer();
 * }
 *
 * @author Malcolm Rozé
 * @see    UiViewer
 * @since  0.9.0
 */
@FunctionalInterface
public interface UiViewerSource {

    /**
     * A source that never knows who is looking.
     *
     * {@snippet :
     *
     * UiViewerSource source = UiViewerSource.anonymous();
     * }
     *
     * @return a source answering {@link UiViewer#anonymous()}.
     */
    static UiViewerSource anonymous() {

        return UiViewer::anonymous;
    }

    /**
     * The viewer of the screen being rendered now.
     *
     * @return the viewer, never {@code null}.
     */
    UiViewer currentViewer();
}
