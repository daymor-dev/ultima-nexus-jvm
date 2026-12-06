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

import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentFileTables;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileKeyTable;

/**
 * Builds the attachment declarations the tests reconcile.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class AttachmentDeclarations {

    /** The id column of every test table. */
    static final String ID = "id";

    /** The owner column of every test table. */
    static final String OWNER = "owner_id";

    /** The key column of every test table. */
    static final String KEY = "storage_key";

    private AttachmentDeclarations() {

    }

    static FileKeyTable table(final String name) {

        return new FileKeyTable(name, ID, OWNER, KEY);
    }

    static AttachmentFileTables attachment(final String name, final String bucket, final FileKeyTable table) {

        return new AttachmentFileTables() {

            @Override
            public String attachment() {

                return name;
            }

            @Override
            public String bucket() {

                return bucket;
            }

            @Override
            public List<FileKeyTable> tables() {

                return List.of(table);
            }
        };
    }
}
