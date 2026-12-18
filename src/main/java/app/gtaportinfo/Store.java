package app.gtaportinfo;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.*;
import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.io.IOException;
import java.util.*;
import static app.gtaportinfo.Lab.*;

@Component
class Store {
    private final JdbcTemplate db;
    private final ObjectMapper json;

    Store(JdbcTemplate db, ObjectMapper json) {
        this.db = db;
        this.json = json;
    }

    @PostConstruct
    void init() throws IOException {
        if (latestTime() == 0) {
            save(snapshot(seed("lab")));
            Snapshot older = snapshot(seed("archive"));
            db.update("insert into lab_snapshot values (?, ?)", older.at(), encode(older));
        }
        if (hardwareTime() == 0) save(hardware(seed("samples")));
        var existing = versions();
        for (var item : seed("versions")) {
            Version v = json.treeToValue(item, Version.class);
            var old=existing.get(v.repo());
            if (old==null) save(v);
            else if (old.published()==null && v.published()!=null && "release".equals(old.kind())
                    && Objects.equals(old.version(),v.version())) {
                var dated=new Version(old.repo(),old.version(),old.kind(),old.link(),old.checked(),v.published());
                db.update("update github_version set payload=? where repo=?",encode(dated),old.repo());
            }
        }
    }

    private JsonNode seed(String name) throws IOException {
        try (var stream = new ClassPathResource("seeds/" + name + ".json").getInputStream()) {
            return json.readTree(stream);
        }
    }

    long latestTime() {
        return db.queryForObject("select coalesce(max(taken),0) from lab_snapshot", Long.class);
    }

    long hardwareTime() {
        return db.queryForObject("select coalesce(max(taken),0) from hardware", Long.class);
    }

    @Transactional
    public void save(Snapshot s) {
        if (s.at() <= latestTime()) return;
        db.update("insert into lab_snapshot values (?, ?)", s.at(), encode(s));
        db.update("delete from lab_snapshot where taken < ?", s.at() - 180L * 86400000);
    }

    @Transactional
    public void save(Hardware h) {
        if (h.at() <= hardwareTime()) return;
        db.update("insert into hardware values (?, ?)", h.at(), encode(h));
        db.update("delete from hardware where taken < ?", h.at());
    }

    @Transactional
    public void save(Version v) {
        Version old = versions().get(v.repo());
        if (old != null && old.checked() >= v.checked()) return;
        if (v.version() != null && (old == null || !v.version().equals(old.version()))) {
            db.update("insert into version_log values (?, ?, ?)", v.repo(), v.checked(), v.version());
        }
        if (old != null) db.update("delete from github_version where repo = ?", v.repo());
        db.update("insert into github_version values (?, ?, ?)", v.repo(), v.checked(), encode(v));
    }

    Snapshot latest() {
        return decode(db.queryForObject("select payload from lab_snapshot order by taken desc limit 1",
                String.class), Snapshot.class);
    }

    String samples() {
        return db.queryForObject("select payload from hardware order by taken desc limit 1", String.class);
    }

    Map<String,Version> versions() {
        Map<String,Version> versions = new HashMap<>();
        db.query("select repo, payload from github_version", rs -> {
            versions.put(rs.getString(1), decode(rs.getString(2), Version.class));
        });
        return versions;
    }

    Map<String,List<Point>> history() {
        var releases = new HashMap<String, TreeMap<Long,String>>();
        db.query("select repo, observed, label from version_log", rs -> {
            releases.computeIfAbsent(rs.getString(1), k -> new TreeMap<>())
                    .put(rs.getLong(2) * 1000L, rs.getString(3));
        });
        var history = new HashMap<String, List<Point>>();
        // One observation per UTC day plus the last 24 hours at full resolution.
        db.query("""
                select payload from lab_snapshot
                where taken in (select max(taken) as last_time from lab_snapshot group by taken / 86400000)
                   or taken >= ?
                order by taken
                """, rs -> {
            Snapshot s = decode(rs.getString(1), Snapshot.class);
            for (Port p : s.ports()) {
                var tags = releases.get(p.repo());
                var tag = tags == null ? null : tags.floorEntry(s.at());
                history.computeIfAbsent(p.id(), k -> new ArrayList<>()).add(
                        new Point(s.at(), p.fps(), p.score(), tag == null ? null : tag.getValue()));
            }
        }, latestTime() - 86400000L);
        return history;
    }

    private String encode(Object v) {
        try { return json.writeValueAsString(v); }
        catch (JsonProcessingException e) { throw new IllegalStateException(e); }
    }

    private <T> T decode(String value, Class<T> type) {
        try { return json.readValue(value, type); }
        catch (JsonProcessingException e) { throw new IllegalStateException(e); }
    }
}
