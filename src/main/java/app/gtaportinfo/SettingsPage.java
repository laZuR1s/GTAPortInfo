package app.gtaportinfo;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import static app.gtaportinfo.DesktopStyle.*;
import static app.gtaportinfo.I18n.*;
import app.gtaportinfo.DesktopStyle.Stack;

final class SettingsPage {
    final DesktopPanel view;
    final DesktopModel m;
    final Stack page;
    PcDetector detected;
    boolean detecting, attempted;
    String pcStatus="";
    SettingsPage(DesktopPanel v){view=v;m=v.m;page=v.page;}

    void build(){
        page.block(row(title(tr("Настройки","Settings")),glue(),small("GTAPortInfo  ·  "+AppUpdates.CURRENT)),40);
        page.label(tr("Основные","General"));
        var language=combo(List.of("Русский","English"),english?"English":"Русский",choice->{
            use("English".equals(choice));m.setting("english",english);pcStatus="";view.message="";
            if(view.window()!=null)view.window().setTitle(DesktopApp.caption());
            view.build(true);
        });
        property(tr("Язык","Language"),tr("Интерфейс меняется сразу. Тексты релизов остаются на языке автора.",
                "Changes immediately. Release notes stay in their original language."),language);
        var rate=combo(List.of(15,30,60,120).stream().map(x->x+tr(" мин"," min")).toList(),
                view.interval()+tr(" мин"," min"),v->{
                    m.setting("interval",Integer.parseInt(v.split(" ")[0]));view.configure();
                });
        property(tr("Обновление данных","Refresh interval"),tr("Статистика PortWatch и версии проектов, пока окно открыто.",
                "PortWatch stats and project versions while the app is open."),rate);
        page.label(tr("Внешний вид","Appearance"));
        var level=new JSlider(0,100,glass);
        level.setOpaque(false);
        var value=small(glass+"%");
        level.addChangeListener(e->{
            glass=level.getValue();value.setText(glass+"%");view.repaint();
            if(!level.getValueIsAdjusting())m.setting("glass",glass);
        });
        property(tr("Прозрачность панелей","Panel transparency"),tr("Liquid Glass   ·   0% для плотного фона. Текст всегда остаётся непрозрачным.",
                "Liquid Glass   ·   Set to 0% for a solid background. Text stays opaque."),row(level,space(6),value));
        page.label(tr("Мой ПК","My PC"));
        property(tr("Автоопределение ПК","Auto-detect PC"),tr("При первом открытии «Мой ПК». Характеристики остаются на устройстве.",
                "Detect on first visit to My PC. Your hardware details stay on this device."),toggle("autoPc",true));
        page.label(tr("Источники","Sources"));
        page.block(small(tr("Выберите сервисы для поиска и проверки версий. Сохранённые данные останутся на ПК.",
                "Select sources for online search and version checks. Cached data stays on this PC.")),34);
        var sites=panel(new GridLayout(1,Forge.values().length,7,0));
        for(var f:Forge.values()){
            var sw=selected(f.label,m.enabled(f),()->{
                m.setting("source."+f.name(),!m.enabled(f));view.configure();
                view.catalog.source=null;view.catalog.generation++;view.catalog.remote.clear();view.catalog.pending=0;
                view.build(true);
            });
            sw.setToolTipText(f.host);sites.add(sw);
        }
        page.block(sites,42);
        page.label(tr("Обновления","Updates"));
        property(tr("Проверять GTAPortInfo при запуске","Check GTAPortInfo on startup"),
                tr("Загрузка только по нажатию кнопки.","Downloads start only when you click Update."),toggle("checkApp",true));
        page.label(tr("О приложении","About"));
        property("GTAPortInfo  "+AppUpdates.CURRENT,"Java 21    ·    PortWatch Lab    ·    Windows x64",
                btn(tr("Источники и методика","Sources and methodology"),()->DesktopDetails.method(view)));
    }
    void property(String caption,String hint,JComponent action){
        page.block(cells(SURFACE,new int[]{-1,254},two(caption,hint,FG),action),65);page.gap(5);
    }
    JButton toggle(String key,boolean def){
        var enabled=m.option(key,def);
        return selected(enabled?tr("Включено","On"):tr("Выключено","Off"),enabled,()->{
            m.setting(key,!enabled);view.build(true);
        });
    }
    void pc(){
        var action=btn(detecting?tr("Определяем…","Detecting…"):tr("Определить мой ПК","Detect my PC"),this::detect);
        action.setEnabled(!detecting);
        String gpu=detected==null?tr("Видеокарта, процессор и ОЗУ","GPU, processor and memory"):String.join("  /  ",detected.gpu());
        String details=detected==null?tr("Автоподбор выполняется локально. Фильтры можно менять вручную.",
                "Detection runs locally. You can change the filters manually."):detected.cpu()+"    ·    "+detected.ram()+unit();
        property(gpu,details,action);
        if(!pcStatus.isBlank())page.block(small(pcStatus),36);
        if(!attempted&&m.option("autoPc",true)&&m.gpu.isBlank()&&view.isShowing())
            SwingUtilities.invokeLater(()->{if(!attempted&&view.tab==2)detect();});
    }
    void detect(){
        if(detecting)return;
        detecting=true;attempted=true;pcStatus="";view.build(true);
        String before=m.gpu+"|"+m.cpu+"|"+m.ram;
        Thread.startVirtualThread(()->{
            PcDetector pc;
            try{pc=PcDetector.detect();}catch(Exception e){pc=null;}
            var result=pc;
            SwingUtilities.invokeLater(()->{
                detecting=false;detected=result;
                if(result==null)pcStatus=tr("Не удалось определить ПК. Выберите компоненты вручную.",
                    "Detection failed. Choose your hardware manually.");
                else if(!before.equals(m.gpu+"|"+m.cpu+"|"+m.ram))pcStatus=tr("Ручной выбор сохранён.","Your manual selection was kept.");
                else if(!result.apply(m))pcStatus=tr("В выборке нет такой видеокарты. Выберите модель вручную.",
                    "No samples for this GPU. Select a model manually.");
                else pcStatus=tr("Подставлены совпавшие компоненты. Для остальных фильтр снят.",
                    "Matched components selected. Unmatched filters are unrestricted.");
                if(view.tab==2)view.build(true);
            });
        });
    }
}
