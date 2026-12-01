package com.tacticalmc.content;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Set;

/**
 * Reads a public GitHub repository over plain HTTPS: the contents API for a
 * listing, raw.githubusercontent for the bytes.
 *
 * <p>No token is involved, which is why the content repository has to be public.
 * Every failure is reported as a {@link ContentException} carrying the status or
 * the reason, and no body above {@link #MAX_BODY_BYTES} is accepted.
 */
public final class GitHubContent implements ContentSource {
    public static final long MAX_BODY_BYTES = 64L * 1024L * 1024L;
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(15);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(60);

    private final String owner;
    private final String repo;
    private final String ref;
    private final Set<String> extensions;
    private final HttpClient http;

    public GitHubContent(String owner, String repo, String ref, Set<String> extensions) {
        this.owner = owner;
        this.repo = repo;
        this.ref = ref;
        this.extensions = extensions;
        this.http = HttpClient.newBuilder()
                .connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    @Override
    public List<ContentItem> list(String path) throws ContentException {
        String body = get(ContentIndex.listingUrl(this.owner, this.repo, this.ref, path));
        return ContentIndex.parse(body, this.extensions);
    }

    @Override
    public byte[] download(String path, ContentItem item) throws ContentException {
        if (item == null) {
            throw new ContentException("no item to download");
        }
        String name = ContentIndex.safeName(item.name());
        if (name == null) {
            throw new ContentException("refusing an unsafe name: " + item.name());
        }
        String url = ContentIndex.downloadUrl(this.owner, this.repo, this.ref, path, name);
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(REQUEST_TIMEOUT)
                .header("User-Agent", "tacticalmc-content-sync")
                .header("Accept", "application/vnd.github+json")
                .GET()
                .build();
        HttpResponse<byte[]> response = send(request, url);
        int status = response.statusCode();
        if (status != 200) {
            throw new ContentException("GET " + url + " answered " + status);
        }
        byte[] body = response.body();
        if (body.length == 0) {
            throw new ContentException("empty body from " + url);
        }
        return body;
    }

    private String get(String url) throws ContentException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(REQUEST_TIMEOUT)
                .header("User-Agent", "tacticalmc-content-sync")
                .header("Accept", "application/vnd.github+json")
                .GET()
                .build();
        HttpResponse<byte[]> response = send(request, url);
        int status = response.statusCode();
        if (status == 404) {
            throw new ContentException("404 from " + url + " (is the repository public?)");
        }
        if (status == 403 || status == 429) {
            throw new ContentException("rate limited (" + status + ") by " + url);
        }
        if (status != 200) {
            throw new ContentException("GET " + url + " answered " + status);
        }
        return new String(response.body(), StandardCharsets.UTF_8);
    }

    private HttpResponse<byte[]> send(HttpRequest request, String url) throws ContentException {
        try {
            HttpResponse<byte[]> response = this.http.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.body() != null && response.body().length > MAX_BODY_BYTES) {
                throw new ContentException("body of " + url + " is larger than the sync limit");
            }
            return response;
        } catch (IOException e) {
            throw new ContentException("could not reach " + url + ": " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ContentException("interrupted while fetching " + url, e);
        }
    }
}
