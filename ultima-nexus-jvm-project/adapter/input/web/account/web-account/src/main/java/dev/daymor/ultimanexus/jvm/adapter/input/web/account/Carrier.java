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

import org.jspecify.annotations.Nullable;

/**
 * How a caller holds its tokens: in its own storage, or in cookies the browser keeps.
 *
 * <p>
 * Decided by the {@code Sec-Fetch-Site} header, which a browser sets and a page's script cannot change and a native
 * client does not send. A browser's call is served only when it comes from the page's own origin: a call from
 * another site, or from a sibling subdomain (same site is not same origin), is refused before anything is read.
 * </p>
 *
 * {@snippet :
 *
 * Carrier carrier = Carrier.of(request.getHeaders().getFirst("Sec-Fetch-Site"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum Carrier {

    /** A native or script client: the refresh token travels in the body. */
    BODY,

    /** A page of the same origin: the refresh token travels only in an HttpOnly cookie. */
    BROWSER_COOKIE,

    /** A browser call another origin caused: refused. */
    REFUSED;

    /** The request header a browser sets with the relationship of the caller to the target. */
    public static final String HEADER = "Sec-Fetch-Site";

    /** The only value that admits a browser call. */
    private static final String SAME_ORIGIN = "same-origin";

    /**
     * Decides the carrier of a request.
     *
     * @param  secFetchSite the value of the {@code Sec-Fetch-Site} header, or {@code null} when absent.
     * @return              {@link #BODY} without the header, {@link #BROWSER_COOKIE} for {@code same-origin} and
     *                      {@link #REFUSED} for any other value.
     */
    public static Carrier of(final @Nullable String secFetchSite) {

        if (secFetchSite == null || secFetchSite.isBlank()) {

            return BODY;
        }

        if (SAME_ORIGIN.equals(secFetchSite.strip())) {

            return BROWSER_COOKIE;
        }
        return REFUSED;
    }
}
