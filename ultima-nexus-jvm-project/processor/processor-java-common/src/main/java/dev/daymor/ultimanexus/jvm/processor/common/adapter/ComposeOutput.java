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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.Objects;

/**
 * What the multiplatform renderer writes for an entity: how its data is kept on the device, and whether the screens
 * are drawn over it.
 *
 * <p>
 * The two are one value because they are both answers to "which of the renderer's layers does this entity get". The
 * logic layer (the state holder and the offline repository) is always written; the screens (list, detail and form,
 * navigation, the screen file scaffolded once, and the theme they share) are written unless the entity asked for the
 * logic alone. A write-only repository has no screens whatever the flag says.
 * </p>
 *
 * {@snippet :
 *
 * ComposeOutput logicOnly = ComposeOutput.of(OfflineMode.SYNCED).withScreens(false);
 * }
 *
 * @param  offlineMode how the generated multiplatform frontend keeps data on the device.
 * @param  screens     whether the screens are generated over the logic layer.
 * @author             Malcolm Rozé
 * @see                FrontendDirective
 * @see                OfflineMode
 * @since              0.9.0
 */
public record ComposeOutput(OfflineMode offlineMode, boolean screens) {

    /**
     * Canonical constructor.
     *
     * @param offlineMode how data is kept on the device.
     * @param screens     whether the screens are generated.
     */
    public ComposeOutput {

        Objects.requireNonNull(offlineMode, "offlineMode");
    }

    /**
     * Output with the screens generated.
     *
     * @param  mode how data is kept on the device.
     * @return      the output.
     */
    public static ComposeOutput of(final OfflineMode mode) {

        return new ComposeOutput(mode, true);
    }

    /**
     * Output with the screens generated.
     *
     * @param  offline whether an offline repository is generated.
     * @return         the output.
     */
    public static ComposeOutput of(final boolean offline) {

        return of(OfflineMode.of(offline, false));
    }

    /**
     * Whether an offline repository is generated.
     *
     * @return {@code true} unless the screens call the server directly.
     */
    public boolean offline() {

        return offlineMode.offline();
    }

    /**
     * Whether the repository only queues writes.
     *
     * @return {@code true} for the write-only repository.
     */
    public boolean queueOnly() {

        return offlineMode == OfflineMode.QUEUE_ONLY;
    }

    /**
     * Returns this output with another offline mode.
     *
     * @param  mode how data is kept on the device.
     * @return      the output.
     */
    public ComposeOutput withOfflineMode(final OfflineMode mode) {

        return new ComposeOutput(mode, screens);
    }

    /**
     * Returns this output with the screens generated or left out.
     *
     * @param  generated whether the screens are generated.
     * @return           the output.
     */
    public ComposeOutput withScreens(final boolean generated) {

        return new ComposeOutput(offlineMode, generated);
    }
}
