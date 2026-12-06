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

package dev.daymor.ultimanexus.jvm.adapter.input.web.account;

import java.util.List;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

/**
 * Picks the language of the mails a request causes from its {@code Accept-Language} header.
 *
 * <p>
 * The header is attacker-controlled input: an over-long or malformed one is ignored and the fallback is used, so
 * parsing it cannot be made expensive or fail a request.
 * </p>
 *
 * {@snippet :
 *
 * Locale locale = AcceptedLocales.first("fr-CA,fr;q=0.8", Locale.ENGLISH);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AcceptedLocales {

    /** The longest header that is parsed. */
    private static final int MAX_HEADER_LENGTH = 256;

    private AcceptedLocales() {

        // Not instantiable
    }

    /**
     * The most preferred language the header names, English when it names none.
     *
     * @param  header the {@code Accept-Language} header, or {@code null}.
     * @return        the preferred language.
     */
    public static Locale orEnglish(final @Nullable String header) {

        return first(header, Locale.ENGLISH);
    }

    /**
     * The most preferred language the header names.
     *
     * @param  header   the {@code Accept-Language} header, or {@code null}.
     * @param  fallback the language to use when the header names none.
     * @return          the preferred language.
     */
    public static Locale first(final @Nullable String header, final Locale fallback) {

        Locale chosen = fallback;

        if (header != null && !header.isBlank() && header.length() <= MAX_HEADER_LENGTH) {

            try {

                final List<Locale.LanguageRange> ranges = Locale.LanguageRange.parse(header);

                for (final Locale.LanguageRange range: ranges) {

                    if (!"*".equals(range.getRange())) {

                        chosen = Locale.forLanguageTag(range.getRange());
                        break;
                    }
                }
            } catch (final IllegalArgumentException malformed) {

                chosen = fallback;
            }
        }
        return chosen;
    }
}
