package app.gtaportinfo;

import java.net.*;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.time.*;
import java.util.*;
import java.util.regex.Pattern;
import com.fasterxml.jackson.databind.JsonNode;
import static app.gtaportinfo.Lab.*;

enum Forge {
    HUB("GTA Hub","git.gtahub.st"), GITHUB("GitHub","github.com"), GITLAB("GitLab","gitlab.com"),
    CODEBERG("Codeberg","codeberg.org"), CODEFLOE("CodeFloe","codefloe.com");

    static final String VODKA="git.gtahub.st/ClemEsBot1/vodka-continued";
    static final Map<String,String> ALTERNATIVES=Map.of(
            "darner","TrustNo1/Darner","victory-bogdy","ByBogdy/victory-bogdy","vodka-rdna","VGLALALA/vodka-rdna",
            "coroq","InternalEXE/coroq","larpcity","gamingwithhomie69/larpcity","vodka","github/skuza-oss--vodka",
            "larp-more-better","larp-more-better/larp-more-better","larp-amd","iceboerg00/larp-amd");
    private static final Pattern PATH=Pattern.compile("[a-zA-Z0-9_][a-zA-Z0-9_.-]{0,75}/[a-zA-Z0-9_][a-zA-Z0-9_.-]{0,99}");
    final String label,host;
    Forge(String label,String host){this.label=label;this.host=host;}
    String key(String path){return this==GITHUB?path:host+"/"+path;}
    static Forge of(String key){
        if(key==null)return null;
        if(validRepo(key))return GITHUB;
        for(var f:values())if(key.startsWith(f.host+"/") && key.length()<=160 &&
                PATH.matcher(key.substring(f.host.length()+1)).matches())return f;
        return null;
    }
    static String parse(String input){
        if(input==null)return null;
        if(input.strip().startsWith("https://")&&Arrays.stream(values()).noneMatch(f->input.strip().startsWith("https://"+f.host+"/")))return null;
        String key=input.strip().replaceFirst("^https://","").replaceFirst("/+$","").replaceFirst("\\.git$","");
        if(key.startsWith("github.com/"))key=key.substring("github.com/".length());
        return of(key)!=null?key:null;
    }
    static String path(String key){return of(key)==GITHUB?key:key.substring(key.indexOf('/')+1);}
    static String url(String key){
        var f=Objects.requireNonNull(of(key));
        return "https://"+f.host+"/"+path(key);
    }
    static String name(String key){
        return VODKA.equalsIgnoreCase(key)?"Vodka Continued":key.substring(key.lastIndexOf('/')+1);
    }
    static String portRepo(String id,String key){
        String parsed=parse(key);
        if(parsed==null && (key==null || key.isBlank() || key.startsWith("rad:")) && ALTERNATIVES.containsKey(id))return HUB.key(ALTERNATIVES.get(id));
        return parsed;
    }
    static String enc(String text){return URLEncoder.encode(text,StandardCharsets.UTF_8).replace("+","%20");}
    static boolean canOpen(URI uri){
        return "https".equals(uri.getScheme()) && uri.getPort()==-1 && uri.getUserInfo()==null &&
                ("portwatch-vi.xyz".equals(uri.getHost())||Arrays.stream(values()).anyMatch(f->f.host.equals(uri.getHost())));
    }
    String api(String path){
        return switch(this){
            case GITHUB->"https://api.github.com/repos/"+path;
            case GITLAB->"https://gitlab.com/api/v4/projects/"+enc(path);
            default->"https://"+host+"/api/v1/repos/"+path;
        };
    }
    String searchUrl(String query){
        String q=enc(query);
        return switch(this){
            case GITHUB->"https://api.github.com/search/repositories?per_page=10&q="+q;
            case GITLAB->"https://gitlab.com/api/v4/projects?simple=true&per_page=10&search="+q;
            default->"https://"+host+"/api/v1/repos/search?sort=stars&order=desc&limit=12&q="+q;
        };
    }
    List<String> matches(JsonNode result){
        JsonNode items=switch(this){case GITHUB->result.path("items");case GITLAB->result;default->result.path("data");};
        List<String> list=new ArrayList<>();
        for(var node:items){
            String path=node.path(this==GITLAB?"path_with_namespace":"full_name").asText("");
            if(PATH.matcher(path).matches() && of(key(path))==this)list.add(key(path));
            if(list.size()>=12)break;
        }
        return list;
    }
    static Long timestamp(String value){
        try{
            long n=Instant.parse(value).getEpochSecond();
            return n>0 && n<Instant.now().getEpochSecond()+86400?n:null;
        }catch(DateTimeException e){return null;}
    }
    static String releaseLink(String key,String tag){
        return url(key)+(of(key)==GITLAB?"/-/releases/":"/releases/tag/")+enc(tag);
    }
    static String commitLink(String key,String sha){
        return url(key)+(of(key)==GITLAB?"/-/commit/":"/commit/")+sha;
    }
    static List<Change> changes(JsonNode rows,boolean gitlab){
        List<Change> log=new ArrayList<>();
        for(var row:rows){
            String tag=row.path("tag_name").asText("").strip();
            if(row.path("draft").asBoolean()||row.path("upcoming_release").asBoolean()||tag.isBlank()||tag.length()>255)continue;
            Long date=timestamp(row.path(gitlab?"released_at":"published_at").asText(""));
            String text=row.path(gitlab?"description":"body").asText("").strip();
            if(text.length()>6000)text=text.substring(0,6000)+"…";
            log.add(new Change(tag,date,row.path("prerelease").asBoolean(),text));
            if(log.size()>=10)break;
        }
        return log;
    }
    @FunctionalInterface interface Fetch{JsonNode get(String url)throws IOException,InterruptedException;}
    private static JsonNode maybe(Fetch fetch,String url)throws IOException,InterruptedException{
        try{return fetch.get(url);}catch(Collector.Status ex){if(ex.code==404)return null;throw ex;}
    }
    static Version inspect(String key,long now,Fetch fetch)throws IOException,InterruptedException{
        Forge f=of(key);
        if(f==null)throw new IllegalArgumentException();
        String base=f.api(path(key));
        boolean gitlab=f==GITLAB;
        String limit=f==GITHUB||gitlab?"?per_page=":"?limit=";
        String suffix=gitlab?"/repository":"";
        try{
            var releases=maybe(fetch,base+"/releases"+limit+10);
            var notes=releases==null?List.<Change>of():changes(releases,gitlab);
            var stable=notes.stream().filter(c->!c.preview()).findFirst().orElse(null);
            String label=null,link=null,kind="missing",sha=null;
            Long date=null,committed=null;
            if(stable!=null){
                label=stable.tag();kind="release";date=stable.at();link=releaseLink(key,label);
            }else if(!notes.isEmpty()){
                var preview=notes.getFirst();
                label=preview.tag();kind="preview";date=preview.at();link=releaseLink(key,label);
            }else if(releases!=null||f!=GITHUB){
                var tags=maybe(fetch,base+suffix+"/tags"+limit+1);
                String tag=tags==null?"":tags.path(0).path("name").asText("");
                if(!tag.isBlank()&&tag.length()<=255){
                    label=tag;kind="tag";link=url(key)+(gitlab?"/-/tags/":f==GITHUB?"/tree/":"/src/tag/")+enc(tag);
                }
            }
            if(releases!=null||f!=GITHUB)try{
                var commits=maybe(fetch,base+suffix+"/commits"+limit+1);
                if(commits!=null){
                    var c=commits.path(0);
                    String hash=c.path(gitlab?"id":"sha").asText("");
                    if(hash.matches("[a-fA-F0-9]{7,64}")){
                        sha=hash;
                        committed=timestamp((gitlab?c.path("committed_date"):c.at("/commit/committer/date")).asText(""));
                        if(label==null){label=sha.substring(0,7);kind="commit";link=commitLink(key,sha);}
                    }
                }
            }catch(IOException e){if(label==null)throw e;}
            return new Version(key,label,kind,link,now,date,sha,committed,notes);
        }catch(Collector.Status e){
            if(e.code==451)return new Version(key,null,"blocked",null,now);
            throw e;
        }
    }
}
