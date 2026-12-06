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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.ImageRenditionSet;

/**
 * What a generated list links to beside its own routes: the declared downloads, the change feed it
 * live-updates over, and the rendition set its rows lead with. Each is an endpoint mounted under the
 * API prefix, which is why the controller holds the prefix exactly when it links to one of them.
 *
 * @param  exportConfig the resolved {@code @Export} configuration; each declared format becomes a
 *                      download control on the list
 * @param  live         whether the list live-updates over the entity's change-feed endpoint
 * @param  images       the entity's picture, which every row leads with; {@code null} when the entity
 *                      declares none
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
record FrontendHtmxLinks(ExportConfig exportConfig, boolean live, @Nullable ImageRenditionSet images) {

    /**
     * Whether the list offers a download.
     *
     * @return {@code true} when the entity declares at least one export format.
     */
    boolean exports() {

        return !FrontendExportActions.extensions(exportConfig).isEmpty();
    }

    /**
     * What the rendition set adds to the list: a picture leading every row.
     *
     * @return the thumbnails, which apply only when the entity declares a picture.
     */
    FrontendThumbnails thumbnails() {

        return new FrontendThumbnails(images);
    }
}
