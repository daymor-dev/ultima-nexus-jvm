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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.quota;

import java.util.Locale;

import org.jspecify.annotations.Nullable;

/**
 * Reads which quota a provider's 429 names.
 */
final class RateLimitReader {

    private RateLimitReader() {

        // Not instantiable
    }

    /**
     * Reads the words of the provider's message anywhere in the cause chain: "per day" or "daily" names the day.
     *
     * @param  failure the 429 failure.
     * @return         the quota the message names.
     */
    static RateLimitKind kindOf(final Throwable failure) {

        for (Throwable link = failure; link != null; link = nextLink(link)) {

            final String message = lower(link.getMessage()).replace(" ", "").replace("_", "");

            if (message.contains("perday") || message.contains("daily")) {

                return RateLimitKind.PER_DAY;
            }
        }

        return RateLimitKind.PER_MINUTE;
    }

    private static @Nullable Throwable nextLink(final Throwable link) {

        if (link.equals(link.getCause())) {

            return null;
        }

        return link.getCause();
    }

    private static String lower(final @Nullable String text) {

        if (text == null) {

            return "";
        }

        return text.toLowerCase(Locale.ROOT);
    }
}
