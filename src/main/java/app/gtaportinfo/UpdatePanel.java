package app.gtaportinfo;

import java.awt.event.WindowEvent;
import java.util.Arrays;
import javax.swing.*;
import static app.gtaportinfo.DesktopStyle.*;

final class UpdatePanel {
    private final DesktopPanel parent;
    private String status="Новые версии программы можно установить здесь без повторной загрузки установщика.";
    private boolean busy, ready;
    boolean restart;

    UpdatePanel(DesktopPanel parent){this.parent=parent;}
    void showOn(DesktopStyle.Stack page){
        boolean online=parent.m.data.state().online();
        var action=ready?primary("Перезапустить",this::restart):btn(busy?"Подождите…":"Проверить обновления",this::check);
        action.setEnabled(!busy && (ready || online));
        page.block(cells(SURFACE,new int[]{-1,240},
                two("GTAPortInfo   ·   "+AppUpdates.CURRENT,
                        online||ready?status:"Проверка доступна при запуске в сетевом режиме.",ready?MINT:FG),action),76);
    }
    private void setStatus(String message,boolean running){
        status=message;busy=running;
        if(parent.tab==3)parent.build(true);
    }
    private void check(){
        if(busy)return;
        String token=System.getenv("GTAPORTINFO_UPDATE_TOKEN");
        if(token==null||token.isBlank())token=System.getenv("GITHUB_TOKEN");
        check(token==null?"":token.strip(),true);
    }
    private void check(String token,boolean ask){
        setStatus("Проверяем последнюю версию на GitHub…",true);
        Thread.startVirtualThread(()->{
            try{
                var release=AppUpdates.latest(token,AppUpdates.CURRENT);
                SwingUtilities.invokeLater(()->offer(release,token));
            }catch(AppUpdates.AccessDenied e){
                SwingUtilities.invokeLater(()->{
                    setStatus("Проверьте доступ к приватному репозиторию laZuR1s/GTAPortInfo.",false);
                    if(ask && parent.tab==3 && parent.isShowing())login();
                });
            }catch(Exception e){failure(e);}
        });
    }
    private void login(){
        var password=new JPasswordField(32);
        Object[] message={"Для обновлений нужен доступ к приватному репозиторию laZuR1s/GTAPortInfo.",
                "Введите токен GitHub с правом чтения Contents. Приложение его не сохранит.",password};
        int result=JOptionPane.showOptionDialog(parent,message,"Доступ к обновлениям",JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE,null,new String[]{"Проверить","Отмена"},"Проверить");
        char[] input=password.getPassword();
        password.setText("");
        try{
            if(result==0 && input.length>0)check(new String(input).strip(),false);
        }finally{Arrays.fill(input,'\0');}
    }
    private void offer(AppUpdates.Release release,String token){
        if(release==null){setStatus("Установлена последняя доступная версия.",false);return;}
        String version="GTAPortInfo "+release.version();
        setStatus("Доступна версия "+release.version()+".",false);
        if(!parent.isShowing() || parent.tab!=3)return;
        int choice=JOptionPane.showOptionDialog(parent,
                "Загрузить "+version+" ("+Math.ceilDiv(release.size(),1024*1024)+" МБ)?\n"
                +"После перезапуска сохранятся настройки, подписки и история.",
                "Обновление GTAPortInfo",JOptionPane.DEFAULT_OPTION,JOptionPane.QUESTION_MESSAGE,null,
                new String[]{"Загрузить и установить","Позже"},"Загрузить и установить");
        if(choice!=0)return;
        setStatus("Загружаем "+version+" и проверяем контрольную сумму…",true);
        Thread.startVirtualThread(()->{
            try{
                AppUpdates.download(UpdateLauncher.UPDATES,release,token);
                SwingUtilities.invokeLater(()->{
                    ready=true;
                    setStatus(version+" готова к запуску. Обновление применится при перезапуске.",false);
                    parent.note("Обновление готово. Перезапустите GTAPortInfo.");
                });
            }catch(Exception e){failure(e);}
        });
    }
    private void failure(Exception problem){
        String msg=problem instanceof AppUpdates.InvalidPackage?"Не удалось проверить пакет обновления. Текущая версия сохранена.":
                "Обновление недоступно. Проверьте соединение, доступ к GitHub и права записи.";
        SwingUtilities.invokeLater(()->setStatus(msg,false));
    }
    private void restart(){
        restart=true;
        var frame=parent.window();
        frame.dispatchEvent(new WindowEvent(frame,WindowEvent.WINDOW_CLOSING));
    }
}
