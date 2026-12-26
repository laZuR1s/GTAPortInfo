package app.gtaportinfo;

import static app.gtaportinfo.I18n.tr;

import java.awt.event.WindowEvent;
import javax.swing.SwingUtilities;
import static app.gtaportinfo.DesktopStyle.*;

final class UpdatePanel {
    private final DesktopPanel parent;
    private String status=tr("Здесь можно проверить и установить новую версию программы.","Check for new versions and install updates here.");
    private AppUpdates.Release offered;
    private boolean busy, ready;
    boolean restart;

    UpdatePanel(DesktopPanel parent){this.parent=parent;}
    void showOn(DesktopStyle.Stack page){
        boolean online=parent.m.data.state().online();
        var action=ready?primary(tr("Перезапустить","Restart"),this::restart):
                offered!=null&&!busy?primary(tr("Обновить до ","Update to ")+offered.version(),this::install):
                btn(busy?tr("Подождите…","Please wait…"):tr("Проверить обновления","Check for updates"),this::check);
        action.setEnabled(!busy && (ready || online));
        page.block(cells(SURFACE,new int[]{-1,240},
                two("GTAPortInfo   ·   "+AppUpdates.CURRENT,
                        online||ready?status:tr("Проверка доступна при запуске в сетевом режиме.","Update checks are available in online mode."),available()?MINT:FG),action),76);
    }
    boolean available(){return offered!=null;}
    private void setStatus(String message,boolean running){
        status=message;busy=running;
        if(parent.tab==3)parent.build(true);
    }
    void check(){
        if(busy||available()||!parent.m.data.state().online())return;
        setStatus(tr("Проверяем последнюю версию на GitHub…","Checking GitHub for a new version…"),true);
        Thread.startVirtualThread(()->{
            try{
                var release=AppUpdates.latest(AppUpdates.CURRENT);
                SwingUtilities.invokeLater(()->offer(release));
            }catch(Exception e){failure(e);}
        });
    }
    void offer(AppUpdates.Release release){
        offered=release;
        if(release==null){setStatus(tr("Установлена последняя доступная версия.","You have the latest version."),false);return;}
        setStatus(tr("Доступна версия ","Version available · ")+release.version()+"  ·  "+Math.ceilDiv(release.size(),1024*1024)
                +tr(" МБ. Настройки и подписки сохранятся."," MB. Settings and subscriptions will be kept."),false);
        if(parent.tab!=3)parent.nav();
    }
    private void install(){
        if(busy||ready||!available()||!parent.m.data.state().online())return;
        var release=offered;
        String version="GTAPortInfo "+release.version();
        setStatus(tr("Загружаем ","Downloading ")+version+tr(" и проверяем контрольную сумму…"," and checking the file…"),true);
        Thread.startVirtualThread(()->{
            try{
                AppUpdates.download(UpdateLauncher.UPDATES,release);
                SwingUtilities.invokeLater(()->{
                    ready=true;
                    setStatus(version+tr(" загружен. Обновление применится при перезапуске."," downloaded. Restart to apply the update."),false);
                    parent.note(tr("Обновление готово. Перезапустите GTAPortInfo.","Update ready. Restart GTAPortInfo."));
                });
            }catch(Exception e){failure(e);}
        });
    }
    private void failure(Exception problem){
        String msg=problem instanceof AppUpdates.RateLimited?tr("GitHub временно ограничил число запросов. Повторите проверку позже.","GitHub rate limit reached. Try again later."):
                problem instanceof AppUpdates.InvalidPackage?tr("Не удалось проверить пакет обновления. Текущая версия сохранена.","Could not verify the update. Your current version has been kept."):
                tr("Обновление недоступно. Проверьте соединение с GitHub и повторите попытку.","Update unavailable. Check your connection to GitHub and try again.");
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
