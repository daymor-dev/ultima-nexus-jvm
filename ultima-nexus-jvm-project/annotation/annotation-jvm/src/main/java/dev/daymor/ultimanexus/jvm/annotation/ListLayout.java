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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * The shape a generated list is drawn in.
 *
 * <p>
 * The choice is structural rather than cosmetic — it changes how a row is laid
 * out, not what colour it is — which is why it is declared in the source
 * alongside the columns rather than configured with the theme. Colour,
 * typography and spacing stay with the theme, so a brand change never rewrites
 * a layout and a layout change never rewrites a brand.
 * </p>
 *
 * {@snippet :
 * @ListView(columns = {
 *     "title", "status"
 * }, layout = ListLayout.CARDS)
 * public record BlogPost(@Nullable UUID id, String title, Status status) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    ListView
 * @since  0.9.0
 */
public enum ListLayout {

    /**
     * One row per record, columns side by side. The default, and the shape a
     * dense list of comparable records reads best in.
     */
    TABLE,

    /**
     * One card per record, its fields stacked and labelled. Reads better than a
     * table when a record has few fields or the list is browsed on a narrow
     * screen.
     */
    CARDS
}
