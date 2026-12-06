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

import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.http.CacheControl;

/**
 * Entity tags for stored attachment files, shared by the blocking and the non-blocking file endpoints.
 *
 * <p>
 * A stored file never changes: replacing an attachment writes a new file with a new identifier. The
 * identifier is therefore a strong validator of the bytes, and it is what the tag carries. That makes
 * the reads addressed by purpose rather than by identifier — the current file of a one-file attachment,
 * a derived variant — cheap to revalidate: a client holding the file sends its tag, and while the
 * address still resolves to the same file the answer is {@code 304 Not Modified} with no body; once the
 * attachment is replaced, the tag no longer matches and the new file is sent.
 * </p>
 *
 * {@snippet :
 *
 * if (FileEntityTags.matches(ifNoneMatch, metadata.getId())) {
 *
 *     return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(FileEntityTags.of(metadata.getId())).build();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ConditionalRequestSupport
 * @since  0.9.0
 */
public final class FileEntityTags {

    /** The quote a strong entity tag is written between. */
    private static final String QUOTE = "\"";

    /** The prefix marking a weak entity tag. */
    private static final String WEAK_PREFIX = "W/";

    /** The wildcard matching any current representation. */
    private static final String ANY = "*";

    /** Separates the tags of an {@code If-None-Match} list. */
    private static final String LIST_SEPARATOR = ",";

    private FileEntityTags() {

        // Not instantiable
    }

    /**
     * Returns the entity tag of a stored file.
     *
     * @param  fileId the stored file's identifier.
     * @return        the quoted strong tag, for example {@code "5f1c…"}.
     */
    public static String of(final UUID fileId) {

        return QUOTE + fileId + QUOTE;
    }

    /**
     * The caching a file read carries: {@code private, no-cache}.
     *
     * <p>
     * Private, because a file is read by an authorised caller and a shared cache
     * must not hand it to another. No-cache, because a client may keep it but
     * revalidates on every use: the tag makes that a {@code 304} with no body,
     * and the revalidation re-checks the caller's access. Without an explicit
     * value the security chain's default forbids storing the file at all, so the
     * tag could never save a download.
     * </p>
     *
     * {@snippet :
     *
     * return ResponseEntity.ok().eTag(FileEntityTags.of(metadata.getId())).cacheControl(FileEntityTags.revalidated());
     * }
     *
     * @return the {@code Cache-Control} value.
     */
    public static CacheControl revalidated() {

        return CacheControl.noCache().cachePrivate();
    }

    /**
     * Whether an {@code If-None-Match} header names the stored file, so the answer is
     * {@code 304 Not Modified}.
     *
     * <p>
     * Compared weakly, as RFC 9110 prescribes for {@code If-None-Match}: a tag the client holds as weak
     * still names the same file. The wildcard matches any file, since the address resolved to one.
     * </p>
     *
     * @param  ifNoneMatch the header's value; {@code null} or blank when the client holds nothing.
     * @param  fileId      the identifier of the file the address resolves to.
     * @return             whether the client already holds that file.
     */
    public static boolean matches(final @Nullable String ifNoneMatch, final UUID fileId) {

        if (ifNoneMatch == null || ifNoneMatch.isBlank()) {

            return false;
        }
        final String current = of(fileId);

        for (final String candidate: ifNoneMatch.split(LIST_SEPARATOR)) {

            final String tag = candidate.trim();

            if (ANY.equals(tag) || current.equals(withoutWeakness(tag))) {

                return true;
            }
        }
        return false;
    }

    private static String withoutWeakness(final String tag) {

        if (tag.startsWith(WEAK_PREFIX)) {

            return tag.substring(WEAK_PREFIX.length());
        }
        return tag;
    }
}
