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

package dev.daymor.ultimanexus.jvm.application.contract.schedule;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * The column that marks a row spent before it expires: a boolean flag ({@code revoked}) or a nullable moment
 * ({@code consumed_at}).
 *
 * <p>
 * A flag marks the row spent when it is true. A moment marks it spent when it is set; the purge then waits the
 * policy's spent retention past that moment, so a token consumed a minute ago can still be recognised as spent when
 * someone presents it again.
 * </p>
 *
 * {@snippet :
 *
 * SpentColumn flag = SpentColumn.flag("revoked");
 *
 * SpentColumn moment = SpentColumn.moment("consumed_at", ExpiryColumn.INSTANT);
 * }
 *
 * @param  column     the column
 * @param  momentType the type of a moment column, or {@code null} for a flag
 * @author            Malcolm Rozé
 * @see               ExpiryTarget
 * @since             0.9.0
 */
public record SpentColumn(String column, @Nullable ExpiryColumn momentType) {

    /**
     * Canonical constructor validating the column.
     *
     * @param  column                   the column
     * @param  momentType               the type of a moment column, or {@code null} for a flag
     * @throws IllegalArgumentException when the column is malformed
     */
    public SpentColumn {

        Objects.requireNonNull(column, "column");
        Identifiers.requireColumn("spent column", column);
    }

    /**
     * Returns a flag column: a row is spent when it is true.
     *
     * @param  column the column
     * @return        the spent column.
     */
    public static SpentColumn flag(final String column) {

        return new SpentColumn(column, null);
    }

    /**
     * Returns a moment column: a row is spent once the moment is set.
     *
     * @param  column the column
     * @param  type   the temporal type of the column
     * @return        the spent column.
     */
    public static SpentColumn moment(final String column, final ExpiryColumn type) {

        return new SpentColumn(column, Objects.requireNonNull(type, "type"));
    }
}
