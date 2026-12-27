package app.gtaportinfo;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;
import static app.gtaportinfo.Lab.*;

@SpringBootTest(classes=DesktopApp.class, properties={"app.online=false","spring.datasource.url=jdbc:h2:mem:test;MODE=PostgreSQL",
        "spring.datasource.username=sa","spring.datasource.password="})
class AppTest {

    @Autowired ObjectMapper json;
    @Autowired Store store;
    @Autowired Collector collector;

    @Test void bootstrapAndReadLocalData() throws Exception {
        var data = DesktopModel.Data.load(store,collector,json);
        assertEquals(9, data.lab().ports().size());
        assertEquals("PengVIn", data.lab().ports().getFirst().name());
        assertEquals(36.3, data.lab().ports().getFirst().fps());
        assertEquals(2, data.history().get("victory-bogdy").size());
        assertFalse(data.state().online());
        assertFalse(data.samples().rows().getFirst().gpu().isBlank());
    }
    @Test void labProvidesTheRepositoryAndMeasurements() throws Exception {
        var data = DesktopModel.Data.load(store,collector,json);
        var port = data.lab().ports().stream().filter(p -> p.id().equals("vodka-continued")).findFirst().orElseThrow();
        assertEquals("codefloe.com/ClemEsBot1/vodka-continued", port.repo());
        assertEquals(31.3, port.fps());
        assertTrue(data.samples().rows().stream().anyMatch(s -> s.id().equals(port.id())));
        assertNotNull(data.version(port).published());
        var input = json.readTree(getClass().getResourceAsStream("/seeds/lab.json"));
        ((ObjectNode)input.at("/builds/vodka-continued")).remove("repo");
        assertNull(snapshot(input).ports().stream().filter(p -> p.id().equals(port.id())).findFirst().orElseThrow().repo());
    }
    @Test void rejectsEmptyAndIncompleteData() throws Exception {
        ObjectNode input=(ObjectNode)json.readTree(getClass().getResourceAsStream("/seeds/lab.json"));
        ObjectNode builds=(ObjectNode)input.get("builds");
        builds.retain("pengvin");
        var p=(ObjectNode)builds.get("pengvin");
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
