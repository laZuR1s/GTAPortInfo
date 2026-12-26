package app.gtaportinfo;

import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.util.function.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.*;
import static app.gtaportinfo.DesktopStyle.*;
import static app.gtaportinfo.DesktopModel.*;
import static app.gtaportinfo.Lab.*;
import static app.gtaportinfo.I18n.*;

final class DesktopPanel extends JPanel {
    final DesktopModel m;
    final BooleanSupplier refresh;
    final UpdatePanel updates=new UpdatePanel(this);
    final Stack page=new Stack(23);
    final JScrollPane scroll=scroll(page);
    final JPanel head=sheetPanel(new BorderLayout(),SURFACE,24);
    final Catalog catalog;
    final SettingsPage preferences;
    final Collector collector;
    final Timer automatic=new Timer(1800000,e->refreshData());
    boolean online(){return collector!=null && m.data.state().online();}
    int interval(){return m.number("interval",30,15,120);}
    void configure(){
        if(collector==null)return;
        collector.enabled=java.util.Arrays.stream(Forge.values()).filter(m::enabled).collect(java.util.stream.Collectors.toUnmodifiableSet());
        collector.tracking=List.copyOf(m.tracked);
        collector.interval=interval();
        automatic.setDelay(interval()*60000);
    }
    void refreshData(){if(online())refresh.getAsBoolean();}
    void start(){
        if(!online())return;
        configure();automatic.setInitialDelay(1000);automatic.start();
        if(m.option("checkApp",true))updates.check();
    }
    final JLabel status=small("");
    final JButton methodology=plain("",()->DesktopDetails.method(this));
    int tab;
    int tableIndex;
    JTextField search;
    String message="";
    final Timer dismiss=new Timer(5000,e->{message="";status();});

    DesktopPanel(DesktopModel model,BooleanSupplier refresh){this(model,refresh,null);}
    DesktopPanel(DesktopModel model,BooleanSupplier refresh,Collector collector){
        super(new BorderLayout());
        this.m=model; this.refresh=refresh;this.collector=collector;
        this.catalog=new Catalog(this);this.preferences=new SettingsPage(this);
        setOpaque(false);configure();
        dismiss.setRepeats(false);
        head.setOpaque(false);
        head.setBorder(new EmptyBorder(10,18,10,9));
        add(head,BorderLayout.NORTH);add(scroll);
        var bottom=row(status,glue(),methodology);
        bottom.setBorder(new EmptyBorder(4,25,4,18));
        bottom.setOpaque(false);
        add(bottom,BorderLayout.SOUTH);
        shortcut("control F",()->{if(tab!=0)navigate(0);search.requestFocusInWindow();search.selectAll();});
        shortcut("F5",this::sync);
        shortcut("control K",()->navigate(6));
        shortcut("control COMMA",()->navigate(5));
        for(int i=0;i<7;i++){ int t=i; shortcut("control "+(i+1),()->navigate(t)); }
        build(false);
    }

    @Override protected void paintComponent(Graphics base){
        var g=(Graphics2D)base.create();smooth(g);backdrop(g,getWidth(),getHeight());g.dispose();
    }
    @Override protected boolean isPaintingOrigin(){return true;}
    @Override public void paint(Graphics base){
        var g=(Graphics2D)base.create();
        try{smooth(g);super.paint(g);}finally{g.dispose();}
    }
    void shortcut(String key,Runnable action){
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key),key);
        getActionMap().put(key,new AbstractAction(){public void actionPerformed(ActionEvent e){
            if(getRootPane()==null||!(getRootPane().getGlassPane() instanceof CardOverlay))action.run();
        }});
    }
    void updated(Data data){
        if(data.state().running() && m.data.lab().at()==data.lab().at()){
            m.data=data;status();return;
        }
        boolean catalogFocus=tab==6&&catalog.input.hasFocus();
        boolean focus=tab==0&&search.hasFocus();
        int caret=focus?search.getCaretPosition():0;
        int previous=m.news.size();
        m.accept(data);
        if(tab==3){m.unread=false;m.save();}
        build(true);
        if(catalogFocus)catalog.input.requestFocusInWindow();
        if(focus){search.requestFocusInWindow();search.setCaretPosition(Math.min(caret,search.getText().length()));}
        if(previous<m.news.size())note(tr("Обновления версий · ","Version changes · ")+m.news.getFirst());
    }
    void sync(){
        if(refresh.getAsBoolean())note(tr("Проверяем PortWatch Lab и репозитории…","Checking PortWatch Lab and repositories…"));
        else note(!m.data.state().online()?tr("Автономный режим","Offline mode"): tr("Проверка уже идёт или выполнялась менее минуты назад","A check is running or was attempted less than a minute ago"));
    }
    void note(String s){message=s;status();dismiss.restart();}
    void status(){
        var st=m.data.state();
        String stage=!st.online()?tr("Без сети","Offline"):st.running()?tr("Обновление…","Refreshing…"):
                st.lab().equals("ok")?"PortWatch Lab":tr("Сохранённый снимок","Saved snapshot");
        String suffix=st.github().equals("cached")?tr("    ·    версии из кэша","    ·    Cached versions"):"";
        if(st.hardware().equals("cached"))suffix+=tr("    ·    ПК из кэша","    ·    Cached samples");
        status.setText(!message.isBlank()?message:stage+"    /    "+time(m.data.lab().at())+suffix);
        status.setForeground(!message.isBlank()?MINT:st.lab().equals("cached")?GOLD:MUTED);
    }
    void nav(){
        methodology.setText(tr("Источники и методика","Sources and methodology"));
        head.removeAll();
        JLabel icon=new JLabel(new ImageIcon(logo.getScaledInstance(39,33,Image.SCALE_SMOOTH)));
        var name=row(space(9),text("GTAPort",21,true,FG),text("Info",21,true,PINK));
        var brand=row(icon,name);
        var bar=row(brand,glue());
        bar.addComponentListener(new ComponentAdapter(){
            @Override public void componentResized(ComponentEvent e){name.setVisible(bar.getWidth()>=1100);}
        });
        boolean news=m.unread||updates.available();
        String[] tabs={tr("Рейтинг","Ranking"),tr("Сравнение","Compare")+(m.picked.isEmpty()?"":"  ·  "+m.picked.size()),tr("Мой ПК","My PC"),
                news?tr("● Обновления","● Updates"):tr("Обновления","Updates"),tr("Подписки","Following")+(m.followCount()==0?"":" · "+m.followCount())};
        for(int i=0;i<tabs.length;i++){
            int t=i;
            var b=selected(tabs[i],tab==i,()->navigate(t));
            b.setToolTipText("Ctrl + "+(i+1));
            if(tab!=i)b.putClientProperty("JButton.buttonType","toolBarButton");
            if(i==3&&news)b.setForeground(PINK);
            b.setMargin(new Insets(6,5,6,5));
            bar.add(b);bar.add(space(2));
        }
        var check=btn(tr("Обновить   F5","Refresh   F5"),this::sync);
        bar.add(glue());
        bar.add(WindowFrame.tool(true,tab==6,tr("Глобальный поиск","Global search")+"   Ctrl+K",()->navigate(6)));
        bar.add(WindowFrame.tool(false,tab==5,tr("Настройки","Settings")+"   Ctrl+,",()->navigate(5)));
        bar.add(space(7));bar.add(check);bar.add(space(7));
        bar.add(WindowFrame.control(0,tr("Свернуть","Minimize"),()->window().setState(Frame.ICONIFIED)));
        bar.add(WindowFrame.control(1,tr("Развернуть или восстановить","Maximize or restore"),()->WindowFrame.maximize(window())));

        bar.add(WindowFrame.control(2,tr("Закрыть приложение","Close app"),()->window().dispatchEvent(
                new WindowEvent(window(),WindowEvent.WINDOW_CLOSING))));
        head.add(bar);head.revalidate();head.repaint();
    }
    JFrame window(){return (JFrame)SwingUtilities.getWindowAncestor(this);}
    void navigate(int index){
        tab=index;
        if(tab==6)SwingUtilities.invokeLater(()->{if(tab==6){catalog.input.requestFocusInWindow();catalog.input.selectAll();}});
        if(tab==3){m.unread=false;m.save();}
        build(false);
    }
    void build(boolean keep){
        int offset=keep?scroll.getVerticalScrollBar().getValue():0;
        nav();status();page.removeAll();
        switch(tab){
            case 1->compare();
            case 2->computer();
            case 3->alerts();
            case 4->subscriptions();
            case 5->preferences.build();
            case 6->catalog.page();
            default->ranking();
        }
        page.revalidate();page.repaint();
        SwingUtilities.invokeLater(()->scroll.getVerticalScrollBar().setValue(offset));
    }
    void ranking(){
        page.block(new Banner(m.data.lab()),154);
        page.gap(17);
        search=new JTextField(m.query);
        search.putClientProperty("JTextField.placeholderText",tr("Поиск порта    Ctrl+F","Find a port    Ctrl+F"));
        search.putClientProperty("JTextField.showClearButton",true);
        DesktopStyle.size(search,194,36);
        search.getDocument().addDocumentListener(new DocumentListener(){
            void changed(){if(tab==0){m.query=search.getText();renderList();}}
            public void changedUpdate(DocumentEvent e){changed();}
            public void insertUpdate(DocumentEvent e){changed();}
            public void removeUpdate(DocumentEvent e){changed();}
        });
        var controls=row(title(m.all?tr("Все порты","All ports"):tr("Топ-","Top ")+Math.min(10,m.data.lab().ports().size())),space(22));
        for(String vendor:List.of(ALL,"NVIDIA","AMD")){
            controls.add(selected(vendor.equals(ALL)?tr(ALL,"All GPUs"):vendor,m.vendor.equals(vendor),()->{
                m.vendor=vendor;m.sort=vendor.equals(ALL)?0:1;m.descending=true;build(true);
            }));
            controls.add(space(4));
        }
        controls.add(glue());controls.add(plain(tr("Поиск везде","Search all"),()->{catalog.query=m.query;catalog.remote.clear();navigate(6);}));
        controls.add(space(8));controls.add(search);controls.add(space(8));
        controls.add(selected(tr("Фильтры","Filters")+((m.minFps+m.vram)>0?"  •":""),m.minFps+m.vram>0,this::filters));
        controls.add(space(6));controls.add(plain(tr("Сбросить","Reset"),()->{m.reset();build(false);}));
        page.block(controls,42);page.gap(12);
        if(!ALL.equals(m.vendor)||m.vram+m.minFps>0||m.sort==6){
            String hint=ALL.equals(m.vendor)?"": tr("FPS по ","FPS for ")+m.vendor+tr(", остальные метрики общие     ",", other metrics cover all systems     ");
            if(m.minFps>0) hint+=tr("От ","From ")+m.minFps+" FPS     ";
            if(m.vram>0) hint+=tr("До ","Up to ")+m.vram+tr(" ГБ VRAM     "," GB VRAM     ");
            if(m.sort==6) hint+=tr("Сортировка по расходу VRAM","Sorted by VRAM usage");
            page.block(small(hint),26);
        }
        tableIndex=page.getComponentCount();
        renderList();
    }

    void renderList(){
        while(page.getComponentCount()>tableIndex) page.remove(tableIndex);
        boolean following=tab==4;
        var ports=following?m.subscriptions():m.ranking();
        IntFunction<int[]> widths=w->new int[]{36,-4,101,86,64,-2,w>=945?78:0,w>=1040?105:0,w>=1120?84:0,
                w>=875?99:0,116,98};
        var comparison=small(tr("Сравнение","Compare"));
        comparison.setHorizontalAlignment(SwingConstants.CENTER);
        Component[] columns={center(small("#"),24,22),small(tr("Порт  /  Версия","Port  /  Version")),small(tr("Дата релиза","Released")),null,null,null,null,null,null,
                small(tr("Источник","Source")),small(tr("  Подписка","  Follow")),comparison};
        for(int i=0;i<6;i++){
            int k=i;
            if(following){columns[i+3]=small(sorts()[i]);continue;}
            var b=plain(sorts()[i]+(m.sort==i?m.descending?" ↓":" ↑":""),()->{
                m.descending=m.sort==k?!m.descending:k!=4;
                m.sort=k;renderList();
            });
            if(m.sort==k)b.setForeground(PINK);
            b.setMargin(new Insets(2,0,2,0));
            b.setHorizontalAlignment(i==0?SwingConstants.CENTER:SwingConstants.LEFT);
            columns[i+3]=b;
        }
        page.block(cells(HEADER,widths,columns),41);
        int count=following||m.all||!m.query.isBlank()||m.vram+m.minFps>0?ports.size():Math.min(10,ports.size());
        for(int i=0;i<count;i++){
            Port p=ports.get(i);
            var color=switch(i){case 0->GOLD;case 1->c(0xd2d8ea);case 2->c(0xf99e71);default->MUTED;};
            Component rank=i<3?badge(""+(i+1),color):text(""+(i+1),14,true,MUTED);
            var rankBox=center((JComponent)rank,26,26);
            boolean picked=m.picked.contains(p.id());
            var add=selected(picked?"−":"+",picked,()->toggle(p));
            add.setFont(font(18,true));
            add.setMargin(new Insets(0,0,0,0));
            add.setToolTipText(picked?tr("Убрать из сравнения","Remove from comparison"):tr("Добавить в сравнение","Add to comparison"));
            add.getAccessibleContext().setAccessibleName(add.getToolTipText()+" · "+p.name());
            var gh=github(p);
            JComponent rate=following||ALL.equals(m.vendor)?text(num(p.fps()),16,true,MINT):
                    two(num(m.fps(p)),p.vendors().get(m.vendor).reports()+tr(" отч."," reports"),MINT);
            var item=cells(SURFACE,widths,rankBox,portName(p,m.label(p)),small(m.released(p)),
                    center(badge(num(p.score())+"%",PINK),76,29),rate,graph(p.graphics()),
                    text(percent(p.works()),14,true,FG),text(crashes(p),14,true,FG),
                    text(""+p.testers(),14,true,FG),gh,followButton(p),center(add,44,33));
            interactive(item,p);
            page.gap(3);page.block(item,62);
        }
        if(count==0&&!following) page.block(row(glue(),small(tr("Нет портов по заданным условиям","No matching ports")),space(12),
                btn(tr("Искать во всех источниках","Search all sources"),()->{catalog.query=m.query;catalog.remote.clear();navigate(6);catalog.search();}),glue()),72);
        if(!following&&ports.size()>10&&m.query.isBlank()&&m.vram+m.minFps==0){
            page.gap(10);
            page.block(row(glue(),btn(m.all?tr("Вернуться к топ-10","Back to top 10"):tr("Все порты  ·  ","All ports  ·  ")+ports.size(),()->{
                m.all=!m.all;build(true);
            }),glue()),40);
        }
        page.revalidate();page.repaint();
    }
    JButton followButton(Port p){
        boolean on=m.follows.contains(p.id());
        var b=selected(on?tr("Отписаться","Unfollow"):tr("Подписаться","Follow"),on,()->{});
        b.setMargin(new Insets(4,5,4,5));
        b.addActionListener(e->{
            m.subscribe(p.id());
            b.setText(m.follows.contains(p.id())?tr("Отписаться","Unfollow"):tr("Подписаться","Follow"));
            if(tab==0||tab==6){nav();if(tab==0)renderList();else catalog.render();}else build(true);
        });
        return b;
    }
    void subscriptions(){
        page.block(title(tr("Подписки","Following")),42);
        if(m.followCount()==0){
            page.block(small(tr("Нажмите «Подписаться» в рейтинге или карточке порта. Выбранные проекты появятся здесь.","Follow a port from the ranking, search results or project details to see it here.")),54);
            page.block(row(primary(tr("Перейти к рейтингу","Go to ranking"),()->navigate(0)),glue()),44);
            return;
        }
        page.block(small(tr("Здесь собраны ваши порты. Фильтры общего рейтинга на этот список не влияют.","All your subscriptions appear here, regardless of ranking filters.")),38);
        if(!m.tracked.isEmpty()){
            page.label(tr("Репозитории","Repositories"));catalog.rows(page,m.tracked);
        }
        if(m.follows.isEmpty())return;
        page.label("PortWatch Lab");
        tableIndex=page.getComponentCount();
        renderList();
        for(String id:m.follows)if(m.data.lab().ports().stream().noneMatch(p->p.id().equals(id))){
            page.block(cells(SURFACE,new int[]{-2,-3,130},text(m.prefs.getProperty("follow.name."+id,id),14,true,FG),
                    small(tr("Сейчас нет в рейтинге Lab","Currently missing from Lab")),btn(tr("Отписаться","Unfollow"),()->{m.subscribe(id);build(true);})),56);
        }
    }
    void interactive(JPanel item,Port p) {
        item.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        item.setFocusable(true);item.getAccessibleContext().setAccessibleName(tr("Подробнее о ","Details for ")+p.name());
        item.getInputMap().put(KeyStroke.getKeyStroke("ENTER"),"open");
        item.getActionMap().put("open",new AbstractAction(){
            public void actionPerformed(ActionEvent e){details(p);}
        });
        item.addMouseListener(new MouseAdapter(){
            public void mousePressed(MouseEvent e){if(SwingUtilities.isLeftMouseButton(e))item.requestFocusInWindow();}
            public void mouseClicked(MouseEvent e){if(SwingUtilities.isLeftMouseButton(e))details(p);}
            public void mouseEntered(MouseEvent e){item.setBackground(LOW);}
            public void mouseExited(MouseEvent e){item.setBackground(SURFACE);}
        });
        item.addFocusListener(new FocusAdapter(){
            public void focusGained(FocusEvent e){item.setBackground(LOW);item.scrollRectToVisible(new Rectangle(item.getSize()));}
            public void focusLost(FocusEvent e){item.setBackground(SURFACE);}
        });
    }
    void details(Port p){DesktopDetails.show(this,p);}
    JButton github(Port p){
        Version v=m.data.version(p);
        String reason=Forge.of(p.repo())==null?tr("Нет актуальной ссылки","No current link"):v==null?"":
                v.kind().equals("blocked")?tr("Доступ заблокирован","Access blocked"):v.kind().equals("missing")?tr("Ссылка недоступна","Link unavailable"):"";
        var link=plain(reason.isEmpty()?Forge.of(p.repo()).label+" ↗":"—",()->DesktopDetails.browse(this,Forge.url(p.repo())));
        link.setToolTipText(reason.isEmpty()?p.repo():reason);link.setEnabled(reason.isEmpty());
        return link;
    }
    void toggle(Port p){
        if(!m.toggle(p)){note(tr("Для сравнения можно выбрать до четырёх портов","You can compare up to four ports"));return;}
        if(tab==0){nav();renderList();}else build(true);
    }

    void filters(){
        JPanel box=panel(new GridLayout(4,2,12,10));
        String[] fps={"0","15","20","24","25","28","30","45","60"};
        String[] ram={"0","6","8","10","12","16","24","32"};
        var f=combo(List.of(fps),""+m.minFps,x->{});
        var r=combo(List.of(ram),""+m.vram,x->{});
        var s=combo(List.of(sorts()),sorts()[m.sort],x->{});
        var desc=combo(List.of(tr("По убыванию","Descending"),tr("По возрастанию","Ascending")),m.descending?tr("По убыванию","Descending"):tr("По возрастанию","Ascending"),x->{});
        box.add(small(tr("FPS от","Minimum FPS")));box.add(f);box.add(small(tr("VRAM до, ГБ (0 — любая)","Max VRAM, GB (0 for any)")));box.add(r);
        box.add(small(tr("Сортировка","Sort by")));box.add(s);box.add(small(tr("Порядок","Order")));box.add(desc);
        box.setPreferredSize(new Dimension(400,174));
        if(JOptionPane.showOptionDialog(this,box,tr("Фильтры","Filters"),JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE,null,new String[]{tr("Применить","Apply"),tr("Отмена","Cancel")},tr("Применить","Apply"))==0){
            m.minFps=Integer.parseInt((String)f.getSelectedItem());m.vram=Integer.parseInt((String)r.getSelectedItem());
            m.sort=s.getSelectedIndex();m.descending=desc.getSelectedIndex()==0;build(true);
        }
    }

    void compare(){
        page.block(row(title(tr("Сравнение","Compare")),space(18),small(m.picked.size()+tr(" из 4"," of 4")),glue(),
                plain(tr("Очистить","Clear"),()->{m.picked.clear();m.save();build(false);})),38);
        page.gap(13);
        var choices=panel(new GridLayout(0,5,7,7));
        for(Port p:m.data.lab().ports()){
            var b=selected(p.name(),m.picked.contains(p.id()),()->toggle(p));
            b.setToolTipText(p.name());choices.add(b);
        }
        page.block(choices,43*((m.data.lab().ports().size()+4)/5)-7);
        page.gap(20);
        if(m.picked.isEmpty()){page.block(small(tr("Выберите порты выше, чтобы сравнить характеристики.","Select ports above to compare their results.")),45);return;}
        compareRow(tr("Показатель","Metric"),p->plain(p.name(),()->details(p)),true);
        compareLine(tr("Версия","Version"),m::label);
        compareLine(tr("Дата релиза","Released"),m::released);
        compareLine(tr("Последний коммит","Last commit"),p->{var v=m.data.version(p);return Catalog.date(v==null?null:v.commitAt());});
        compareLine(tr("Рейтинг Lab","Lab score"),p->num(p.score())+"%");
        compareLine("FPS Lab",p->num(p.fps()));
        for(String v:List.of("AMD","NVIDIA","Intel"))
            compareLine("FPS  ·  "+v,p->num(split(p.vendors(),v)));
        compareLine(tr("Графика","Graphics"),p->percent(p.graphics()));
        compareLine(tr("Запуск","Launch"),p->percent(p.works()));
        compareLine(tr("Вылеты / ч","Crashes / h"),DesktopModel::crashes);
        compareLine(tr("Видеопамять","VRAM"),p->mem(p.vram(),p.vramMin()));
        compareLine(tr("ОЗУ","RAM"),p->mem(p.ram(),p.ramMin()));
        compareLine(tr("Тестировщики","Testers"),p->""+p.testers());
        FEATURES.keySet().stream().sorted().forEach(k->compareLine(feature(k),p->percent(p.features().get(k))));
        compareRow(tr("Исходный код","Source"),this::github,false);
    }
    void compareLine(String name,Function<Port,String> field){
        compareRow(name,p->{
            JLabel label=text(field.apply(p),14,true,name.startsWith("FPS")?MINT:FG);
            label.setHorizontalAlignment(SwingConstants.CENTER);label.setToolTipText(label.getText());return label;
        },false);
    }
    void compareRow(String name,Function<Port,JComponent> cell,boolean header){
        var ports=m.compare();
        int[] columns=new int[1+ports.size()];columns[0]=180;
        Component[] parts=new Component[columns.length];parts[0]=small(name);
        for(int i=0;i<ports.size();i++){columns[i+1]=-1;parts[i+1]=cell.apply(ports.get(i));}
        page.block(cells(header?HEADER:SURFACE,columns,parts),header?48:40);
    }

    void computer(){
        page.block(row(title(tr("Мой ПК","My PC")),glue(),small(tr("Замеры от ","Samples from ")+time(m.data.samples().at()))),40);
        page.gap(12);
        preferences.pc();
        var gpu=options(tr("Выберите видеокарту","Select GPU"),m.gpus(),m.gpu.isEmpty()?tr("Выберите видеокарту","Select GPU"):m.gpu,x->{
            m.gpu=x.equals(tr("Выберите видеокарту","Select GPU"))?"":x;m.cpu=ANY_CPU;m.ram=ANY_RAM;m.save();build(false);
        });
        var cpu=options(ANY_CPU,m.cpus(),m.cpu,x->{m.cpu=x;m.ram=ANY_RAM;m.save();build(false);});
        var ram=options(ANY_RAM,m.rams(),m.ram,x->{m.ram=x;m.save();build(false);});
        cpu.setEnabled(!m.gpu.isEmpty());ram.setEnabled(!m.gpu.isEmpty());
        var grid=panel(new GridLayout(2,3,14,2));
        for(String name:List.of(tr("Видеокарта","Graphics card"),tr("Процессор","Processor"),tr("Оперативная память","Memory")))grid.add(small(name));
        grid.add(gpu);grid.add(cpu);grid.add(ram);page.block(grid,75);
        page.gap(12);
        page.block(small(tr("Медиана замеров в игровом мире за ","Median in-game results over ")+m.data.samples().days()+tr(" дн.   •   RT включён   •   1440p → 4K   •   Без генерации кадров"," days   •   RT on   •   1440p → 4K   •   Frame generation off")),35);
        var list=m.results();
        if(list.isEmpty()){
            page.block(small(m.gpu.isEmpty()?tr("Выберите видеокарту. Остальные параметры можно оставить без ограничений.","Select a GPU. CPU and memory filters are optional."):tr("Совпадений нет. Попробуйте убрать ограничения по памяти или процессору.","No matches. Try clearing the memory or CPU filter.")),46);
            return;
        }
        int[] cols={-3,113,-1,-1,-1,-2,94};
        page.block(cells(HEADER,cols,small(tr("Порт / Версия","Port / Version")),small(tr("Дата релиза","Released")),small("FPS"),small("1% low"),small(tr("Замеры","Samples")),small(tr("Графика Lab","Lab graphics")),small(tr("Источник","Source"))),42);
        for(Result r:list){
            Port p=r.port();
            var item=cells(SURFACE,cols,portName(p,m.label(p)),small(m.released(p)),text(num(r.fps()),16,true,MINT),
                    two(num(r.low()),r.lows()+tr(" отч."," reports"),FG),text(""+r.count(),14,true,r.count()<5?GOLD:FG),
                    graph(p.graphics()),github(p));
            interactive(item,p);page.block(item,64);
        }
        page.block(small(tr("Жёлтым выделено меньше пяти замеров. 1% low учитывает только отчёты с этим показателем.","Yellow indicates fewer than five samples. The 1% low only includes reports with this metric.")),46);
    }
    JComboBox<String> options(String prompt,List<String> values,String value,Consumer<String> action){
        var items=new java.util.ArrayList<String>();items.add(prompt);items.addAll(values);
        var labels=items.stream().map(DesktopModel::optionLabel).toList();
        return combo(labels,optionLabel(value),v->action.accept(items.get(labels.indexOf(v))));
    }

    void alerts(){
        page.block(title(tr("Обновления","Updates")),38);
        updates.showOn(page);
        page.label(tr("Порты","Ports"));
        page.block(small(tr("Интервал проверки версий портов — ","Port version check interval — ")+interval()+tr(" мин."," min.")),40);
        page.label(tr("Новые версии","Version changes"));
        if(m.news.isEmpty())page.block(small(tr("После первой проверки изменений пока нет.","No version changes since the first check.")),35);
        for(String entry:m.news)page.block(cells(SURFACE,new int[]{-1},text(entry,14,true,MINT)),44);
        if(!m.tracked.isEmpty())catalog.rows(page,m.tracked);
        page.label(tr("Последняя проверка проектов","Latest project checks"));
        int[] widths={-2,-3,121,121,160,105};
        page.block(cells(HEADER,widths,small(tr("Порт","Port")),small(tr("Версия","Version")),small(tr("Дата релиза","Released")),small(tr("Коммит","Commit")),small(tr("Проверено","Checked")),small(tr("Источник","Source"))),38);
        for(Port p:m.data.lab().ports()){
            var v=m.data.version(p);
            page.block(cells(SURFACE,widths,text(p.name(),14,true,FG),small(m.label(p)),small(m.released(p)),
                    small(Catalog.date(v==null?null:v.commitAt())),small(v==null?"—":time(v.checked()*1000)),github(p)),43);
        }
    }
}
