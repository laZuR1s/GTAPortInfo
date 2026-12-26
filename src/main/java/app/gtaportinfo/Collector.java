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
    volatile Set<Forge> enabled=Set.of(Forge.values());
    volatile List<String> tracking=List.of();
    volatile int interval=30;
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
        var queue=new LinkedHashSet<>(tracking);
        queue.add(Forge.VODKA);
        store.latest().ports().stream().map(Port::repo).filter(r->Forge.of(r)!=null)
            .sorted(Comparator.comparingLong(r->versions.containsKey(r)?versions.get(r).checked():0)).forEach(queue::add);
        long now=Instant.now().getEpochSecond();
        Set<Forge> limited=ConcurrentHashMap.newKeySet();
        var eligible=queue.stream().filter(r->Forge.of(r)!=null && enabled.contains(Forge.of(r)))
                .filter(r->!versions.containsKey(r)||now-versions.get(r).checked()>=interval*60||"seed".equals(github))
                .sorted(Comparator.<String>comparingInt(r->r.equals(Forge.VODKA)?0:tracking.contains(r)?1:2)
                        .thenComparingLong(r->versions.containsKey(r)?versions.get(r).checked():0))
                .limit(36).toList();
        boolean failed=false,checked=false;
        try(var tasks=Executors.newVirtualThreadPerTaskExecutor()){
            for(var f:enabled){
                var group=eligible.stream().filter(k->Forge.of(k)==f).toList();
                if(group.isEmpty())continue;
                tasks.submit(()->{
                    for(String key:group)try{
                        var next=version(key,now);
                        store.save(next);
                    }catch(Exception ex){
                        limited.add(f);
                        if(ex instanceof Status s&&(s.code==403||s.code==429)||ex instanceof InterruptedException)break;
                    }
                });
                checked=true;
            }
        }
        failed=!limited.isEmpty();
        if(failed)github="cached";else if(checked)github="ok";
    }

    Version version(String repo,long now)throws IOException,InterruptedException{
        return Forge.inspect(repo,now,this::fetch);
    }

    Version inspect(String key)throws IOException,InterruptedException{
        if(!online||Forge.of(key)==null||!enabled.contains(Forge.of(key)))throw new IOException();
        var found=version(key,Instant.now().getEpochSecond());
        store.save(found);
        return found;
    }

    List<String> search(Forge f,String query)throws IOException,InterruptedException{
        if(!online||!enabled.contains(f)||query.isBlank()||query.length()>100)return List.of();
        return f.matches(fetch(f.searchUrl(query)));
    }

    static class Status extends IOException {
        final int code;
        Status(int code) { super("HTTP " + code); this.code = code; }
    }

    JsonNode fetch(String url) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(18))
                .header("User-Agent", "GTAPortInfo/1.1").header("Accept", "application/json")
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
