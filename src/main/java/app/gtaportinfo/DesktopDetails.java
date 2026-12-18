package app.gtaportinfo;

import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Path2D;
import java.net.URI;
import java.util.List;
import javax.swing.*;
import static app.gtaportinfo.DesktopStyle.*;
import static app.gtaportinfo.DesktopModel.*;
import static app.gtaportinfo.Lab.*;
import app.gtaportinfo.Lab.Point;

final class DesktopDetails {
    static void browse(Component owner,String url){
        try {
            var uri=URI.create(url);
            if(!"https".equals(uri.getScheme()) || !List.of("github.com","portwatch-vi.xyz").contains(uri.getHost()))
                throw new IllegalArgumentException();
            Desktop.getDesktop().browse(uri);
        } catch(Exception ex){
            JOptionPane.showMessageDialog(owner,"Не удалось открыть ссылку в браузере.","GTAPortInfo",JOptionPane.WARNING_MESSAGE);
        }
    }
    static void open(DesktopPanel parent,Stack body,String title,int height){
        JDialog dialog=new JDialog(SwingUtilities.getWindowAncestor(parent),title,Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        dialog.setIconImage(logo);
        body.block(row(glue(),btn("Закрыть",dialog::dispose)),50);
        dialog.setContentPane(scroll(body));
        dialog.getRootPane().registerKeyboardAction(e->dialog.dispose(),KeyStroke.getKeyStroke("ESCAPE"),JComponent.WHEN_IN_FOCUSED_WINDOW);
        dialog.setSize(Math.min(794,parent.getWidth()-30),Math.min(height,parent.getHeight()-18));
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }
    static void method(DesktopPanel parent){
        Stack page=new Stack(24);
        page.block(title("Источники и методика"),44);
        page.block(small("Снимок Lab от "+time(parent.m.data.lab().at())+"     •     Замеры ПК от "+time(parent.m.data.samples().at())),30);
        page.label("Данные");
        page.block(row(btn("PortWatch Lab ↗",()->browse(parent,"https://portwatch-vi.xyz/lab/")),space(8),
            btn("Замеры ПК ↗",()->browse(parent,"https://portwatch-vi.xyz/fps/")),space(8),
            btn("Архив ↗",()->browse(parent,"https://github.com/4lwayz/portwatch-vi/blob/main/data/community.json"))),45);
        page.label("Как читать рейтинг");
        for(String s:List.of(
            "В рейтинг входят активные играбельные порты с 25 и более тестировщиками в режиме RT.",
            "Балл Lab учитывает скорость, полноту графики относительно консоли и расход памяти.",
            "FPS Lab — оценка для уровня RTX 4070 и Ryzen 7 7700X. В тестах включена трассировка лучей,",
            "рендер идёт в 1440p с выводом в 4K. Генерация кадров выключена.",
            "При выборе AMD или NVIDIA меняются FPS и порядок по FPS. Прочие показатели общие.",
            "Прочерк означает отсутствие данных. Доля запусков и вылеты в час оцениваются раздельно.",
            "Сборщик ищет релиз на GitHub, затем тег или коммит. Замеры могут охватывать разные версии.",
            "Интернет нужен для обновления каждые 30 минут. При сбое доступен сохранённый снимок."))page.block(small(s),23);
        page.label("Управление");
        page.block(small("Ctrl + 1…4 — вкладки     •     Ctrl + F — поиск     •     F5 — обновить     •     Esc — закрыть карточку"),30);
        String version = DesktopApp.class.getPackage().getImplementationVersion();
        page.block(small("GTAPortInfo Desktop " + (version == null ? "1.0.0" : version) + "   /   Java 21   /   Локальная база H2"),30);
        open(parent,page,"GTAPortInfo   •   Справка",660);
    }

    static void show(DesktopPanel parent,Port p){
        var page=body(parent,p);
        open(parent,page,p.name()+"   •   GTAPortInfo",865);
    }

    static Stack body(DesktopPanel parent,Port p){
        DesktopModel m=parent.m;
        Stack page=new Stack(24);
        var toggle=selected(m.picked.contains(p.id())?"Убрать из сравнения":"Добавить к сравнению",
                m.picked.contains(p.id()),()->{});
        toggle.addActionListener(e->{
            if(!m.picked.contains(p.id()) && m.picked.size()>=4){
                JOptionPane.showMessageDialog(toggle,"Уже выбрано четыре порта. Уберите один из сравнения.");return;
            }
            parent.toggle(p);
            toggle.setText(m.picked.contains(p.id())?"Убрать из сравнения":"Добавить к сравнению");
        });
        page.block(row(title(p.name()),glue(),toggle,space(12),parent.github(p)),43);
        Version v=m.data.version(p);
        if(v!=null&&v.link()!=null){
            page.block(row(plain(m.label(p)+"  ↗",()->browse(parent,v.link())),space(12),
                    small("GitHub проверен "+time(v.checked()*1000)),glue()),36);
        }else page.block(small(v!=null&&"blocked".equals(v.kind())?"GitHub закрыл доступ к репозиторию.":"Актуальный релиз GitHub недоступен."),34);
        page.block(small("Статистика по проекту от "+time(m.data.lab().at())+". Точные версии в отчётах не указаны."),28);
        page.gap(10);
        var stats=panel(new GridLayout(3,3,7,7));
        stats.add(stat("Оценка Lab",num(p.score())+"%",PINK));
        stats.add(stat("FPS Lab",num(p.fps()),MINT));
        stats.add(stat("Графика",percent(p.graphics()),PURPLE));
        stats.add(stat("Успешный запуск",percent(p.works()),FG));
        stats.add(stat("Вылеты / ч",crashes(p),FG));
        stats.add(stat("Тестировщики",""+p.testers(),FG));
        stats.add(stat("Расход ОЗУ",mem(p.ram(),p.ramMin()),FG));
        stats.add(stat("Видеопамять",mem(p.vram(),p.vramMin()),FG));
        stats.add(stat("Диапазон FPS",p.range().size()==2?num(p.range().get(0))+" – "+num(p.range().get(1)):"—",FG));
        page.block(stats,211);
        page.label("Динамика FPS");
        List<Point> history=m.data.history().getOrDefault(p.id(),List.of());
        if(history.size()<2)page.block(small("Пока один замер. График появится после следующего снимка."),36);
        else {
            var trend=new Trend(history);
            var legend=small(trend.caption());
            var delta=history.getLast().fps()-history.getFirst().fps();
            page.block(row(legend,glue(),text((delta>0?"+":"")+num(delta)+" FPS за период",14,true,delta<0?GOLD:MINT)),29);
            page.block(trend,108);
            var slider=new JSlider(0,history.size()-1,history.size()-1);
            slider.addChangeListener(e->{trend.index=slider.getValue();legend.setText(trend.caption());trend.repaint();});
            page.block(slider,24);
            page.block(row(small(time(history.getFirst().at())),glue(),small(time(history.getLast().at()))),26);
        }
        page.label("Платформы");
        int[] widths={-2,-1,-1};
        for(var map:List.of(p.vendors(),p.systems())){
            map.forEach((name,s)->page.block(cells(SURFACE,widths,text(name,14,true,FG),small(s.reports()+" отч."),
                    text(num(s.fps())+" FPS",14,true,MINT)),37));
        }
        page.label("Качество графики");
        p.features().forEach((key,value)->page.block(cells(SURFACE,new int[]{200,-1},
                small(FEATURES.getOrDefault(key,key)),graph(value)),33));
        if(p.features().isEmpty())page.block(small("Нет разбивки по элементам графики."),30);
        page.block(small("Отчётов — "+p.reports()+"     •     С подтверждением — "+p.evidence()),42);
        return page;
    }
    static JPanel stat(String title,String value,Color color){
        var block=panel(new GridLayout(2,1));
        block.setOpaque(true);block.setBackground(HEADER);
        block.setBorder(BorderFactory.createEmptyBorder(8,14,8,10));
        block.add(small(title));block.add(text(value,17,true,color));
        return block;
    }

    static class Trend extends JComponent {
        final List<Point> points;
        int index;
        Trend(List<Point> points){this.points=points;index=points.size()-1;}
        String caption(){
            var sample=points.get(index);
            return time(sample.at())+"    ·    "+num(sample.fps())+" FPS"+
                    (sample.release()==null?"":"    ·    На GitHub к этой дате — "+sample.release());
        }
        protected void paintComponent(Graphics original){
            Graphics2D g=(Graphics2D)original.create();smooth(g);
            int w=getWidth(),h=getHeight();
            double min=points.stream().mapToDouble(Point::fps).min().orElse(0)-1;
            double max=points.stream().mapToDouble(Point::fps).max().orElse(0)+1;
            var path=new Path2D.Double();
            int sx=0,sy=0;
            g.setColor(LINE);
            for(int y:new int[]{10,h/2,h-10})g.drawLine(8,y,w-8,y);
            for(int i=0;i<points.size();i++){
                var p=points.get(i);
                double x=8+(w-16)*(double)(p.at()-points.getFirst().at())/(points.getLast().at()-points.getFirst().at());
                double y=10+(h-20)*(max-p.fps())/(max-min);
                if(i==0)path.moveTo(x,y);else path.lineTo(x,y);
                if(i==index){sx=(int)x;sy=(int)y;}
            }
            g.setPaint(PINK);g.setStroke(new BasicStroke(2.7f));g.draw(path);
            path.lineTo(w-8,h);path.lineTo(8,h);path.closePath();
            g.setPaint(new GradientPaint(0,0,new Color(241,101,153,97),0,h,new Color(243,91,154,0)));g.fill(path);
            g.setColor(FG);g.fillOval(sx-5,sy-5,10,10);g.dispose();
        }
    }
}
