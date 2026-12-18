package app.gtaportinfo;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.jar.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static app.gtaportinfo.AppUpdates.*;

class AppUpdatesTest {
    @TempDir Path dir;

    @Test void numericVersions(){
        assertTrue(newer("1.0.10","1.0.9"));
        assertFalse(newer("1.0.1","1.0.1"));
        assertFalse(newer("0.99.99","1.0.0"));
        assertFalse(newer("2.0.0-rc","1.0.1"));
        assertFalse(newer("../2.0.0","1.0.1"));
    }
    @Test void publicRequestsNeedNoCredentials()throws Exception {
        var build=new Release("1.2.3",17,800,"a".repeat(64));
        assertEquals(URI.create("https://github.com/laZuR1s/GTAPortInfo/releases/download/v1.2.3/gtaportinfo-1.2.3.jar"),
                build.downloadUri());
        for(boolean binary:new boolean[]{false,true}){
            var r=request(binary?build.downloadUri():URI.create("https://api.github.com/"),binary);
            assertTrue(r.headers().firstValue("Authorization").isEmpty());
            assertTrue(r.headers().firstValue("Cookie").isEmpty());
        }
        assertThrows(IllegalArgumentException.class,()->new Release("../1.2.3",17,800,"a".repeat(64)));
    }
    @Test void onlyVerifiedGithubAssets()throws Exception {
        var json=new ObjectMapper().createObjectNode().put("tag_name","v1.0.10");
        var asset=json.putArray("assets").addObject().put("name","gtaportinfo-1.0.10.jar")
                .put("id",123L).put("size",999).put("state","uploaded").put("digest","sha256:"+"a".repeat(64));
        assertEquals(123L,parse(json,"1.0.9").id());
        assertNull(parse(json,"1.0.10"));
        assertThrows(InvalidPackage.class,()->parse(json.put("prerelease",true),"1.0.1"));
        json.put("prerelease",false);
        asset.put("name","setup.exe");
        assertThrows(InvalidPackage.class,()->parse(json,"1.0.1"));
        asset.put("name","gtaportinfo-1.0.10.jar").put("digest","sha256:bad");
        assertThrows(InvalidPackage.class,()->parse(json,"1.0.1"));
        assertTrue(trusted(URI.create("https://release-assets.githubusercontent.com/asset")));
        assertFalse(trusted(URI.create("https://release-assets.githubusercontent.com.example.com/asset")));
        assertFalse(trusted(URI.create("http://release-assets.githubusercontent.com/asset")));
    }
    @Test void stageOnlyIntactVersionedApp()throws Exception {
        var file=dir.resolve("package.part");
        var manifest=new Manifest();
        var attrs=manifest.getMainAttributes();
        attrs.putValue("Manifest-Version","1.0");
        attrs.putValue("Implementation-Version","1.1.0");
        attrs.putValue("Start-Class","app.gtaportinfo.DesktopApp");
        attrs.putValue("Main-Class","org.springframework.boot.loader.launch.JarLauncher");
        try(var jar=new JarOutputStream(Files.newOutputStream(file),manifest)){
            jar.putNextEntry(new JarEntry("BOOT-INF/classes/app/gtaportinfo/DesktopApp.class"));
            jar.closeEntry();
        }
        String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
        long size=Files.size(file);
        assertThrows(InvalidPackage.class,()->stage(dir,file,new Release("1.1.1",1,size,hash)));
        assertThrows(InvalidPackage.class,()->stage(dir,file,new Release("1.1.0",1,size,"0".repeat(64))));
        assertFalse(Files.exists(dir.resolve("pending.json")));
        var build=new Release("1.1.0",1,size,hash);
        stage(dir,file,build);
        assertEquals(build,read(dir,"pending.json","1.0.1"));
        assertNull(read(dir,"pending.json","1.1.0"));
        Files.writeString(dir.resolve(build.filename()),"changed");
        assertThrows(InvalidPackage.class,()->read(dir,"pending.json","1.0.1"));
    }
}
