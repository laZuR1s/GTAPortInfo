package app.gtaportinfo;

import java.awt.event.WindowEvent;
import javax.swing.SwingUtilities;
import static app.gtaportinfo.DesktopStyle.*;

final class UpdatePanel {
    private final DesktopPanel parent;
    private String status="Здесь можно проверить и установить новую версию программы.";
    private AppUpdates.Release offered;
    private boolean busy, ready;
    boolean restart;

    UpdatePanel(DesktopPanel parent){this.parent=parent;}
    void showOn(DesktopStyle.Stack page){
        boolean online=parent.m.data.state().online();
        var action=ready?primary("Перезапустить",this::restart):
                offered!=null&&!busy?primary("Обновить до "+offered.version(),this::install):
                btn(busy?"Подождите…":"Проверить обновления",this::check);
        action.setEnabled(!busy && (ready || online));
        page.block(cells(SURFACE,new int[]{-1,240},
                two("GTAPortInfo   ·   "+AppUpdates.CURRENT,
                        online||ready?status:"Проверка доступна при запуске в сетевом режиме.",available()?MINT:FG),action),76);
    }
    boolean available(){return offered!=null;}
    private void setStatus(String message,boolean running){
        status=message;busy=running;
        if(parent.tab==3)parent.build(true);
    }
    void check(){
        if(busy||available()||!parent.m.data.state().online())return;
        setStatus("Проверяем последнюю версию на GitHub…",true);
        Thread.startVirtualThread(()->{
            try{
                var release=AppUpdates.latest(AppUpdates.CURRENT);
                SwingUtilities.invokeLater(()->offer(release));
            }catch(Exception e){failure(e);}
        });
    }
    void offer(AppUpdates.Release release){
        offered=release;
        if(release==null){setStatus("Установлена последняя доступная версия.",false);return;}
        setStatus("Доступна версия "+release.version()+"  ·  "+Math.ceilDiv(release.size(),1024*1024)
                +" МБ. Настройки и подписки сохранятся.",false);
        if(parent.tab!=3)parent.nav();
    }
    private void install(){
        if(busy||ready||!available()||!parent.m.data.state().online())return;
        var release=offered;
        String version="GTAPortInfo "+release.version();
        setStatus("Загружаем "+version+" и проверяем контрольную сумму…",true);
        Thread.startVirtualThread(()->{
            try{
                AppUpdates.download(UpdateLauncher.UPDATES,release);
                SwingUtilities.invokeLater(()->{
                    ready=true;
                    setStatus(version+" загружен. Обновление применится при перезапуске.",false);
                    parent.note("Обновление готово. Перезапустите GTAPortInfo.");
                });
            }catch(Exception e){failure(e);}
        });
    }
    private void failure(Exception problem){
        String msg=problem instanceof AppUpdates.RateLimited?"GitHub временно ограничил число запросов. Повторите проверку позже.":
                problem instanceof AppUpdates.InvalidPackage?"Не удалось проверить пакет обновления. Текущая версия сохранена.":
                "Обновление недоступно. Проверьте соединение с GitHub и повторите попытку.";
        SwingUtilities.invokeLater(()->{
            offered=null;
            setStatus(msg,false);
            if(parent.tab!=3)parent.nav();
        });
    }
    private void restart(){
        restart=true;
        var frame=parent.window();
        frame.dispatchEvent(new WindowEvent(frame,WindowEvent.WINDOW_CLOSING));
    }
}
