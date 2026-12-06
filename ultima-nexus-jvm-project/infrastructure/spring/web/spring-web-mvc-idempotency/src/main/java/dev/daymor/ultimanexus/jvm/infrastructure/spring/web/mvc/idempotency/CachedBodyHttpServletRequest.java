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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

/**
 * {@link HttpServletRequestWrapper} that serves a pre-read request
 * body from an in-memory buffer. Used by
 * {@link IdempotencyKeyFilter} so the buffered body can be read once
 * up-front to compute the dedup hash, then replayed verbatim to
 * downstream Spring MVC body converters.
 *
 * <p>
 * Spring's own {@code ContentCachingRequestWrapper} is a one-shot
 * tee: it captures into the buffer as the wrapped stream is read,
 * but does not replay. The dedup filter has to read the body
 * <em>before</em> invoking the handler (to choose between cache-hit
 * replay and forward), so a true replaying wrapper is required.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    IdempotencyKeyFilter
 * @since  0.9.0
 */
public final class CachedBodyHttpServletRequest extends HttpServletRequestWrapper {

    /** The buffered request body bytes. */
    private final byte[] body;

    /**
     * Wraps the supplied request and serves the buffered body on
     * subsequent reads.
     *
     * @param request the original request.
     * @param body    the buffered body bytes (defensively copied).
     */
    public CachedBodyHttpServletRequest(final HttpServletRequest request, final byte[] body) {

        super(request);
        this.body = Arrays.copyOf(body, body.length);
    }

    @Override
    public ServletInputStream getInputStream() {

        return new CachedBodyServletInputStream(body);
    }

    @Override
    public BufferedReader getReader() {

        final Charset charset;
        final String encoding = getCharacterEncoding();

        if (encoding == null) {

            charset = StandardCharsets.UTF_8;
        } else {

            charset = Charset.forName(encoding);
        }
        return new BufferedReader(new InputStreamReader(getInputStream(), charset));
    }

    /**
     * Streaming wrapper over a fixed byte array, satisfying the
     * Servlet API's {@link ServletInputStream} contract.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class CachedBodyServletInputStream extends ServletInputStream {

        /** The backing byte stream. */
        private final ByteArrayInputStream stream;

        private CachedBodyServletInputStream(final byte[] body) {

            super();
            this.stream = new ByteArrayInputStream(body);
        }

        @Override
        public boolean isFinished() {

            return stream.available() == 0;
        }

        @Override
        public boolean isReady() {

            return true;
        }

        @Override
        public void setReadListener(final ReadListener readListener) {

            throw new UnsupportedOperationException("Async read not supported on cached request body");
        }

        @Override
        public int read() {

            return stream.read();
        }

        @Override
        public int read(final byte[] buffer, final int offset, final int length) {

            return stream.read(buffer, offset, length);
        }
    }
}
