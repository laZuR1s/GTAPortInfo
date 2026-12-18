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

final class DesktopPanel extends JPanel {
    final DesktopModel m;
    final BooleanSupplier refresh;
    final UpdatePanel updates=new UpdatePanel(this);
    final Stack page=new Stack(23);
    final JScrollPane scroll=scroll(page);
    final JPanel head=panel(new BorderLayout());
    final JLabel status=small("");
    int tab;
    int tableIndex;
    JTextField search;
    String message="";
    final Timer dismiss=new Timer(5000,e->{message="";status();});

    DesktopPanel(DesktopModel model,BooleanSupplier refresh){
        super(new BorderLayout());
        this.m=model; this.refresh=refresh;
        dismiss.setRepeats(false);
        head.setOpaque(true);head.setBackground(SURFACE);
        head.setBorder(new EmptyBorder(10,18,10,9));
        add(head,BorderLayout.NORTH);add(scroll);
        var bottom=row(status,glue(),plain("Источники и методика",()->DesktopDetails.method(this)));
        bottom.setBorder(new EmptyBorder(4,25,4,18));
        bottom.setOpaque(true); bottom.setBackground(SURFACE);
        add(bottom,BorderLayout.SOUTH);
        shortcut("control F",()->{if(tab!=0)navigate(0);search.requestFocusInWindow();search.selectAll();});
        shortcut("F5",this::sync);
        for(int i=0;i<5;i++){ int t=i; shortcut("control "+(i+1),()->navigate(t)); }
        build(false);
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
        boolean focus=tab==0&&search.hasFocus();
        int caret=focus?search.getCaretPosition():0;
        int previous=m.news.size();
        m.accept(data);
        if(tab==3){m.unread=false;m.save();}
        build(true);
        if(focus){search.requestFocusInWindow();search.setCaretPosition(Math.min(caret,search.getText().length()));}
        if(previous<m.news.size())note("Обновления версий · "+m.news.getFirst());
    }
    void sync(){
        if(refresh.getAsBoolean())note("Проверяем PortWatch Lab и GitHub…");
        else note(!m.data.state().online()?"Автономный режим": "Проверка уже идёт или выполнялась менее минуты назад");
    }
    void note(String s){message=s;status();dismiss.restart();}
    void status(){
        var st=m.data.state();
        String stage=!st.online()?"Без сети":st.running()?"Обновление…":
                st.lab().equals("ok")?"PortWatch Lab":"Сохранённый снимок";
        String suffix=st.github().equals("cached")?"    ·    GitHub из кэша":"";
        if(st.hardware().equals("cached"))suffix+="    ·    ПК из кэша";
        status.setText(!message.isBlank()?message:stage+"    /    "+time(m.data.lab().at())+suffix);
        status.setForeground(!message.isBlank()?MINT:st.lab().equals("cached")?GOLD:MUTED);
    }
    void nav(){
        head.removeAll();
        JLabel icon=new JLabel(new ImageIcon(logo.getScaledInstance(39,33,Image.SCALE_SMOOTH)));
        var name=row(space(9),text("GTAPort",21,true,FG),text("Info",21,true,PINK));
        var brand=row(icon,name);
        var bar=row(brand,glue());
        bar.addComponentListener(new ComponentAdapter(){
            @Override public void componentResized(ComponentEvent e){name.setVisible(bar.getWidth()>=958);}
        });
        boolean news=m.unread||updates.available();
        String[] tabs={"Рейтинг","Сравнение"+(m.picked.isEmpty()?"":"  ·  "+m.picked.size()),"Мой ПК",
                news?"● Обновления":"Обновления","Подписки"+(m.follows.isEmpty()?"":" · "+m.follows.size())};
        for(int i=0;i<tabs.length;i++){
            int t=i;
            var b=selected(tabs[i],tab==i,()->navigate(t));
            b.setToolTipText("Ctrl + "+(i+1));
            if(tab!=i)b.putClientProperty("JButton.buttonType","toolBarButton");
            if(i==3&&news)b.setForeground(PINK);
            b.setMargin(new Insets(6,7,6,7));
            bar.add(b);bar.add(space(2));
        }
        var check=btn("Обновить   F5",this::sync);
        bar.add(glue());
        bar.add(WindowFrame.control(0,"Свернуть",()->window().setState(Frame.ICONIFIED)));
        bar.add(WindowFrame.control(1,"Развернуть или восстановить",()->WindowFrame.maximize(window())));
        bar.add(space(8));bar.add(check);bar.add(space(6));
        bar.add(WindowFrame.control(2,"Закрыть приложение",()->window().dispatchEvent(
                new WindowEvent(window(),WindowEvent.WINDOW_CLOSING))));
        head.add(bar);head.revalidate();head.repaint();
    }
    JFrame window(){return (JFrame)SwingUtilities.getWindowAncestor(this);}
    void navigate(int index){
        tab=index;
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
            default->ranking();
        }
        page.revalidate();page.repaint();
        SwingUtilities.invokeLater(()->scroll.getVerticalScrollBar().setValue(offset));
    }
    void ranking(){
        page.block(new Banner(m.data.lab()),165);
        page.gap(17);
        search=new JTextField(m.query);
        search.putClientProperty("JTextField.placeholderText","Поиск порта    Ctrl+F");
        search.putClientProperty("JTextField.showClearButton",true);
        DesktopStyle.size(search,194,36);
        search.getDocument().addDocumentListener(new DocumentListener(){
            void changed(){if(tab==0){m.query=search.getText();renderList();}}
            public void changedUpdate(DocumentEvent e){changed();}
            public void insertUpdate(DocumentEvent e){changed();}
            public void removeUpdate(DocumentEvent e){changed();}
        });
        var controls=row(title(m.all?"Все порты":"Топ-10"),space(22));
        for(String vendor:List.of(ALL,"NVIDIA","AMD")){
            controls.add(selected(vendor,m.vendor.equals(vendor),()->{
                m.vendor=vendor;m.sort=vendor.equals(ALL)?0:1;m.descending=true;build(true);
            }));
            controls.add(space(4));
        }
        controls.add(glue());controls.add(search);controls.add(space(8));
        controls.add(selected("Фильтры"+((m.minFps+m.vram)>0?"  •":""),m.minFps+m.vram>0,this::filters));
        controls.add(space(6));controls.add(plain("Сбросить",()->{m.reset();build(false);}));
        page.block(controls,42);page.gap(12);
        if(!ALL.equals(m.vendor)||m.vram+m.minFps>0||m.sort==6){
            String hint=ALL.equals(m.vendor)?"": "FPS по "+m.vendor+", остальные метрики общие     ";
            if(m.minFps>0) hint+="От "+m.minFps+" FPS     ";
            if(m.vram>0) hint+="До "+m.vram+" ГБ VRAM     ";
            if(m.sort==6) hint+="Сортировка по расходу VRAM";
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
                w>=875?88:0,116,94};
        var comparison=small("Сравнение");
        comparison.setHorizontalAlignment(SwingConstants.CENTER);
        Component[] columns={center(small("#"),24,22),small("Порт  /  Версия"),small("Дата релиза"),null,null,null,null,null,null,
                small("  GitHub"),small("  Подписка"),comparison};
        for(int i=0;i<6;i++){
            int k=i;
            if(following){columns[i+3]=small(SORTS[i]);continue;}
            var b=plain(SORTS[i]+(m.sort==i?m.descending?" ↓":" ↑":""),()->{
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
            add.setToolTipText(picked?"Убрать из сравнения":"Добавить в сравнение");
            add.getAccessibleContext().setAccessibleName(add.getToolTipText()+" · "+p.name());
            var gh=github(p);
            JComponent rate=following||ALL.equals(m.vendor)?text(num(p.fps()),16,true,MINT):
                    two(num(m.fps(p)),p.vendors().get(m.vendor).reports()+" отч.",MINT);
            var item=cells(SURFACE,widths,rankBox,portName(p,m.label(p)),small(m.released(p)),
                    center(badge(num(p.score())+"%",PINK),76,29),rate,graph(p.graphics()),
                    text(percent(p.works()),14,true,FG),text(crashes(p),14,true,FG),
                    text(""+p.testers(),14,true,FG),gh,followButton(p),center(add,44,33));
            interactive(item,p);
            page.block(item,62);
        }
        if(count==0&&!following) page.block(row(glue(),small("Нет портов по заданным условиям"),glue()),72);
        if(!following&&ports.size()>10&&m.query.isBlank()&&m.vram+m.minFps==0){
            page.gap(10);
            page.block(row(glue(),btn(m.all?"Вернуться к топ-10":"Все порты  ·  "+ports.size(),()->{
                m.all=!m.all;build(true);
            }),glue()),40);
        }
        page.revalidate();page.repaint();
    }
    JButton followButton(Port p){
        boolean on=m.follows.contains(p.id());
        var b=selected(on?"Отписаться":"Подписаться",on,()->{});
        b.setMargin(new Insets(4,5,4,5));
        b.addActionListener(e->{
            m.subscribe(p.id());
            b.setText(m.follows.contains(p.id())?"Отписаться":"Подписаться");
            if(tab==0){nav();renderList();}else build(true);
        });
        return b;
    }
    void subscriptions(){
        page.block(title("Подписки"),42);
        if(m.follows.isEmpty()){
            page.block(small("Нажмите «Подписаться» в рейтинге или карточке порта. Выбранные проекты появятся здесь."),54);
            page.block(row(primary("Перейти к рейтингу",()->navigate(0)),glue()),44);
            return;
        }
        page.block(small("Здесь собраны ваши порты. Фильтры общего рейтинга на этот список не влияют."),38);
        tableIndex=page.getComponentCount();
        renderList();
        for(String id:m.follows)if(m.data.lab().ports().stream().noneMatch(p->p.id().equals(id))){
            page.block(cells(SURFACE,new int[]{-2,-3,130},text(m.prefs.getProperty("follow.name."+id,id),14,true,FG),
                    small("Сейчас нет в рейтинге Lab"),btn("Отписаться",()->{m.subscribe(id);build(true);})),56);
        }
    }
    void interactive(JPanel item,Port p) {
        item.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        item.setFocusable(true);item.getAccessibleContext().setAccessibleName("Подробнее о "+p.name());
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
        String reason=p.repo()==null?"Нет актуальной ссылки":v==null?"":
                v.kind().equals("blocked")?"Доступ заблокирован":v.kind().equals("missing")?"Ссылка недоступна":"";
        var link=plain(reason.isEmpty()?"GitHub ↗":"—",()->DesktopDetails.browse(this,"https://github.com/"+p.repo()));
        link.setToolTipText(reason.isEmpty()?p.repo():reason);link.setEnabled(reason.isEmpty());
        return link;
    }
    void toggle(Port p){
        if(!m.toggle(p)){note("Для сравнения можно выбрать до четырёх портов");return;}
        if(tab==0){nav();renderList();}else build(true);
    }

    void filters(){
        JPanel box=panel(new GridLayout(4,2,12,10));
        String[] fps={"0","15","20","24","25","28","30","45","60"};
        String[] ram={"0","6","8","10","12","16","24","32"};
        var f=combo(List.of(fps),""+m.minFps,x->{});
        var r=combo(List.of(ram),""+m.vram,x->{});
        var s=combo(List.of(SORTS),SORTS[m.sort],x->{});
        var desc=combo(List.of("По убыванию","По возрастанию"),m.descending?"По убыванию":"По возрастанию",x->{});
        box.add(small("FPS от"));box.add(f);box.add(small("VRAM до, ГБ (0 — любая)"));box.add(r);
        box.add(small("Сортировка"));box.add(s);box.add(small("Порядок"));box.add(desc);
        box.setPreferredSize(new Dimension(400,174));
        if(JOptionPane.showOptionDialog(this,box,"Фильтры",JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE,null,new String[]{"Применить","Отмена"},"Применить")==0){
            m.minFps=Integer.parseInt((String)f.getSelectedItem());m.vram=Integer.parseInt((String)r.getSelectedItem());
            m.sort=s.getSelectedIndex();m.descending=desc.getSelectedIndex()==0;build(true);
        }
    }

    void compare(){
        page.block(row(title("Сравнение"),space(18),small(m.picked.size()+" из 4"),glue(),
                plain("Очистить",()->{m.picked.clear();m.save();build(false);})),38);
        page.gap(13);
        var choices=panel(new GridLayout(0,5,7,7));
        for(Port p:m.data.lab().ports()){
            var b=selected(p.name(),m.picked.contains(p.id()),()->toggle(p));
            b.setToolTipText(p.name());choices.add(b);
        }
        page.block(choices,43*((m.data.lab().ports().size()+4)/5)-7);
        page.gap(20);
        if(m.picked.isEmpty()){page.block(small("Выберите порты выше, чтобы сравнить характеристики."),45);return;}
        compareRow("Показатель",p->plain(p.name(),()->details(p)),true);
        compareLine("Версия",m::label);
        compareLine("Дата релиза",m::released);
        compareLine("Рейтинг Lab",p->num(p.score())+"%");
        compareLine("FPS Lab",p->num(p.fps()));
        for(String v:List.of("AMD","NVIDIA","Intel"))
            compareLine("FPS  ·  "+v,p->num(split(p.vendors(),v)));
        compareLine("Графика",p->percent(p.graphics()));
        compareLine("Запуск",p->percent(p.works()));
        compareLine("Вылеты / ч",DesktopModel::crashes);
        compareLine("Видеопамять",p->mem(p.vram(),p.vramMin()));
        compareLine("ОЗУ",p->mem(p.ram(),p.ramMin()));
        compareLine("Тестировщики",p->""+p.testers());
        FEATURES.keySet().stream().sorted().forEach(k->compareLine(FEATURES.get(k),p->percent(p.features().get(k))));
        compareRow("Исходный код",this::github,false);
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
        page.block(row(title("Мой ПК"),glue(),small("Замеры от "+time(m.data.samples().at()))),40);
        page.gap(12);
        var gpu=options("Выберите видеокарту",m.gpus(),m.gpu.isEmpty()?"Выберите видеокарту":m.gpu,x->{
            m.gpu=x.equals("Выберите видеокарту")?"":x;m.cpu=ANY_CPU;m.ram=ANY_RAM;m.save();build(false);
        });
        var cpu=options(ANY_CPU,m.cpus(),m.cpu,x->{m.cpu=x;m.ram=ANY_RAM;m.save();build(false);});
        var ram=options(ANY_RAM,m.rams(),m.ram,x->{m.ram=x;m.save();build(false);});
        cpu.setEnabled(!m.gpu.isEmpty());ram.setEnabled(!m.gpu.isEmpty());
        var grid=panel(new GridLayout(2,3,14,2));
        for(String name:List.of("Видеокарта","Процессор","Оперативная память"))grid.add(small(name));
        grid.add(gpu);grid.add(cpu);grid.add(ram);page.block(grid,75);
        page.gap(12);
        page.block(small("Медиана замеров в игровом мире за "+m.data.samples().days()+" дн.   •   RT включён   •   1440p → 4K   •   Без генерации кадров"),35);
        var list=m.results();
        if(list.isEmpty()){
            page.block(small(m.gpu.isEmpty()?"Выберите видеокарту. Остальные параметры можно оставить без ограничений.":"Совпадений нет. Попробуйте убрать ограничения по памяти или процессору."),46);
            return;
        }
        int[] cols={-3,113,-1,-1,-1,-2,94};
        page.block(cells(HEADER,cols,small("Порт / Версия"),small("Дата релиза"),small("FPS"),small("1% low"),small("Замеры"),small("Графика Lab"),small("   GitHub")),42);
        for(Result r:list){
            Port p=r.port();
            var item=cells(SURFACE,cols,portName(p,m.label(p)),small(m.released(p)),text(num(r.fps()),16,true,MINT),
                    two(num(r.low()),r.lows()+" отч.",FG),text(""+r.count(),14,true,r.count()<5?GOLD:FG),
                    graph(p.graphics()),github(p));
            interactive(item,p);page.block(item,64);
        }
        page.block(small("Жёлтым выделено меньше пяти замеров. 1% low учитывает только отчёты с этим показателем."),46);
    }
    JComboBox<String> options(String prompt,List<String> values,String value,Consumer<String> action){
        var items=new java.util.ArrayList<String>();items.add(prompt);items.addAll(values);
        return combo(items,value,action);
    }

    void alerts(){
        page.block(title("Обновления"),38);
        updates.showOn(page);
        page.label("Порты");
        page.block(small("Смена версий отслеживается автоматически во время работы приложения. Проверка каждые 30 минут."),40);
        page.label("Новые версии");
        if(m.news.isEmpty())page.block(small("После первой проверки изменений пока нет."),35);
        for(String entry:m.news)page.block(cells(SURFACE,new int[]{-1},text(entry,14,true,MINT)),44);
        page.label("Последняя проверка GitHub");
        int[] widths={-2,-3,-2,-2,90};
        page.block(cells(HEADER,widths,small("Порт"),small("Версия"),small("Дата релиза"),small("Проверено"),small("GitHub")),38);
        for(Port p:m.data.lab().ports()){
            var v=m.data.version(p);
            page.block(cells(SURFACE,widths,text(p.name(),14,true,FG),small(m.label(p)),small(m.released(p)),
                    small(v==null?"—":time(v.checked()*1000)),github(p)),43);
        }
    }
}
