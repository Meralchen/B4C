package com.tacticalmc.admin;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Loads the console's single self-contained HTML page from the mod jar. */
public final class AdminPage {
    private static final String RESOURCE = "/assets/tacticalmc/admin/console.html";
    private static String cached;

    private AdminPage() {
    }

    /** The page, or a short diagnostic page when the resource is missing. */
    public static synchronized String html() {
        if (cached == null) {
            try (InputStream in = AdminPage.class.getResourceAsStream(RESOURCE)) {
                if (in == null) {
                    return missing();
                }
                cached = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                return missing();
            }
        }
        return cached;
    }

    private static String missing() {
        return "<!doctype html><meta charset=utf-8><title>B4C admin</title>"
                + "<body style=\"background:#0b0d0f;color:#e8eef2;font:14px sans-serif;padding:24px\">"
                + "<h1>B4C TaxtixleMC admin</h1>"
                + "<p>The console page is missing from this build. The JSON API is still available "
                + "at <code>/admin/api/state</code>.</p></body>";
    }
}
