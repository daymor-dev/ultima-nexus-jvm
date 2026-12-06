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

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

/**
 * The choices a to-one picker offers: every row it lists, or a search over them.
 *
 * {@snippet :
 *
 * FrontendChoices listed = FrontendChoices.listing(teams::options);
 *
 * FrontendChoices searched = FrontendChoices.searching(search);
 * }
 *
 * @param  options the first page of choices, read each time the form is rendered.
 * @param  search  how the rows are found by typing, or {@code null} when the picker lists every row it offers.
 * @author         Malcolm Rozé
 * @see            FrontendPickerSearch
 * @since          0.9.0
 */
public record FrontendChoices(Supplier<List<FrontendOption>> options, @Nullable FrontendPickerSearch search) {

    /**
     * Canonical constructor rejecting absent options.
     *
     * @param options the choices to list.
     * @param search  how the rows are found by typing, or {@code null}.
     */
    public FrontendChoices {

        Objects.requireNonNull(options, "options");
    }

    /**
     * Returns choices that list every row the picker offers.
     *
     * @param  options reads the rows, each time the form is rendered.
     * @return         the choices.
     */
    public static FrontendChoices listing(final Supplier<List<FrontendOption>> options) {

        return new FrontendChoices(options, null);
    }

    /**
     * Returns choices that search the rows by typing, opening on the first page of rows.
     *
     * @param  search how the rows are found.
     * @return        the choices.
     */
    public static FrontendChoices searching(final FrontendPickerSearch search) {

        return new FrontendChoices(() -> search.matches().apply(""), search);
    }
}
