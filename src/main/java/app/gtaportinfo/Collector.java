package app.gtaportinfo;

import com.fasterxml.jackson.databind.*;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.GZIPInputStream;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import static app.gtaportinfo.Lab.*;

@Component
class Collector {
    private static final Logger LOG = LoggerFactory.getLogger(Collector.class);
    private static final String LAB = "https://portwatch-vi.xyz";
    private static final String GITHUB = "https://api.github.com/repos/";
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(12))
            .version(HttpClient.Version.HTTP_1_1).build();
    private final Store store;
    private final ObjectMapper mapper;
    private final boolean online;
    private final String token;
    private volatile boolean running;
    private volatile long attempted;
    private volatile String lab = "seed", hardware = "seed", github = "seed";

    Collector(Store store, ObjectMapper mapper, @Value("${app.online}") boolean online,
              @Value("${app.github-token}") String token) {
        this.store = store;
        this.mapper = mapper;
        this.online = online;
        this.token = token;
    }

    record State(boolean online, boolean running, long attempted, String lab, String hardware, String github) {}
    State state() { return new State(online, running, attempted, lab, hardware, github); }

    @Scheduled(initialDelay=1200, fixedDelay=1800000)
    synchronized boolean start() {
        long now = System.currentTimeMillis();
        if (!online || running || now - attempted < 60_000) return false;
        attempted = now;
        running = true;
        Thread.startVirtualThread(() -> {
            try (var tasks = Executors.newVirtualThreadPerTaskExecutor()) {
                var community = tasks.submit(() -> {
                    try {
                        var next = snapshot(fetch(LAB + "/data/community.json"));
                        if (next.at() < store.latestTime()) throw new IOException("Older snapshot");
                        store.save(next);
                        lab = "ok";
                    } catch (Exception e) {
                        lab = "cached";
                        LOG.warn("Lab unavailable: {}", e.toString());
                    }
                });
                tasks.submit(() -> {
                    try {
                        var next = hardware(fetch(LAB + "/api/lab/samples"));
                        if (next.at() < store.hardwareTime()) throw new IOException("Older samples");
                        store.save(next);
                        hardware = "ok";
                    } catch (Exception e) {
                        hardware = "cached";
                        LOG.warn("Samples unavailable: {}", e.toString());
                    }
                });
                community.get();
                checkVersions();
            } catch (Exception e) {
                github = "cached";
                LOG.warn("Sync interrupted: {}", e.toString());
            } finally { running = false; }
        });
        return true;
    }

    private void checkVersions() {
        var versions = store.versions();
        var repos = store.latest().ports().stream().map(Port::repo).filter(Lab::validRepo).distinct()
                .sorted(Comparator.comparingLong(r -> versions.containsKey(r) ? versions.get(r).checked() : 0))
                .limit(15).toList();
        boolean failed = false, checked = false;
        long now = Instant.now().getEpochSecond();
        for (String repo : repos) {
            var existing = versions.get(repo);
            if (existing != null && now - existing.checked() < 1800 && !"seed".equals(github)) continue;
            try {
                store.save(version(repo, now));
                checked = true;
            } catch (Exception e) {
                failed = true;
                LOG.warn("GitHub {}: {}", repo, e.toString());
                if (e instanceof Status s && (s.code == 403 || s.code == 429) ||
                        e instanceof InterruptedException || e instanceof HttpTimeoutException) break;
            }
        }
        if (failed) github = "cached";
        else if (checked) github = "ok";
    }

    Version version(String repo, long now) throws IOException, InterruptedException {
        if (!validRepo(repo)) throw new IllegalArgumentException();
        String base = GITHUB + repo;
        try {
            for (String suffix : List.of("/releases/latest", "/tags?per_page=1", "/commits?per_page=1")) {
                try {
                    var data = fetch(base + suffix);
                    String v = suffix.startsWith("/releases") ? data.path("tag_name").asText("") :
                            suffix.startsWith("/tags") ? data.path(0).path("name").asText("") :
                            data.path(0).path("sha").asText("");
                    if (v.isBlank() || v.length() > 255) continue;
                    String kind = suffix.startsWith("/releases") ? "release" :
                            suffix.startsWith("/tags") ? "tag" : "commit";
                    String path = switch (kind) {
                        case "release" -> "/releases/tag/";
                        case "tag" -> "/tree/";
                        default -> "/commit/";
                    };
                    String url = "https://github.com/" + repo + path +
                            java.net.URLEncoder.encode(v, java.nio.charset.StandardCharsets.UTF_8).replace("+", "%20");
                    Long published = null;
                    if (kind.equals("release") && data.path("published_at").isTextual()) {
                        try { published = Instant.parse(data.path("published_at").asText()).getEpochSecond(); }
                        catch (DateTimeException ignored) { /* No reliable date. */ }
                    }
                    return new Version(repo, kind.equals("commit") ? v.substring(0, Math.min(8,v.length())) : v, kind, url, now,published);
                } catch (Status s) {
                    if (s.code != 404) throw s;
                }
            }
            return new Version(repo, null, "missing", null, now);
        } catch (Status s) {
            if (s.code == 451) return new Version(repo, null, "blocked", null, now);
            throw s;
        }
    }

    static class Status extends IOException {
        final int code;
        Status(int code) { super("HTTP " + code); this.code = code; }
    }

    JsonNode fetch(String url) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(35))
                .header("User-Agent", "GTAPortInfo/1.0").header("Accept", "application/json")
                .header("Accept-Encoding", "gzip");
        if (url.startsWith(GITHUB) && !token.isBlank()) request.header("Authorization", "Bearer " + token);
        var response = client.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) throw new Status(response.statusCode());
        var raw = new ByteArrayInputStream(response.body());
        try (InputStream body = response.headers().firstValue("Content-Encoding").orElse("").equalsIgnoreCase("gzip")
                ? new GZIPInputStream(raw) : raw) {
            int max = 8 * 1024 * 1024;
            byte[] bytes = body.readNBytes(max + 1);
            if (bytes.length > max) throw new IOException("Payload too large");
            return mapper.readTree(bytes);
        }
    }
}
