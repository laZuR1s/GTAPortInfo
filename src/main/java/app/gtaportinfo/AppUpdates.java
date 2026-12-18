package app.gtaportinfo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.security.*;
import java.time.Duration;
import java.util.*;
import java.util.jar.JarFile;
import java.util.regex.Pattern;
import static java.nio.file.StandardCopyOption.*;

// Only this application's stable releases may supply executable updates.
final class AppUpdates {
    static final String CURRENT=Objects.requireNonNullElse(DesktopApp.class.getPackage().getImplementationVersion(),"1.0.1");
    private static final URI LATEST=URI.create("https://api.github.com/repos/laZuR1s/GTAPortInfo/releases/latest");
    private static final URI DOWNLOADS=URI.create("https://github.com/laZuR1s/GTAPortInfo/releases/download/");
    private static final Pattern VERSION=Pattern.compile("(0|[1-9][0-9]{0,7})(\\.(0|[1-9][0-9]{0,7})){2}");
    private static final long MAX_SIZE=100L*1024*1024;
    private static final ObjectMapper JSON=new ObjectMapper();
    static final class RateLimited extends IOException {}
    static final class InvalidPackage extends IOException {}

    record Release(String version,long id,long size,String sha256) {
        Release {
            if(!VERSION.matcher(version).matches() || id<=0 || size<=0 || size>MAX_SIZE ||
                    !sha256.matches("[0-9a-f]{64}"))throw new IllegalArgumentException();
        }
        String filename(){return "gtaportinfo-"+version+".jar";}
        URI downloadUri(){return DOWNLOADS.resolve("v"+version+"/"+filename());}
    }
    static boolean newer(String next,String installed){
        if(!VERSION.matcher(next).matches() || !VERSION.matcher(installed).matches())return false;
        String[] a=next.split("\\."),b=installed.split("\\.");
        for(int i=0;i<3;i++){
            int diff=Integer.parseInt(a[i])-Integer.parseInt(b[i]);
            if(diff!=0)return diff>0;
        }
        return false;
    }
    static Release parse(JsonNode release,String installed) throws IOException {
        String tag=release.path("tag_name").asText("");
        if(release.path("draft").asBoolean() || release.path("prerelease").asBoolean() ||
                !tag.startsWith("v") || !VERSION.matcher(tag.substring(1)).matches())throw new InvalidPackage();
        String version=tag.substring(1);
        if(!newer(version,installed))return null;
        for(JsonNode asset:release.path("assets")){
            String digest=asset.path("digest").asText("");
            if(!asset.path("name").asText().equals("gtaportinfo-"+version+".jar") ||
                    !digest.startsWith("sha256:") || !"uploaded".equals(asset.path("state").asText()))continue;
            try {
                return new Release(version,asset.path("id").asLong(),asset.path("size").asLong(),digest.substring(7));
            } catch(IllegalArgumentException invalid){throw new InvalidPackage();}
        }
        throw new InvalidPackage();
    }
    private static HttpClient client(){
        return HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NEVER).build();
    }
    static HttpRequest request(URI uri,boolean binary){
        return HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(binary?180:25))
                .header("User-Agent","GTAPortInfo/"+CURRENT)
                .header("Accept",binary?"application/octet-stream":"application/vnd.github+json")
                .GET().build();
    }
    private static void checkStatus(HttpResponse<?> response)throws IOException {
        int code=response.statusCode();
        if(code==429 || (code==403 && response.headers().firstValue("X-RateLimit-Remaining").orElse("").equals("0")))
            throw new RateLimited();
        if(code!=200)throw new IOException("HTTP "+code);
    }
    static Release latest(String installed)throws IOException,InterruptedException {
        try(var client=client()){
            var response=client.send(request(LATEST,false),HttpResponse.BodyHandlers.ofByteArray());
            checkStatus(response);
            return parse(JSON.readTree(response.body()),installed);
        }
    }
    static boolean trusted(URI uri){
        return "https".equals(uri.getScheme()) && uri.getUserInfo()==null && uri.getPort()==-1 &&
                uri.getHost()!=null && Set.of("release-assets.githubusercontent.com","objects.githubusercontent.com",
                "github-production-release-asset-2e65be.s3.amazonaws.com").contains(uri.getHost());
    }
    static void download(Path dir,Release release)throws IOException,InterruptedException {
        if(!newer(release.version(),CURRENT))throw new InvalidPackage();
        Files.createDirectories(dir);
        Path part=Files.createTempFile(dir,"download-",".part");
        try(var client=client()){
            var request=request(release.downloadUri(),true);
            HttpResponse.BodyHandler<Path> save=info->{
                if(info.statusCode()!=200 || info.headers().firstValueAsLong("Content-Length").orElse(-1)!=release.size())
                    return HttpResponse.BodySubscribers.replacing(null);
                return HttpResponse.BodyHandlers.ofFile(part).apply(info);
            };
            var response=client.send(request,save);
            if(response.statusCode()==302 || response.statusCode()==307){
                URI location=URI.create(response.headers().firstValue("Location").orElseThrow(InvalidPackage::new));
                if(!trusted(location))throw new InvalidPackage();
                response=client.send(request(location,true),save);
            }
            checkStatus(response);
            stage(dir,part,release);
        }finally{Files.deleteIfExists(part);}
    }
    static void verify(Path file,Release release)throws IOException {
        if(Files.size(file)!=release.size())throw new InvalidPackage();
        MessageDigest sha;
        try {sha=MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException ex){throw new AssertionError(ex);}
        try(var in=new DigestInputStream(Files.newInputStream(file),sha)){in.transferTo(OutputStream.nullOutputStream());}
        if(!HexFormat.of().formatHex(sha.digest()).equals(release.sha256()))throw new InvalidPackage();
        try(var jar=new JarFile(file.toFile())){
            var manifest=jar.getManifest();
            if(manifest==null)throw new InvalidPackage();
            var attrs=manifest.getMainAttributes();
            if(!release.version().equals(attrs.getValue("Implementation-Version")) ||
                    !"org.springframework.boot.loader.launch.JarLauncher".equals(attrs.getValue("Main-Class")) ||
                    !DesktopApp.class.getName().equals(attrs.getValue("Start-Class")) ||
                    jar.getEntry("BOOT-INF/classes/app/gtaportinfo/DesktopApp.class")==null)throw new InvalidPackage();
        }
    }
    static void stage(Path dir,Path part,Release release)throws IOException {
        verify(part,release);
        Files.move(part,dir.resolve(release.filename()),ATOMIC_MOVE,REPLACE_EXISTING);
        Path marker=Files.createTempFile(dir,"pending-",".tmp");
        try {
            JSON.writeValue(marker.toFile(),release);
            Files.move(marker,dir.resolve("pending.json"),ATOMIC_MOVE,REPLACE_EXISTING);
        }finally{Files.deleteIfExists(marker);}
    }
    static Release read(Path dir,String marker,String installed)throws IOException {
        var path=dir.resolve(marker);
        if(!Files.isRegularFile(path))return null;
        var release=JSON.readValue(path.toFile(),Release.class);
        if(!newer(release.version(),installed))return null;
        verify(dir.resolve(release.filename()),release);
        return release;
    }
}
