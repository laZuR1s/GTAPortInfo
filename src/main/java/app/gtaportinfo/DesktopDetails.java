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
import static app.gtaportinfo.I18n.*;

final class DesktopDetails {
    static void browse(Component owner,String url){
        try {
            var uri=URI.create(url);
            if(!Forge.canOpen(uri))
                throw new IllegalArgumentException();
            Desktop.getDesktop().browse(uri);
        } catch(Exception ex){
            JOptionPane.showMessageDialog(owner,tr("Не удалось открыть ссылку в браузере.","Could not open the link in your browser."),"GTAPortInfo",JOptionPane.WARNING_MESSAGE);
        }
    }
    static void open(DesktopPanel parent,Stack body,String title,int height){
        new CardOverlay(parent,body,height).getAccessibleContext().setAccessibleName(title);
    }
    static void method(DesktopPanel parent){
        Stack page=new Stack(24);
        page.block(title(tr("Источники и методика","Sources and methodology")),44);
        page.block(small(tr("Снимок Lab от ","Lab snapshot from ")+time(parent.m.data.lab().at())+tr("     •     Замеры ПК от ","     •     PC samples from ")+time(parent.m.data.samples().at())),30);
        page.label(tr("Данные","Data"));
        page.block(row(btn("PortWatch Lab ↗",()->browse(parent,"https://portwatch-vi.xyz/lab/")),space(8),
            btn(tr("Замеры ПК ↗","PC samples ↗"),()->browse(parent,"https://portwatch-vi.xyz/fps/")),space(8),
            btn(tr("Архив ↗","Archive ↗"),()->browse(parent,"https://github.com/4lwayz/portwatch-vi/blob/main/data/community.json"))),45);
        page.label(tr("Как читать рейтинг","Reading the rankings"));
        for(String s:List.of(
            tr("В рейтинг входят активные играбельные порты с 25 и более тестировщиками в режиме RT.","Ranked ports must be active and playable with at least 25 RT-on testers."),
            tr("Балл Lab учитывает скорость, полноту графики относительно консоли и расход памяти.","Lab scores reflect speed, rendering completeness relative to the console and memory use."),
            tr("FPS Lab — оценка для уровня RTX 4070 и Ryzen 7 7700X. В тестах включена трассировка лучей,","Lab FPS estimates performance on RTX 4070 and Ryzen 7 7700X-class hardware."),
            tr("рендер идёт в 1440p с выводом в 4K. Генерация кадров выключена.","Ray tracing is enabled at 1440p upscaled to 4K. Frame generation is disabled."),
            tr("При выборе AMD или NVIDIA меняются FPS и порядок по FPS. Прочие показатели общие.","AMD and NVIDIA filter FPS and its ordering. Other metrics include all platforms."),
            tr("Прочерк означает отсутствие данных. Доля запусков и вылеты в час оцениваются раздельно.","A dash means unavailable. Launch success and crashes per hour are separate metrics."),
            tr("Проекты без замеров доступны в глобальном поиске. Релизы и коммиты показаны отдельно.","Global search includes projects without samples. Release and commit dates are separate."),
            tr("Интервал обновлений можно изменить в настройках. Без сети доступен последний снимок.","Set the refresh interval in Settings. The last snapshot stays available offline.")))page.block(small(s),23);
        page.label(tr("Управление","Controls"));
        page.block(small(tr("Ctrl + 1…7 — вкладки    •    Ctrl + K — поиск везде    •    F5 — обновить    •    Esc — закрыть","Ctrl + 1…7 — tabs    •    Ctrl + K — global search    •    F5 — refresh    •    Esc — close")),30);
        page.block(small("GTAPortInfo " + AppUpdates.CURRENT + tr("   /   Java 21   /   Локальная база H2","   /   Java 21   /   Local H2 database")),30);
        open(parent,page,tr("GTAPortInfo   •   Справка","GTAPortInfo   •   Help"),660);
    }

    static void show(DesktopPanel parent,Port p){
        var page=body(parent,p);
        open(parent,page,p.name()+"   •   GTAPortInfo",865);
    }

    static Stack body(DesktopPanel parent,Port p){
        DesktopModel m=parent.m;
        Stack page=new Stack(18);
        var toggle=selected(m.picked.contains(p.id())?tr("Убрать из сравнения","Remove from comparison"):tr("Добавить в сравнение","Add to comparison"),
                m.picked.contains(p.id()),()->{});
        toggle.addActionListener(e->{
            if(!m.picked.contains(p.id()) && m.picked.size()>=4){
                JOptionPane.showMessageDialog(toggle,tr("Уже выбрано четыре порта. Уберите один из сравнения.","Four ports already selected. Remove a port first."));return;
            }
            parent.toggle(p);
            toggle.setText(m.picked.contains(p.id())?tr("Убрать из сравнения","Remove from comparison"):tr("Добавить в сравнение","Add to comparison"));
        });
        page.block(row(title(p.name()),glue(),parent.followButton(p),space(8),toggle,space(10),parent.github(p)),43);
        Version v=m.data.version(p);
        if(Forge.of(p.repo())!=null){
            page.block(row(small(tr("Последний коммит   ","Latest commit   ")+(v==null||v.commitAt()==null?"—":time(v.commitAt()*1000))),
                    glue(),btn(tr("История изменений","Changelog"),()->{
                        if(parent.getRootPane().getGlassPane() instanceof CardOverlay overlay)overlay.dismiss();
                        parent.catalog.open(p.repo());
                    })),42);
        }
        if(v!=null&&v.link()!=null){
            page.block(row(plain(m.label(p)+"  ↗",()->browse(parent,v.link())),space(12),
                    small(tr("Дата релиза   ","Released   ")+m.released(p)),space(18),small(tr("Проверка   ","Checked   ")+time(v.checked()*1000)),glue()),36);
        }else page.block(small(v!=null&&"blocked".equals(v.kind())?tr("Доступ к репозиторию закрыт.","Repository access blocked."):tr("Данные о релизе недоступны.","No release information available.")),34);
        page.block(small(tr("Замеры от ","Samples from ")+time(m.data.lab().at())+tr(" по всему проекту. Точные версии в отчётах не указаны."," cover the project. Exact builds are not specified.")),28);
        page.gap(10);
        var stats=panel(new GridLayout(3,3,7,7));
        stats.add(stat(tr("Оценка Lab","Lab score"),num(p.score())+"%",PINK));
        stats.add(stat("FPS Lab",num(p.fps()),MINT));
        stats.add(stat(tr("Графика","Graphics"),percent(p.graphics()),PURPLE));
        stats.add(stat(tr("Успешный запуск","Successful launch"),percent(p.works()),FG));
        stats.add(stat(tr("Вылеты / ч","Crashes / h"),crashes(p),FG));
        stats.add(stat(tr("Тестировщики","Testers"),""+p.testers(),FG));
        stats.add(stat(tr("Расход ОЗУ","RAM usage"),mem(p.ram(),p.ramMin()),FG));
        stats.add(stat(tr("Видеопамять","VRAM"),mem(p.vram(),p.vramMin()),FG));
        stats.add(stat(tr("Диапазон FPS","FPS range"),p.range().size()==2?num(p.range().get(0))+" – "+num(p.range().get(1)):"—",FG));
        page.block(stats,211);
        page.label(tr("Динамика FPS","FPS history"));
        List<Point> history=m.data.history().getOrDefault(p.id(),List.of());
        if(history.size()<2)page.block(small(tr("Пока один замер. График появится после следующего снимка.","Only one sample so far. The chart will appear with the next snapshot.")),36);
        else {
            var trend=new Trend(history);
            var legend=small(trend.caption());
            var delta=history.getLast().fps()-history.getFirst().fps();
            page.block(row(legend,glue(),text((delta>0?"+":"")+num(delta)+tr(" FPS за период"," FPS over period"),14,true,delta<0?GOLD:MINT)),29);
            page.block(trend,108);
            var slider=new JSlider(0,history.size()-1,history.size()-1);
            slider.addChangeListener(e->{trend.index=slider.getValue();legend.setText(trend.caption());trend.repaint();});
            page.block(slider,24);
            page.block(row(small(time(history.getFirst().at())),glue(),small(time(history.getLast().at()))),26);
        }
        page.label(tr("Платформы","Platforms"));
        int[] widths={-2,-1,-1};
        for(var map:List.of(p.vendors(),p.systems())){
            map.forEach((name,s)->page.block(cells(SURFACE,widths,text(name,14,true,FG),small(s.reports()+tr(" отч."," reports")),
                    text(num(s.fps())+" FPS",14,true,MINT)),37));
        }
        page.label(tr("Качество графики","Graphics quality"));
        p.features().forEach((key,value)->page.block(cells(SURFACE,new int[]{200,-1},
                small(feature(key)),graph(value)),33));
        if(p.features().isEmpty())page.block(small(tr("Нет разбивки по элементам графики.","No breakdown available.")),30);
        page.block(small(tr("Отчётов — ","Reports — ")+p.reports()+tr("     •     С подтверждением — ","     •     With evidence — ")+p.evidence()),42);
        return page;
    }
    static JPanel stat(String title,String value,Color color){
        var block=sheetPanel(new GridLayout(2,1),HEADER,20);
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
                    (sample.release()==null?"":tr("    ·    Версия на дату замера — ","    ·    Version on this date — ")+sample.release());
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
