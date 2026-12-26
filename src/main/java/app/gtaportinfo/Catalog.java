package app.gtaportinfo;

import java.awt.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import static app.gtaportinfo.DesktopModel.*;
import static app.gtaportinfo.DesktopStyle.*;
import static app.gtaportinfo.Lab.*;
import static app.gtaportinfo.I18n.tr;
import app.gtaportinfo.DesktopStyle.Stack;

final class Catalog {
    final DesktopPanel view;
    final DesktopModel m;
    final LinkedHashSet<String> remote=new LinkedHashSet<>();
    String query="";
    int generation,pending,failed;
    int start;
    JTextField input;
    Forge source;

    Catalog(DesktopPanel view){this.view=view;m=view.m;}
    void page(){
        var page=view.page;
        page.block(title(tr("Глобальный поиск","Global search")),40);
        page.block(small(tr("Введите название, владельца, тег или ссылку на репозиторий. Для поиска в сети нажмите Enter.",
            "Search by project, owner, tag or repository URL. Press Enter to search online.")),34);
        input=new JTextField(query);
        input.putClientProperty("JTextField.placeholderText",tr("Например, Vodka Continued","Try Vodka Continued"));
        input.putClientProperty("JTextField.showClearButton",true);
        input.addActionListener(e->search());
        input.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){
            void changed(){
                if(view.tab!=6)return;
                query=input.getText();generation++;pending=failed=0;remote.clear();render();
            }
            public void insertUpdate(javax.swing.event.DocumentEvent e){changed();}
            public void removeUpdate(javax.swing.event.DocumentEvent e){changed();}
            public void changedUpdate(javax.swing.event.DocumentEvent e){changed();}
        });
        var bar=panel(new BorderLayout(9,0));
        bar.add(input);bar.add(primary(tr("Найти","Search"),this::search),BorderLayout.EAST);
        page.block(bar,42);page.gap(12);
        var filters=row(selected(tr("Все источники","All sources"),source==null,()->filter(null)),space(5));
        for(var f:Forge.values())if(m.enabled(f)){
            filters.add(selected(f.label,f==source,()->filter(f)));filters.add(space(5));
        }
        filters.add(glue());
        page.block(filters,42);page.gap(8);
        start=page.getComponentCount();render();
    }
    private void filter(Forge f){
        source=f;remote.clear();generation++;pending=failed=0;
        view.build(false);
        if(!query.isBlank())search();
    }
    boolean accepts(String key){
        var f=Forge.of(key);
        return f!=null&&m.enabled(f)&&(source==null||source==f);
    }
    static String norm(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");}
    void search(){
        String q=query.strip();
        int job=++generation;
        remote.clear();pending=failed=0;
        if(view.online() && q.length()>=2 && q.length()<=100 && !q.contains("/") && !q.contains(":")){
            for(var f:Forge.values())if(m.enabled(f)&&(source==null||source==f)){
                pending++;
                Thread.startVirtualThread(()->{
                    List<String> result;
                    try{result=view.collector.search(f,q);}catch(Exception ex){result=null;}
                    var keys=result;
                    SwingUtilities.invokeLater(()->{
                        if(generation!=job)return;
                        pending--;if(keys==null)failed++;else remote.addAll(keys);
                        if(view.tab==6)render();
                    });
                });
            }
        }
        render();
    }
    void render(){
        var page=view.page;
        while(page.getComponentCount()>start)page.remove(start);
        String q=norm(query);
        var seen=new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        var keys=new LinkedHashSet<String>();
        keys.add(Forge.VODKA);keys.addAll(m.tracked);
        Forge.ALTERNATIVES.values().stream().sorted().map(Forge.HUB::key).forEach(keys::add);
        m.data.versions().keySet().stream().filter(k->Forge.of(k)!=null).sorted().forEach(keys::add);
        var direct=Forge.parse(query);
        List<Port> ports=new ArrayList<>();
        for(var p:m.data.lab().ports()){
            if(p.repo()!=null){keys.add(p.repo());seen.add(p.repo());}
            if((source==null||accepts(p.repo())) && (remote.contains(p.repo())||(direct!=null && direct.equalsIgnoreCase(p.repo()))||norm(p.name()+" "+p.id()+" "+Objects.toString(p.repo(),"")+" "+m.label(p)).contains(q)))ports.add(p);
        }
        if(direct!=null)keys.add(direct);
        keys.addAll(remote);
        List<String> results=new ArrayList<>();
        for(String key:keys){
            var version=m.data.versions().get(key);
            if(accepts(key)&&seen.add(key)&&(remote.contains(key)||key.equalsIgnoreCase(direct)||
                    norm(key+" "+Forge.name(key)+" "+(version==null?"":version.version())).contains(q)))results.add(key);
        }
        String suffix=!view.online()?tr("   ·   Локальные данные","   ·   Offline data"):
                pending>0?tr("   ·   Поиск в сети…","   ·   Searching online…"):
                failed>0?tr("   ·   Часть источников недоступна","   ·   Some sources unavailable"):"";
        page.block(small(tr("Результатов","Results")+"   "+(results.size()+ports.size())+suffix),36);
        if(results.isEmpty()&&ports.isEmpty()&&pending==0)
            page.block(small(tr("Нет совпадений. Попробуйте другую фразу или ссылку на проект.","No matches. Try another phrase or paste a project URL.")),50);
        if(!results.isEmpty()){
            page.label(tr("Репозитории","Repositories"));
            rows(page,results);
        }
        if(!ports.isEmpty())page.label("PortWatch Lab");
        for(var p:ports){
            page.block(cells(SURFACE,new int[]{-3,100,110,130,150},portName(p,m.label(p)),text(num(p.fps())+" FPS",15,true,MINT),
                small(m.released(p)),view.followButton(p),btn(tr("Карточка","Details"),()->view.details(p))),61);
            page.gap(4);
        }
        page.revalidate();page.repaint();
    }
    static String date(Long seconds){return seconds==null?"—":time(seconds*1000).substring(0,10);}
    static String label(String key,String value){
        return Forge.VODKA.equalsIgnoreCase(key)?value.replaceFirst("^vodka-continued-",""):value;
    }
    void rows(Stack page,Collection<String> keys){
        page.block(cells(HEADER,new int[]{-5,108,-3,116,116,128,138},small(tr("Проект","Project")),small(tr("Источник","Source")),
            small(tr("Версия","Version")),small(tr("Релиз","Release")),small(tr("Коммит","Commit")),
            small(tr("Подписка","Following")),small(tr("История","History"))),39);
        for(var key:keys){
            var v=m.data.versions().get(key);
            String version=v!=null&&v.version()!=null?label(key,v.version()):"—";
            var desc=two(Forge.name(key),Forge.path(key).split("/")[0],key.equals(Forge.VODKA)?MINT:FG);
            var tag=small(version);tag.setToolTipText(version);
            var line=cells(SURFACE,new int[]{-5,108,-3,116,116,128,138},desc,external(key),tag,
                small(date(v==null?null:v.published())),small(date(v==null?null:v.commitAt())),follow(key),
                btn(tr("Изменения","Changelog"),()->open(key)));
            line.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            line.addMouseListener(new java.awt.event.MouseAdapter(){
                public void mouseClicked(java.awt.event.MouseEvent e){if(SwingUtilities.isLeftMouseButton(e))open(key);}
            });
            page.gap(4);page.block(line,62);
        }
    }
    JButton external(String key){
        var b=plain(Forge.of(key).label+" ↗",()->DesktopDetails.browse(view,Forge.url(key)));
        b.setToolTipText(Forge.url(key));return b;
    }
    JButton follow(String key){
        boolean on=m.tracked.contains(key);
        var b=selected(on?tr("Отписаться","Unfollow"):tr("Подписаться","Follow"),on,()->{});
        b.setMargin(new Insets(3,4,3,4));
        b.addActionListener(e->{
            m.track(key);
            view.configure();
            b.setText(m.tracked.contains(key)?tr("Отписаться","Unfollow"):tr("Подписаться","Follow"));
            if(view.tab==6){view.nav();render();}else view.build(true);
            if(m.tracked.contains(key))load(key,null);
        });
        return b;
    }
    void open(String key){
        if(Forge.of(key)==null)return;
        var page=new Stack(18);
        var port=m.data.lab().ports().stream().filter(p->key.equalsIgnoreCase(p.repo())).findFirst();
        page.block(row(title(Forge.name(key)),glue(),port.isPresent()?view.followButton(port.get()):follow(key),
                space(12),external(key)),43);
        page.block(small(Forge.path(key)),26);
        int keep=page.getComponentCount();
        var v=m.data.versions().get(key);
        boolean fetch=view.online()&&m.enabled(Forge.of(key))&&(v==null||v.changes().stream().allMatch(c->c.text().isBlank())||System.currentTimeMillis()/1000-v.checked()>120);
        history(page,key,v,fetch?tr("Обновляем историю…","Refreshing history…"):"");
        var overlay=new CardOverlay(view,page,810);
        if(fetch)load(key,ok->{
            if(overlay.root.getGlassPane()!=overlay)return;
            while(page.getComponentCount()>keep)page.remove(keep);
            history(page,key,m.data.versions().get(key),ok?"":tr("Источник недоступен. Показаны сохранённые данные.","Source unavailable. Showing cached data."));
            page.block(row(glue(),btn(tr("Закрыть","Close"),overlay::dismiss)),48);
            page.revalidate();page.repaint();
        });
    }
    final Map<String,List<java.util.function.Consumer<Boolean>>> loading=new HashMap<>();
    private void load(String key,java.util.function.Consumer<Boolean> done){
        if(!view.online()||!m.enabled(Forge.of(key)))return;
        boolean running=loading.containsKey(key);
        var callbacks=loading.computeIfAbsent(key,k->new ArrayList<>());
        if(done!=null)callbacks.add(done);
        if(running)return;
        Thread.startVirtualThread(()->{
            Version fetched=null;
            try{fetched=view.collector.inspect(key);}catch(Exception ignored){}
            Version result=fetched;
            SwingUtilities.invokeLater(()->{
                if(result!=null){
                    var d=m.data;
                    var vs=new HashMap<>(d.versions());vs.put(key,result);
                    m.accept(new Data(d.lab(),d.samples(),vs,d.history(),d.state()));
                    if(view.tab==6)render();else if(view.tab==4||view.tab==3)view.build(true);
                }
                for(var callback:loading.remove(key))callback.accept(result!=null);
            });
        });
    }
    void history(Stack page,String key,Version v,String status){
        if(!status.isBlank())page.block(small(status),34);
        if(v==null||v.version()==null){
            if(v!=null||status.isBlank())page.block(small(tr("Нет данных о версиях.","No version data available.")),50);
            return;
        }
        page.block(row(text(label(key,v.version()),17,true,MINT),space(18),small(tr("Релиз   ","Release   ")+date(v.published())),
                glue(),small(tr("Проверено   ","Checked   ")+time(v.checked()*1000))),40);
        page.block(row(small(tr("Последний коммит   ","Latest commit   ")+(v.commitAt()==null?"—":time(v.commitAt()*1000))),
                space(8),v.sha()==null?glue():plain(v.sha().substring(0,7)+" ↗",()->DesktopDetails.browse(view,Forge.commitLink(key,v.sha()))),glue()),34);
        page.label(tr("История изменений","Changelog"));
        if(v.changes().isEmpty())page.block(small(tr("Описание релизов недоступно.","Release notes unavailable.")),40);
        for(var c:v.changes()){
            var open=plain(label(key,c.tag())+" ↗",()->DesktopDetails.browse(view,Forge.releaseLink(key,c.tag())));
            open.setHorizontalAlignment(SwingConstants.LEFT);
            open.setForeground(c.preview()?GOLD:PINK);
            page.gap(6);
            page.block(cells(HEADER,new int[]{-1,120,126},open,small(c.preview()?tr("Предрелиз","Pre-release"):tr("Релиз","Release")),small(date(c.at()))),44);
            if(c.text()!=null&&!c.text().isBlank()){
                String notes=c.text().replaceAll("\\[([^\\]]+)\\]\\([^)]+\\)","$1").replaceAll("(?m)^#+\\s*|\\*\\*| +$","").strip();
                boolean abbreviated=notes.length()>800||notes.lines().count()>10;
                if(abbreviated)notes=notes.lines().limit(10).collect(java.util.stream.Collectors.joining("\n"));
                if(notes.length()>800)notes=notes.substring(0,800);
                var text=new JTextArea(notes+(abbreviated?"…":""));
                text.setEditable(false);text.setLineWrap(true);text.setWrapStyleWord(true);text.setOpaque(false);
                text.setFont(font(15,false));text.setForeground(FG);
                text.setBorder(BorderFactory.createEmptyBorder(9,10,9,10));
                text.setSize(680,Integer.MAX_VALUE);
                page.block(text,text.getPreferredSize().height+16);
                if(abbreviated)page.block(row(plain(tr("Читать полностью ↗","Full release notes ↗"),
                        ()->DesktopDetails.browse(view,Forge.releaseLink(key,c.tag()))),glue()),34);
            }
        }
    }
}
