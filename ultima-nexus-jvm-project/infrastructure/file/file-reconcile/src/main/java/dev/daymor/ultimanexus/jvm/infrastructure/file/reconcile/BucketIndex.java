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

package dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentFileTables;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileKeyTable;

/**
 * The buckets the attachments declare, each with the tables pooled from every attachment sharing it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BucketIndex {

    /** The pooled tables of each bucket, in bucket order. */
    private final Map<String, List<FileKeyTable>> tablesByBucket = new TreeMap<>();

    /** The attachment that declared each table first. */
    private final Map<FileKeyTable, String> declaredBy = new LinkedHashMap<>();

    /**
     * Pools the attachments' tables by bucket.
     *
     * @param attachments the attachments, each naming its bucket and tables.
     */
    BucketIndex(final Collection<AttachmentFileTables> attachments) {

        final Map<String, Set<FileKeyTable>> pooled = new TreeMap<>();

        for (final AttachmentFileTables attachment: attachments) {

            poolOf(pooled, attachment.bucket()).addAll(attachment.tables());
            attachment.tables().forEach(table -> declaredBy.putIfAbsent(table, attachment.attachment()));
        }
        pooled.forEach((bucket, tables) -> tablesByBucket.put(bucket, List.copyOf(tables)));
    }

    private static Set<FileKeyTable> poolOf(final Map<String, Set<FileKeyTable>> pooled, final String bucket) {

        return pooled.computeIfAbsent(bucket, name -> new LinkedHashSet<>());
    }

    /**
     * Lists the declared buckets.
     *
     * @return the buckets, sorted.
     */
    List<String> buckets() {

        return List.copyOf(tablesByBucket.keySet());
    }

    /**
     * Tells whether an attachment declares the bucket.
     *
     * @param  bucket the bucket.
     * @return        {@code true} when declared.
     */
    boolean declares(final String bucket) {

        return tablesByBucket.containsKey(bucket);
    }

    /**
     * Returns the tables recording the files of a bucket.
     *
     * @param  bucket a declared bucket.
     * @return        the pooled tables.
     */
    List<FileKeyTable> tables(final String bucket) {

        return tablesByBucket.get(bucket);
    }

    /**
     * Names the attachment that declared a table.
     *
     * @param  table a declared table.
     * @return       the attachment's name.
     */
    String attachmentOf(final FileKeyTable table) {

        return declaredBy.get(table);
    }
}
