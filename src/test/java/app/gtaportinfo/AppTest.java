package app.gtaportinfo;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static app.gtaportinfo.Lab.*;

@SpringBootTest(properties={"app.online=false","spring.datasource.url=jdbc:h2:mem:test;MODE=PostgreSQL",
        "spring.datasource.username=sa","spring.datasource.password="})
@AutoConfigureMockMvc
class AppTest {
    @Autowired MockMvc web;
    @Autowired ObjectMapper json;
    @Autowired Store store;
    @Autowired Collector collector;

    @Test void bootstrapAndReadApi() throws Exception {
        web.perform(get("/api/dashboard")).andExpect(status().isOk())
                .andExpect(jsonPath("$.lab.ports.length()").value(11))
                .andExpect(jsonPath("$.lab.ports[0].name").value("vodka"))
                .andExpect(jsonPath("$.lab.ports[0].fps").value(28.8))
                .andExpect(jsonPath("$.history.vodka.length()").value(2))
                .andExpect(jsonPath("$.state.online").value(false));
        web.perform(get("/api/samples")).andExpect(status().isOk())
                .andExpect(jsonPath("$.rows[0].gpu").isString());
        web.perform(post("/api/refresh").header("X-GTAPortInfo","refresh"))
                .andExpect(jsonPath("$.started").value(false));
        web.perform(post("/api/refresh")).andExpect(status().is4xxClientError());
    }

    @Test void rejectsEmptyAndIncompleteData() throws Exception {
        ObjectNode input=(ObjectNode)json.readTree(getClass().getResourceAsStream("/seeds/lab.json"));
        ObjectNode builds=(ObjectNode)input.get("builds");
        builds.retain("vodka");
        var p=(ObjectNode)builds.get("vodka");
        p.put("repo","attacker.com/../../../admin");
        assertNull(snapshot(input).ports().getFirst().repo());
        p.put("status","retired");
        assertThrows(IllegalArgumentException.class,()->snapshot(input));
        p.put("status","testing");
        var mode=(ObjectNode)p.at("/modes/on");
        mode.put("testers",24);
        assertThrows(IllegalArgumentException.class,()->snapshot(input));
        mode.put("testers",25);
        ((ObjectNode)mode.get("gta")).remove("fps");
        assertThrows(IllegalArgumentException.class,()->snapshot(input));
        assertThrows(IllegalArgumentException.class,()->hardware(input));
    }

    @Test void keepsOnlyWorldSamplesAndDistinguishesMissingLows() throws Exception {
        var payload = json.readTree("""
            {"at":1797574988495, "days":30, "gpus":["RX 6800"], "cpus":["Ryzen"],
             "builds":[{"id":"port","modes":{"on":[[0,0,16,1,3,60,30,0],
               [0,0,16,1,4,25,null,0],[0,0,32,1,5,30,22,0],[-1,0,16,1,4,2,1,0]]}}]}
            """);
        var rows=hardware(payload).rows();
        assertEquals(2,rows.size());
        assertNull(rows.getFirst().low());
        assertEquals(22,rows.getLast().low());
    }

    @Test void earlierOrDuplicateSnapshotCannotReplaceLatest() {
        Snapshot first=store.latest();
        store.save(first);
        store.save(new Snapshot(first.at()-2000,0,0,List.of()));
        assertEquals(first,store.latest());
        assertFalse(collector.start());
    }

    @Test void tagFallbackAndBlockedRepo() throws Exception {
        var client = new Collector(store,json,false,"") {
            @Override JsonNode fetch(String url) throws java.io.IOException {
                if(url.contains("blocked")) throw new Status(451);
                if(url.endsWith("/latest")) throw new Status(404);
                return json.readTree("[{\"name\":\"v2\"}]");
            }
        };
        assertEquals("tag",client.version("test/repo",50).kind());
        assertEquals("blocked",client.version("test/blocked",50).kind());
        assertThrows(IllegalArgumentException.class,()->client.version("test/..",50));
    }
}
