package app.gtaportinfo;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import static app.gtaportinfo.Lab.*;
import static app.gtaportinfo.I18n.*;

final class DesktopModel {
    private static final Locale RU = Locale.forLanguageTag("ru-RU");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy  HH:mm", RU);
    static final String ALL = "Все GPU";
    static final String ANY_CPU = "Любой процессор", ANY_RAM = "Любой объём";
    static final String[] SORTS = {"Рейтинг","FPS","Графика","Запуск","Вылеты / ч","Тестеры","VRAM"};
    static final Map<String,String> FEATURES = Map.ofEntries(
        Map.entry("lighting","Освещение"),Map.entry("shadows","Тени"),Map.entry("textures","Текстуры"),
        Map.entry("characters","Персонажи"),Map.entry("vegetation","Растительность"),Map.entry("water","Вода"),
        Map.entry("sky","Небо"),Map.entry("reflections","Отражения"),Map.entry("raytracing","Трассировка лучей"),
        Map.entry("vehicles","Транспорт"),Map.entry("hud","Интерфейс"));
    static String[] sorts(){return english?new String[]{"Score","FPS","Graphics","Launch","Crashes / h","Testers","VRAM"}:SORTS;}
    static String feature(String key){
        if(!english)return FEATURES.getOrDefault(key,key);
        return switch(key){case "raytracing"->"Ray tracing";case "hud"->"HUD";default->Character.toUpperCase(key.charAt(0))+key.substring(1);};
    }
    static String optionLabel(String s){
        if(!english)return s;
        if(ANY_CPU.equals(s))return "Any CPU";
        if(ANY_RAM.equals(s))return "Any capacity";
        return s.replace(" ГБ"," GB");
    }
    record Data(Snapshot lab, Hardware samples, Map<String,Version> versions,
                Map<String,List<Point>> history, Collector.State state) {
        static Data load(Store store, Collector collector, ObjectMapper mapper) throws IOException {
            return new Data(store.latest(), mapper.readValue(store.samples(), Hardware.class),
                    store.versions(),store.history(),collector.state());
        }
        Version version(Port p) { return p.repo() == null ? null : versions.get(p.repo()); }
    }

    record Result(Port port, int count, double fps, Double low, int lows) {}
    final LinkedHashSet<String> picked = new LinkedHashSet<>();
    final LinkedHashSet<String> follows = new LinkedHashSet<>();
    final LinkedHashSet<String> tracked = new LinkedHashSet<>();
    final List<String> news = new ArrayList<>();
    final Properties prefs = new Properties();
    private final Path file;
    Data data;
    String query="", vendor=ALL;
    int sort, minFps, vram;
    boolean descending=true, all, unread;
    String gpu, cpu, ram;

    DesktopModel(Path dir, Data d) throws IOException {
        file=dir.resolve("settings.properties");
        if(Files.isRegularFile(file)) try(InputStream in=Files.newInputStream(file)){prefs.load(in);}
        I18n.use(option("english",false));
        DesktopStyle.glass=number("glass",55,0,100);
        for(String key:prefs.getProperty("tracked","").split(","))if(Forge.of(key)!=null)tracked.add(key);
        gpu=prefs.getProperty("gpu","");
        cpu=prefs.getProperty("cpu",ANY_CPU);
        ram=prefs.getProperty("ram",ANY_RAM);
        for(String id:prefs.getProperty("follows","").split(",")) if(Lab.ID.matcher(id).matches()) follows.add(id);
        for(String id:prefs.getProperty("compare","").split(",")) if(!id.isBlank() && picked.size()<4) picked.add(id);
        for(int i=0;i<40;i++) if(prefs.containsKey("alert."+i)) news.add(prefs.getProperty("alert."+i));
        unread=Boolean.parseBoolean(prefs.getProperty("unread","false"));
        accept(d);
    }

    void accept(Data next) {
        data=next;
        picked.removeIf(id->data.lab.ports().stream().noneMatch(p->p.id().equals(id)));
        for(Port p:data.lab.ports()){
            if(follows.contains(p.id()))prefs.setProperty("follow.name."+p.id(),p.name());
            var v=data.version(p);
            if(v==null || v.version()==null) continue;
            String last=prefs.getProperty("repo."+v.repo());
            if(last!=null && !last.equals(v.version())){
                news.addFirst(time(v.checked()*1000)+"     "+p.name()+"     "+last+"  →  "+v.version());
                unread=true;
            }
            prefs.setProperty("repo."+v.repo(),v.version());
        }
        for(String key:tracked){
            Version item=data.versions.get(key);
            if(item==null || item.version()==null)continue;
            String id="watch."+key;
            String prev=prefs.getProperty(id);
            if(prev!=null&&!prev.equals(item.version())){
                news.addFirst(time(item.checked()*1000)+"     "+Forge.name(key)+"     "+prev+"  →  "+item.version());
                unread=true;
            }
            prefs.setProperty(id,item.version());
        }
        while(news.size()>40) news.removeLast();
        if(!gpus().contains(gpu)) gpu="";
        if(!cpus().contains(cpu)) cpu=ANY_CPU;
        if(!rams().contains(ram)) ram=ANY_RAM;
        save();
    }
    boolean option(String key,boolean fallback){return Boolean.parseBoolean(prefs.getProperty(key,String.valueOf(fallback)));}
    int number(String key,int fallback,int min,int max){
        try{return Math.clamp(Integer.parseInt(prefs.getProperty(key)),min,max);}
        catch(NumberFormatException ex){return fallback;}
    }
    void setting(String key,Object value){prefs.setProperty(key,String.valueOf(value));save();}
    boolean enabled(Forge f){return option("source."+f.name(),true);}
    void track(String key){
        if(Forge.of(key)==null)throw new IllegalArgumentException();
        if(!tracked.remove(key)){tracked.add(key);accept(data);}
        else{prefs.remove("watch."+key);save();}
    }
    int followCount(){return follows.size()+tracked.size();}
    void save() {
        prefs.setProperty("tracked",String.join(",",tracked));
        prefs.setProperty("gpu",gpu);
        prefs.setProperty("cpu",cpu);
        prefs.setProperty("ram",ram);
        prefs.setProperty("compare",String.join(",",picked));
        prefs.setProperty("follows",String.join(",",follows));
        prefs.setProperty("unread",Boolean.toString(unread));
        for(int i=0;i<news.size();i++)prefs.setProperty("alert."+i,news.get(i));
        try {
            Path temp=file.resolveSibling("settings.tmp");
            try(var out=Files.newOutputStream(temp)){prefs.store(out,"GTAPortInfo");}
            Files.move(temp,file,StandardCopyOption.REPLACE_EXISTING);
        } catch(IOException ex) {System.err.println(ex.getMessage());}
    }
    List<Port> ranking(){
        Function<Port,Double> field=switch(sort){
            case 1->this::fps; case 2->Port::graphics; case 3->Port::works;
            case 4->Port::crashes; case 5->p->(double)p.testers(); case 6->Port::vram;
            default->Port::score;
        };
        Comparator<Double> numbers=descending?Comparator.reverseOrder():Comparator.naturalOrder();
        return data.lab.ports().stream()
              .filter(p->p.name().toLowerCase(Locale.ROOT).contains(query.strip().toLowerCase(Locale.ROOT)))
              .filter(p->fps(p)!=null && fps(p)>=minFps && (vram==0 || p.vram()<=vram))
              .sorted(Comparator.comparing(field,Comparator.nullsLast(numbers))).toList();
    }
    void subscribe(String id) {
        if(!follows.remove(id)){
            follows.add(id);
            data.lab.ports().stream().filter(p->p.id().equals(id)).findFirst()
                    .ifPresent(p->prefs.setProperty("follow.name."+id,p.name()));
        }else prefs.remove("follow.name."+id);
        save();
    }
    List<Port> subscriptions(){
        return data.lab.ports().stream().filter(p->follows.contains(p.id())).toList();
    }
    String released(Port p){
        Version v=data.version(p);
        if(v==null||v.published()==null)return "—";
        return Instant.ofEpochSecond(v.published()).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("dd.MM.yyyy"));
    }
    Double fps(Port p) {
        if(ALL.equals(vendor))return p.fps();
        return split(p.vendors(),vendor);
    }
    static Double split(Map<String,Split> m,String key){return m.containsKey(key)?m.get(key).fps():null;}
    List<Port> compare(){
        return picked.stream().flatMap(id->data.lab.ports().stream().filter(p->p.id().equals(id))).toList();
    }
    boolean toggle(Port p){
        if(!picked.remove(p.id())){
            if(picked.size()>=4)return false;
            picked.add(p.id());
        }
        save();
        return true;
    }
    void reset(){query="";vendor=ALL;sort=minFps=vram=0;descending=true;all=false;}
    List<Sample> samples(){
        Set<String> ids=data.lab.ports().stream().map(Port::id).collect(Collectors.toSet());
        return data.samples.rows().stream().filter(s->ids.contains(s.id())).toList();
    }
    List<String> gpus(){return samples().stream().map(Sample::gpu).distinct().sorted().toList();}
    List<String> cpus(){return samples().stream().filter(s->gpu.equals(s.gpu())&&!s.cpu().isBlank())
            .map(Sample::cpu).distinct().sorted().toList();}
    boolean matches(Sample s){return s.gpu().equals(gpu)&&(ANY_CPU.equals(cpu)||cpu.equals(s.cpu()));}
    List<String> rams(){return samples().stream().filter(this::matches).map(Sample::ram).filter(x->x>0)
            .distinct().sorted().map(x->x+" ГБ").toList();}
    List<Result> results(){
        var groups=samples().stream().filter(this::matches)
                .filter(s->ANY_RAM.equals(ram)||ram.equals(s.ram()+" ГБ")).collect(Collectors.groupingBy(Sample::id));
        var rows=new ArrayList<Result>();
        for(Port port:data.lab.ports()){
            List<Sample> m=groups.get(port.id());
            if(m==null)continue;
            var lows=m.stream().map(Sample::low).filter(Objects::nonNull).sorted().toList();
            rows.add(new Result(port,m.size(),median(m.stream().map(Sample::fps).sorted().toList()),
                    lows.isEmpty()?null:median(lows),lows.size()));
        }
        rows.sort(Comparator.comparingDouble(Result::fps).reversed());
        return rows;
    }
    static double median(List<Double> sorted){
        int n=sorted.size();
        return (sorted.get((n-1)/2)+sorted.get(n/2))/2;
    }
    static String time(long ms){return TIME.format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()));}
    static String num(Double n){return n==null?"—":String.format(english?Locale.US:RU,"%.1f",n);}
    static String percent(Double n){return n==null?"—":Math.round(n*100)+"%";}
    static String mem(double n,boolean min){return (min?"≥ ":"")+(n==(int)n?String.valueOf((int)n):num(n))+unit();}
    static String crashes(Port p){return p.crashes()==null?"—":String.format(english?Locale.US:RU,"%.2f",p.crashes());}
    String label(Port p){
        var v=data.version(p);
        if(v==null)return tr("Версия неизвестна","No version");
        if("blocked".equals(v.kind()))return tr("Доступ закрыт","Blocked");
        if(v.version()==null)return tr("Версия неизвестна","No version");
        return switch(v.kind()){case "tag"->tr("Тег ","Tag ")+v.version();case "preview"->"β "+v.version();case "commit"->"#"+v.version();default->v.version();};
    }
}
