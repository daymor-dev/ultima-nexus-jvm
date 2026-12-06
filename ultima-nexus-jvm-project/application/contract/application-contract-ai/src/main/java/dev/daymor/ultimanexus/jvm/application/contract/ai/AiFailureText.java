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

package dev.daymor.ultimanexus.jvm.application.contract.ai;

import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

/**
 * Makes the words of a provider failure safe to log and to show an operator: no credential, no URL query, one line,
 * short.
 *
 * <p>
 * A provider's error text is meant for developers and can carry an API key in a URL, a bearer token or a request
 * fragment. This keeps the sentence and removes what is secret by shape: {@code key=} and {@code token=} values,
 * {@code Bearer} tokens, Google ({@code AIza...}) and {@code sk-...} keys, and the query string of a URL.
 * </p>
 *
 * {@snippet :
 *
 * String text = AiFailureText.sanitize("503 . This model is currently experiencing high demand.");
 * }
 *
 * @author Malcolm Rozé
 * @see    AiClientException#detail()
 * @since  0.9.0
 */
public final class AiFailureText {

    /** The longest sentence kept. */
    public static final int MAX_LENGTH = 200;

    /** The mark that replaces a removed secret. */
    private static final String REDACTED = "[redacted]";

    /** A URL query string. */
    private static final Pattern QUERY = Pattern.compile("(https?://[^\\s?\"']*)\\?[^\\s\"']*");

    /** A credential given as a parameter or a header value. */
    private static final Pattern PARAMETER = Pattern
        .compile("(?i)\\b(api[_-]?key|key|token|access[_-]?token|authorization|secret|password)\\b(\\s*[=:]\\s*)"
            + "[^\\s,;&\"']+");

    /** A bearer token. */
    private static final Pattern BEARER = Pattern.compile("(?i)\\bbearer\\s+[A-Za-z0-9._~+/=-]+");

    /** A key by its shape. */
    private static final Pattern KEY_SHAPE = Pattern.compile("\\b(?:AIza[0-9A-Za-z_-]{20,}|sk-[A-Za-z0-9_-]{16,})");

    private AiFailureText() {

        // Not instantiable
    }

    /**
     * Cleans a provider's text.
     *
     * {@snippet :
     *
     * String clean = AiFailureText.sanitize("GET https://x.test/v1?key=abc failed");
     * }
     *
     * @param  text the provider's text, or {@code null}.
     * @return      one line of at most {@link #MAX_LENGTH} characters with the secrets removed; empty for no text.
     */
    public static String sanitize(final @Nullable String text) {

        if (text == null) {

            return "";
        }
        String clean = QUERY.matcher(text).replaceAll("$1");

        clean = BEARER.matcher(clean).replaceAll(REDACTED);
        clean = PARAMETER.matcher(clean).replaceAll("$1$2" + REDACTED);
        clean = KEY_SHAPE.matcher(clean).replaceAll(REDACTED);
        clean = clean.replaceAll("\\s+", " ").strip();

        if (clean.length() > MAX_LENGTH) {

            clean = clean.substring(0, MAX_LENGTH).stripTrailing();
        }
        return clean;
    }
}
