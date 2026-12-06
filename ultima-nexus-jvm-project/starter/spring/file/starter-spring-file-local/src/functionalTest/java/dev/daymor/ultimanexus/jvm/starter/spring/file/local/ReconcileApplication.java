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

package dev.daymor.ultimanexus.jvm.starter.spring.file.local;

import java.util.List;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentFileTables;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileKeyTable;

/**
 * An application whose file support is {@code starter-spring-file-local} and nothing else, with one attachment.
 *
 * <p>
 * The attachment stands in for what {@code @StoreFile} generates: the {@code track} bucket, recorded in the
 * {@code track_file} table that {@code schema.sql} creates.
 * </p>
 *
 * {@snippet :
 *
 * // java -cp <test classpath> ReconcileApplication files reconcile
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootApplication
public class ReconcileApplication {

    /** The bucket the attachment stores into. */
    static final String BUCKET = "track";

    /**
     * Starts the application.
     *
     * @param args the command line, such as {@code files reconcile}.
     */
    public static void main(final String[] args) {

        SpringApplication.run(ReconcileApplication.class, args);
    }

    /**
     * The attachment the processor would generate for a {@code Track} with a stored file.
     *
     * @return the attachment's bucket and table.
     */
    @Bean
    public AttachmentFileTables trackFileTables() {

        return new AttachmentFileTables() {

            @Override
            public String attachment() {

                return "Track";
            }

            @Override
            public String bucket() {

                return BUCKET;
            }

            @Override
            public List<FileKeyTable> tables() {

                return List.of(new FileKeyTable("track_file", "id", null, "storage_key"));
            }
        };
    }
}
