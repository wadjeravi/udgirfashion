package com.texity.udgirfashion.support;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;

import java.io.IOException;
import java.io.UncheckedIOException;

/** One real PostgreSQL 17 for the whole test run (started on first use, stopped when the JVM exits). */
public final class EmbeddedPostgres17 {

    private static EmbeddedPostgres instance;

    private EmbeddedPostgres17() {
    }

    public static synchronized EmbeddedPostgres get() {
        if (instance == null) {
            try {
                // Throwaway test data: skip waiting for the disk on every write.
                instance = EmbeddedPostgres.builder()
                        .setServerConfig("fsync", "off")
                        .setServerConfig("full_page_writes", "off")
                        .start();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    instance.close();
                } catch (IOException ignored) {
                    // the JVM is exiting anyway
                }
            }));
        }
        return instance;
    }
}
