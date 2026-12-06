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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the {@link ConditionalRequestSupport} RFC 7232
 * helpers — header building, precondition evaluation, malformed
 * input fail-closed semantics, and second-precision truncation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ConditionalRequestSupportTest {

    /** Sample fixed instant used across timestamp tests. */
    private static final Instant FIXED = Instant.parse("2026-05-09T12:00:00Z");

    /** RFC 1123 representation of {@link #FIXED}. */
    private static final String FIXED_HTTP_DATE
        = DateTimeFormatter.RFC_1123_DATE_TIME.format(ZonedDateTime.ofInstant(FIXED, ZoneOffset.UTC));

    /** Sample body shared across response-builder tests. */
    private static final String BODY = "ok";

    /** Sample server-side optimistic-lock version shared across If-Match tests. */
    private static final long VERSION_FIVE = 5L;

    /** Sample server-side optimistic-lock version used by response-builder tests. */
    private static final long VERSION_THREE = 3L;

    /** Sample server-side optimistic-lock version used by response-builder tests. */
    private static final long VERSION_SEVEN = 7L;

    /** The strong ETag of {@link #VERSION_SEVEN}. */
    private static final String SEVEN_TAG = "\"7\"";

    /** Strong ETag literal corresponding to {@link #VERSION_FIVE}. */
    private static final String TAG_FIVE = "\"5\"";

    /** Strong ETag literal corresponding to {@link #VERSION_THREE}. */
    private static final String TAG_THREE = "\"3\"";

    /** Weak-form ETag literal corresponding to {@link #VERSION_FIVE} (RFC 7232 §2.3). */
    private static final String WEAK_TAG_FIVE = "W/\"5\"";

    /** Strong ETag literal that never matches the test fixtures. */
    private static final String TAG_NINETY_NINE = "\"99\"";

    /** Trailing fragment used to build comma-separated tag-list test inputs. */
    private static final String TAG_LIST_TAIL = ", \"7\"";

    /** Malformed ETag fixture shared across If-Match / If-None-Match malformed-input tests. */
    private static final String MALFORMED_ETAG = "not-an-etag";

    /** Malformed HTTP-date fixture shared across If-Unmodified-Since / If-Modified-Since malformed-input tests. */
    private static final String MALFORMED_HTTP_DATE = "not a date";

    /** Expected {@code Cache-Control} directive on write responses. */
    private static final String CACHE_CONTROL_NO_STORE = "no-store";

    @Nested
    class EtagBuildingTests {

        @Test
        void shouldBuildStrongEtagFromVersion() {

            assertThat(ConditionalRequestSupport.etagOf(VERSION_FIVE)).isEqualTo(TAG_FIVE);
        }

        @Test
        void shouldReturnNullEtagWhenVersionIsNull() {

            assertThat(ConditionalRequestSupport.etagOf(null)).isNull();
        }
    }

    @Nested
    class ResponseBuildingTests {

        @Test
        void shouldEmitEtagHeaderWhenVersionPresent() {

            final ResponseEntity<String> response = ConditionalRequestSupport.okWithEtag(BODY, VERSION_SEVEN);

            assertThat(response.getHeaders().getETag()).isEqualTo(SEVEN_TAG);
            assertThat(response.getBody()).isEqualTo(BODY);
        }

        @Test
        void shouldOmitEtagHeaderWhenVersionNull() {

            final ResponseEntity<String> response = ConditionalRequestSupport.okWithEtag(BODY, null);

            assertThat(response.getHeaders().getETag()).isNull();
            assertThat(response.getBody()).isEqualTo(BODY);
        }

        @Test
        void shouldEmitLastModifiedHeaderTruncatedToSecondPrecision() {

            final Instant withNanos = Instant.parse("2026-05-09T12:00:00.123456789Z");

            final ResponseEntity<String> response = ConditionalRequestSupport.okWithLastModified(BODY, withNanos);

            assertThat(response.getHeaders().getLastModified())
                .isEqualTo(withNanos.truncatedTo(ChronoUnit.SECONDS).toEpochMilli());
        }

        @Test
        void shouldOmitLastModifiedHeaderWhenInstantIsNull() {

            final ResponseEntity<String> response = ConditionalRequestSupport.okWithLastModified(BODY, null);

            assertThat(response.getHeaders().getFirst(HttpHeaders.LAST_MODIFIED)).isNull();
        }

        @Test
        void shouldEmitBothHeadersWhenBothValuesPresent() {

            final ResponseEntity<String> response = ConditionalRequestSupport.okWith(BODY, VERSION_THREE, FIXED);

            assertThat(response.getHeaders().getETag()).isEqualTo(TAG_THREE);
            assertThat(response.getHeaders().getLastModified()).isEqualTo(FIXED.toEpochMilli());
        }

        @Test
        void shouldEmitOnlyEtagWhenLastModifiedNull() {

            final ResponseEntity<String> response = ConditionalRequestSupport.okWith(BODY, VERSION_THREE, null);

            assertThat(response.getHeaders().getETag()).isEqualTo(TAG_THREE);
            assertThat(response.getHeaders().getFirst(HttpHeaders.LAST_MODIFIED)).isNull();
        }

        @Test
        void shouldEmitOnlyLastModifiedWhenVersionNull() {

            final ResponseEntity<String> response = ConditionalRequestSupport.okWith(BODY, null, FIXED);

            assertThat(response.getHeaders().getETag()).isNull();
            assertThat(response.getHeaders().getLastModified()).isEqualTo(FIXED.toEpochMilli());
        }
    }

    @Nested
    class IfMatchPreconditionTests {

        @Test
        void shouldPassWhenHeaderAbsent() {

            assertThat(ConditionalRequestSupport.ifMatchPasses(null, 0L)).isTrue();
        }

        @Test
        void shouldPassWhenHeaderBlank() {

            assertThat(ConditionalRequestSupport.ifMatchPasses("   ", 0L)).isTrue();
        }

        @Test
        void shouldPassWhenSingleTagMatches() {

            assertThat(ConditionalRequestSupport.ifMatchPasses(TAG_FIVE, VERSION_FIVE)).isTrue();
        }

        @Test
        void shouldFailWhenSingleTagDoesNotMatch() {

            assertThat(ConditionalRequestSupport.ifMatchPasses("\"6\"", VERSION_FIVE)).isFalse();
        }

        @Test
        void shouldPassWhenAnyTagInListMatches() {

            assertThat(
                ConditionalRequestSupport.ifMatchPasses(TAG_THREE + ", " + TAG_FIVE + TAG_LIST_TAIL, VERSION_FIVE))
                .isTrue();
        }

        @Test
        void shouldFailWhenNoTagInListMatches() {

            assertThat(ConditionalRequestSupport.ifMatchPasses(TAG_THREE + ", \"4\"", VERSION_FIVE)).isFalse();
        }

        @Test
        void shouldPassWhenWildcardAndEntityExists() {

            assertThat(ConditionalRequestSupport.ifMatchPasses("*", 0L)).isTrue();
        }

        @Test
        void shouldFailWhenWildcardButEntityDoesNotExist() {

            assertThat(ConditionalRequestSupport.ifMatchPasses("*", null)).isFalse();
        }

        @Test
        void shouldFailWhenNonWildcardHeaderAndCurrentVersionNull() {

            assertThat(ConditionalRequestSupport.ifMatchPasses(TAG_FIVE, null)).isFalse();
        }

        @Test
        void shouldFailOnMalformedTag() {

            assertThat(ConditionalRequestSupport.ifMatchPasses(MALFORMED_ETAG, VERSION_FIVE)).isFalse();
        }
    }

    @Nested
    class IfUnmodifiedSincePreconditionTests {

        @Test
        void shouldPassWhenHeaderAbsent() {

            assertThat(ConditionalRequestSupport.ifUnmodifiedSincePasses(null, FIXED)).isTrue();
        }

        @Test
        void shouldPassWhenServerTimestampIsNull() {

            assertThat(ConditionalRequestSupport.ifUnmodifiedSincePasses(FIXED_HTTP_DATE, null)).isTrue();
        }

        @Test
        void shouldPassWhenServerTimestampEqualsBound() {

            assertThat(ConditionalRequestSupport.ifUnmodifiedSincePasses(FIXED_HTTP_DATE, FIXED)).isTrue();
        }

        @Test
        void shouldPassWhenServerTimestampBeforeBound() {

            final Instant earlier = FIXED.minusSeconds(60);

            assertThat(ConditionalRequestSupport.ifUnmodifiedSincePasses(FIXED_HTTP_DATE, earlier)).isTrue();
        }

        @Test
        void shouldFailWhenServerTimestampStrictlyAfterBound() {

            final Instant later = FIXED.plusSeconds(60);

            assertThat(ConditionalRequestSupport.ifUnmodifiedSincePasses(FIXED_HTTP_DATE, later)).isFalse();
        }

        @Test
        void shouldFailOnMalformedHttpDate() {

            assertThat(ConditionalRequestSupport.ifUnmodifiedSincePasses(MALFORMED_HTTP_DATE, FIXED)).isFalse();
        }

        @Test
        void shouldIgnoreSubSecondPrecisionWhenComparing() {

            final Instant withNanos = FIXED.plusNanos(999_999_999);

            assertThat(ConditionalRequestSupport.ifUnmodifiedSincePasses(FIXED_HTTP_DATE, withNanos)).isTrue();
        }
    }

    @Nested
    class IfNoneMatchPreconditionTests {

        @Test
        void shouldPassWhenHeaderAbsent() {

            assertThat(ConditionalRequestSupport.ifNoneMatchPasses(null, VERSION_FIVE)).isTrue();
        }

        @Test
        void shouldPassWhenHeaderBlank() {

            assertThat(ConditionalRequestSupport.ifNoneMatchPasses("   ", VERSION_FIVE)).isTrue();
        }

        @Test
        void shouldPassWhenServerVersionIsNull() {

            assertThat(ConditionalRequestSupport.ifNoneMatchPasses(TAG_FIVE, null)).isTrue();
        }

        @Test
        void shouldFailWhenWildcardAndEntityExists() {

            assertThat(ConditionalRequestSupport.ifNoneMatchPasses("*", VERSION_FIVE)).isFalse();
        }

        @Test
        void shouldFailWhenSingleStrongTagMatches() {

            assertThat(ConditionalRequestSupport.ifNoneMatchPasses(TAG_FIVE, VERSION_FIVE)).isFalse();
        }

        @Test
        void shouldFailWhenSingleWeakTagMatches() {

            assertThat(ConditionalRequestSupport.ifNoneMatchPasses(WEAK_TAG_FIVE, VERSION_FIVE)).isFalse();
        }

        @Test
        void shouldPassWhenSingleTagDoesNotMatch() {

            assertThat(ConditionalRequestSupport.ifNoneMatchPasses(TAG_NINETY_NINE, VERSION_FIVE)).isTrue();
        }

        @Test
        void shouldFailWhenAnyTagInListMatches() {

            assertThat(
                ConditionalRequestSupport.ifNoneMatchPasses(TAG_THREE + ", " + TAG_FIVE + TAG_LIST_TAIL, VERSION_FIVE))
                .isFalse();
        }

        @Test
        void shouldFailWhenAnyWeakTagInListMatches() {

            assertThat(ConditionalRequestSupport.ifNoneMatchPasses(TAG_THREE + ", " + WEAK_TAG_FIVE, VERSION_FIVE))
                .isFalse();
        }

        @Test
        void shouldPassOnMalformedTagFailingOpen() {

            assertThat(ConditionalRequestSupport.ifNoneMatchPasses(MALFORMED_ETAG, VERSION_FIVE)).isTrue();
        }
    }

    @Nested
    class IfModifiedSincePreconditionTests {

        @Test
        void shouldPassWhenHeaderAbsent() {

            assertThat(ConditionalRequestSupport.ifModifiedSincePasses(null, FIXED)).isTrue();
        }

        @Test
        void shouldPassWhenServerTimestampIsNull() {

            assertThat(ConditionalRequestSupport.ifModifiedSincePasses(FIXED_HTTP_DATE, null)).isTrue();
        }

        @Test
        void shouldFailWhenServerTimestampEqualsBound() {

            assertThat(ConditionalRequestSupport.ifModifiedSincePasses(FIXED_HTTP_DATE, FIXED)).isFalse();
        }

        @Test
        void shouldFailWhenServerTimestampBeforeBound() {

            final Instant earlier = FIXED.minusSeconds(60);

            assertThat(ConditionalRequestSupport.ifModifiedSincePasses(FIXED_HTTP_DATE, earlier)).isFalse();
        }

        @Test
        void shouldPassWhenServerTimestampStrictlyAfterBound() {

            final Instant later = FIXED.plusSeconds(60);

            assertThat(ConditionalRequestSupport.ifModifiedSincePasses(FIXED_HTTP_DATE, later)).isTrue();
        }

        @Test
        void shouldPassOnMalformedHttpDateFailingOpen() {

            assertThat(ConditionalRequestSupport.ifModifiedSincePasses(MALFORMED_HTTP_DATE, FIXED)).isTrue();
        }

        @Test
        void shouldIgnoreSubSecondPrecisionWhenComparing() {

            final Instant withNanos = FIXED.plusNanos(999_999_999);

            assertThat(ConditionalRequestSupport.ifModifiedSincePasses(FIXED_HTTP_DATE, withNanos)).isFalse();
        }
    }

    @Nested
    class NotModifiedTests {

        @Test
        void shouldEmit304WithBothHeadersWhenBothValuesPresent() {

            final ResponseEntity<Void> response = ConditionalRequestSupport.notModified(VERSION_THREE, FIXED);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_MODIFIED);
            assertThat(response.getBody()).isNull();
            assertThat(response.getHeaders().getETag()).isEqualTo(TAG_THREE);
            assertThat(response.getHeaders().getLastModified()).isEqualTo(FIXED.toEpochMilli());
        }

        @Test
        void shouldEmit304OmittingEtagWhenVersionNull() {

            final ResponseEntity<Void> response = ConditionalRequestSupport.notModified(null, FIXED);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_MODIFIED);
            assertThat(response.getHeaders().getETag()).isNull();
            assertThat(response.getHeaders().getLastModified()).isEqualTo(FIXED.toEpochMilli());
        }

        @Test
        void shouldEmit304OmittingLastModifiedWhenInstantNull() {

            final ResponseEntity<Void> response = ConditionalRequestSupport.notModified(VERSION_THREE, null);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_MODIFIED);
            assertThat(response.getHeaders().getETag()).isEqualTo(TAG_THREE);
            assertThat(response.getHeaders().getFirst(HttpHeaders.LAST_MODIFIED)).isNull();
        }

        @Test
        void shouldEmit304OmittingBothHeadersWhenAllNull() {

            final ResponseEntity<Void> response = ConditionalRequestSupport.notModified(null, null);

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_MODIFIED);
            assertThat(response.getHeaders().getETag()).isNull();
            assertThat(response.getHeaders().getFirst(HttpHeaders.LAST_MODIFIED)).isNull();
        }
    }

    @Nested
    class OkWithNoStoreTests {

        @Test
        void shouldEmitNoStoreCacheControlAlongsideEtagAndLastModified() {

            final ResponseEntity<String> response = ConditionalRequestSupport.okWithNoStore(BODY, VERSION_THREE, FIXED);

            assertThat(response.getHeaders().getCacheControl()).isEqualTo(CACHE_CONTROL_NO_STORE);
            assertThat(response.getHeaders().getETag()).isEqualTo(TAG_THREE);
            assertThat(response.getHeaders().getLastModified()).isEqualTo(FIXED.toEpochMilli());
            assertThat(response.getBody()).isEqualTo(BODY);
        }

        @Test
        void shouldEmitNoStoreCacheControlEvenWhenBothValidatorsNull() {

            final ResponseEntity<String> response = ConditionalRequestSupport.okWithNoStore(BODY, null, null);

            assertThat(response.getHeaders().getCacheControl()).isEqualTo(CACHE_CONTROL_NO_STORE);
            assertThat(response.getHeaders().getETag()).isNull();
            assertThat(response.getHeaders().getFirst(HttpHeaders.LAST_MODIFIED)).isNull();
            assertThat(response.getBody()).isEqualTo(BODY);
        }
    }

    @Nested
    class ExpectedVersion {

        @Test
        void shouldReadTheVersionFromStrongTag() {

            assertThat(ConditionalRequestSupport.expectedVersion(SEVEN_TAG)).isEqualTo(VERSION_SEVEN);
        }

        @Test
        void shouldReadTheFirstVersionOfTheList() {

            assertThat(ConditionalRequestSupport.expectedVersion("\"7\", \"9\"")).isEqualTo(VERSION_SEVEN);
        }

        @Test
        void shouldNameNoVersionWhenTheHeaderIsAbsentBlankOrTheWildcard() {

            assertThat(ConditionalRequestSupport.expectedVersion(null)).isNull();
            assertThat(ConditionalRequestSupport.expectedVersion(" ")).isNull();
            assertThat(ConditionalRequestSupport.expectedVersion("*")).isNull();
        }

        @Test
        void shouldRefuseTagsThatAreNotVersions() {

            assertThatThrownBy(() -> ConditionalRequestSupport.expectedVersion("W/\"abc\""))
                .isInstanceOf(PreconditionFailedException.class);
        }
    }
}
