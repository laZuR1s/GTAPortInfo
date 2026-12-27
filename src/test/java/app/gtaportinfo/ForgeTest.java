package app.gtaportinfo;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ForgeTest {
    private final ObjectMapper json=new ObjectMapper();

    @Test void separatesReleasesFromCommitAndPreview()throws Exception{
        var build=Forge.inspect("git.gtahub.st/team/project",123,url->{
            assertTrue(url.startsWith("https://git.gtahub.st/api/v1/repos/team/project/"));
            if(url.contains("/commits"))return json.readTree("""
                [{"sha":"0123456789abcdef","commit":{"committer":{"date":"2026-01-04T12:00:00Z"}}}]
                """);
            return json.readTree("""
                [{"tag_name":"private","draft":true},
                {"tag_name":"test","prerelease":true,"published_at":"2026-01-03T12:00:00Z"},
                {"tag_name":"stable","published_at":"2026-01-02T12:00:00Z","body":"Notes"}]
                """);
        });
        assertEquals("stable",build.version());
        assertEquals(2,build.changes().size());
        assertTrue(build.changes().getFirst().preview());
        assertEquals("Notes",build.changes().getLast().text());
        assertTrue(build.commitAt()>build.published());
        assertEquals("0123456789abcdef",build.sha());
    }
    @Test void approvedHostsOnly(){
        assertEquals("git.gtahub.st/team/project",Forge.parse("https://git.gtahub.st/team/project.git"));
        assertEquals("owner/project",Forge.parse("https://github.com/owner/project/"));
        assertNull(Forge.parse("https://git.gtahub.st.example.org/team/test"));
        assertNull(Forge.parse("https://git.gtahub.st/user/../secrets"));
        assertFalse(Forge.canOpen(URI.create("https://git.gtahub.st@other.test/x/y")));
        assertFalse(Forge.canOpen(URI.create("http://git.gtahub.st/x/y")));
        assertThrows(IllegalArgumentException.class,()->Forge.inspect("invalid",1,u->fail()));
    }
    @Test void gitlabAndSearch()throws Exception{
        assertEquals(List.of("codeberg.org/test/port"),Forge.CODEBERG.matches(json.readTree("""
            {"data":[{"full_name":"test/port"},{"full_name":"../../no"}]}
            """)));
        var build=Forge.inspect("gitlab.com/dev/project",123,u->{
            assertTrue(u.contains("projects/dev%2Fproject"));
            if(u.contains("/commits"))return json.readTree("""
                [{"id":"1234567890","committed_date":"2026-01-03T12:00:00Z"}]
                """);
            return json.readTree("""
                [{"tag_name":"v1","released_at":"2026-01-02T12:00:00Z","description":"New build"}]
                """);
        });
        assertEquals("New build",build.changes().getFirst().text());
        assertEquals("https://gitlab.com/dev/project/-/releases/v1",build.link());
        assertNotNull(build.commitAt());
    }
    @Test void hardwareModelsDoNotSilentlyChange(){
        var gpus=List.of("RTX 4070 Ti","RTX 4070","RX 7900 XT");
        assertEquals("RTX 4070",PcDetector.match("NVIDIA GeForce RTX 4070",gpus).orElseThrow());
        assertTrue(PcDetector.match("NVIDIA GeForce RTX 4070 Laptop GPU",gpus).isEmpty());
        assertTrue(PcDetector.match("NVIDIA GeForce RTX 4070 SUPER",gpus).isEmpty());
        assertEquals("RX 7900 XT",PcDetector.match("AMD Radeon RX 7900 XT",gpus).orElseThrow());
        assertEquals("Ryzen 7 7700X",PcDetector.match("AMD Ryzen 7 7700X 8-Core Processor",List.of("Ryzen 7 7700X")).orElseThrow());
    }
}
