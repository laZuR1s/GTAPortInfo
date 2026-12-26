package app.gtaportinfo;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;

/** Only compare the RT-on track. The overall fields in older snapshots can refer to RT-off. */
final class Lab {
    static final Pattern REPO = Pattern.compile("[A-Za-z0-9][A-Za-z0-9-]{0,38}/[A-Za-z0-9_.-]{1,100}");
    static final Pattern ID = Pattern.compile("[a-zA-Z0-9_-]{1,120}");

    record Split(int reports, Double fps) {}
    record Port(String id, String name, String repo, double score, double fps, double graphics,
                double ram, double vram, boolean ramMin, boolean vramMin, int testers, int reports,
                int evidence, Double works, Double crashes, Map<String, Double> features,
                Map<String, Split> vendors, Map<String, Split> systems, List<Double> range) {}
    record Snapshot(long at, int testers, int reports, List<Port> ports) {}
    record Change(String tag,Long at,boolean preview,String text) {}
    record Version(String repo, String version, String kind, String link, long checked, Long published,
                   String sha, Long commitAt, List<Change> changes) {
        Version { changes=changes==null?List.of():List.copyOf(changes); }
        Version(String repo,String version,String kind,String link,long checked,Long published){
            this(repo,version,kind,link,checked,published,null,null,List.of());
        }
        Version(String repo, String version, String kind, String link, long checked) {
            this(repo,version,kind,link,checked,null);
        }
    }
    record Point(long at, double fps, double score, String release) {}
    record Sample(String id, String gpu, String cpu, int ram, double fps, Double low) {}
    record Hardware(long at, int days, List<Sample> rows) {}

    static boolean validRepo(String s) {
        return s != null && REPO.matcher(s).matches() && !s.endsWith("/.") && !s.endsWith("/..");
    }

    static Snapshot snapshot(JsonNode root) {
        long at = Instant.parse(root.path("updated").asText()).toEpochMilli();
        validDate(at);
        List<Port> ports = new ArrayList<>();
        root.path("builds").fields().forEachRemaining(entry -> {
            String id = entry.getKey();
            JsonNode b = entry.getValue();
            if (!ID.matcher(id).matches() || !"testing".equals(b.path("status").asText())) return;
            JsonNode m = b.path("modes").path("on");
            JsonNode g = m.path("gta");
            int testers = m.path("testers").asInt();
            Double fps = number(g.get("fps"), 1000), render = number(g.get("render"), 1);
            Double score = number(m.get("score"), 100), ram = number(g.get("ramGb"), 2048);
            Double vram = number(g.get("vramGb"), 1024);
            if (testers < 25 || score == null || render == null || fps == null || fps <= 0 ||
                    ram == null || vram == null || !m.path("lab").path("playable").asBoolean()) return;
            for (String field : List.of("perf", "render", "memory", "cards")) {
                if (m.path("need").path(field).asInt(0) > 0) return;
            }
            String name = b.path("name").asText("").strip();
            if (name.isEmpty() || name.length() > 120) return;
            String repo = b.path("repo").asText(null);
            Map<String, Double> features = new TreeMap<>();
            if ("on".equals(b.path("rt").asText("on"))) {
                b.path("features").fields().forEachRemaining(f -> {
                    Double v = number(f.getValue(), 1);
                    if (v != null && ID.matcher(f.getKey()).matches()) features.put(f.getKey(), v);
                });
            }
            List<Double> range = new ArrayList<>();
            for (JsonNode bound : m.path("fpsRange")) {
                Double n = number(bound, 1000);
                if (n != null) range.add(n);
            }
            ports.add(new Port(id, name, Forge.portRepo(id,repo), score, fps, render, ram, vram,
                    m.path("memoryAtLeast").path("ram").asBoolean(), m.path("memoryAtLeast").path("vram").asBoolean(),
                    testers, m.path("reports").asInt(), m.path("withEvidence").asInt(),
                    number(m.get("worksShare"), 1), number(m.get("crashesPerHour"), 10000),
                    features, splits(m.path("byVendor")), splits(m.path("byOs")), range));
        });
        if (ports.isEmpty()) throw new IllegalArgumentException("No eligible Lab results");
        ports.sort(Comparator.comparingDouble(Port::score).reversed());
        return new Snapshot(at, root.path("totals").path("testers").asInt(),
                root.path("totals").path("reports").asInt(), ports);
    }

    private static Map<String, Split> splits(JsonNode n) {
        Map<String, Split> result = new TreeMap<>();
        n.fields().forEachRemaining(e -> {
            int count = e.getValue().path("reports").asInt();
            if (count > 0 && ID.matcher(e.getKey()).matches()) {
                result.put(e.getKey(), new Split(count, number(e.getValue().get("fps"), 1000)));
            }
        });
        return result;
    }

    // Lab /samples rows: GPU index, CPU index, RAM, OS, milestone, FPS, 1% low, flags.
    static Hardware hardware(JsonNode root) {
        long at = root.path("at").asLong();
        validDate(at);
        List<Sample> rows = new ArrayList<>();
        for (JsonNode b : root.path("builds")) {
            String id = b.path("id").asText("");
            if (!ID.matcher(id).matches()) continue;
            for (JsonNode r : b.path("modes").path("on")) {
                if (!r.isArray() || r.size() < 7 || r.get(4).asInt() < 4) continue;
                String gpu = root.path("gpus").path(r.get(0).asInt(-1)).asText("");
                String cpu = root.path("cpus").path(r.get(1).asInt(-1)).asText("");
                Double fps = number(r.get(5), 1000), low = number(r.get(6), 1000);
                if (gpu.isBlank() || fps == null || fps <= 0) continue;
                rows.add(new Sample(id, gpu, cpu, r.get(2).asInt(), fps,
                        low != null && low > 0 && low <= fps ? low : null));
            }
        }
        if (rows.isEmpty()) throw new IllegalArgumentException("No samples");
        return new Hardware(at, root.path("days").asInt(), rows);
    }

    private static void validDate(long at) {
        if (at < 1_700_000_000_000L || at > System.currentTimeMillis() + 3600000L)
            throw new IllegalArgumentException("Invalid Lab timestamp");
    }

    private static Double number(JsonNode n, double max) {
        if (n == null || !n.isNumber()) return null;
        double value = n.asDouble();
        return value >= 0 && value <= max ? value : null;
    }
}
