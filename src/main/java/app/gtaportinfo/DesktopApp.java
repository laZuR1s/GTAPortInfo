package app.gtaportinfo;

import static app.gtaportinfo.I18n.tr;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.formdev.flatlaf.FlatDarkLaf;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicBoolean;

@EnableAutoConfiguration
@EnableScheduling
@Import({Store.class, Collector.class})
public class DesktopApp {
    @org.springframework.context.annotation.Bean
    ObjectMapper objectMapper(){ return new ObjectMapper(); }

    public static void main(String[] args) {
        try {
            String app=System.getProperty("jpackage.app-path");
            Path home=app==null?Path.of(".").toAbsolutePath():Path.of(app).getParent();
            Path dir=Path.of(System.getProperty("desktop.data",home.resolve("data").toString())).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            if(UpdateLauncher.launch(dir,args,false))return;
            System.setProperty("desktop.directory",dir.toString().replace('\\','/'));
            var context=new SpringApplicationBuilder(DesktopApp.class).web(WebApplicationType.NONE)
                    .headless(false).run(args);
            var store=context.getBean(Store.class);
            var collector=context.getBean(Collector.class);
            var mapper=context.getBean(ObjectMapper.class);
            var model=new DesktopModel(dir,DesktopModel.Data.load(store,collector,mapper));
            DesktopStyle.loadImages();
            SwingUtilities.invokeLater(()->{
                try {
                    FlatDarkLaf.setup();
                    DesktopStyle.theme();
                    launch(context,model,store,collector,mapper,dir,args);
                }catch(Throwable e){fail(e);}
            });
        } catch(Throwable e){fail(e);}
    }

    static String caption(){return "GTAPortInfo   •   "+I18n.tr("Мониторинг портов GTA VI","GTA VI port monitor");}
    static void launch(ConfigurableApplicationContext context,DesktopModel model,Store store,
                       Collector collector,ObjectMapper mapper,Path dir,String[] args) {
        JFrame frame=new JFrame(caption());
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.setIconImage(DesktopStyle.logo);
        DesktopPanel panel=new DesktopPanel(model,collector::start,collector);
        new WindowFrame(frame,panel);
        Rectangle screen=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        frame.setMinimumSize(new Dimension(Math.min(1020,screen.width),Math.min(610,screen.height)));
        frame.setSize(Math.min(1320,screen.width),Math.min(910,screen.height));
        frame.setLocationRelativeTo(null);
        var refresh=new AtomicBoolean();
        Timer tick=new Timer(850,e->{
            var state=collector.state();
            if(state.equals(model.data.state())||!refresh.compareAndSet(false,true))return;
            Thread.startVirtualThread(()->{
                try {
                    var next=DesktopModel.Data.load(store,collector,mapper);
                    SwingUtilities.invokeLater(()->{
                        try{if(frame.isDisplayable())panel.updated(next);}
                        finally{refresh.set(false);}
                    });
                }catch(Exception ex){refresh.set(false);System.err.println(ex.getMessage());}
            });
        });
        frame.addWindowListener(new WindowAdapter(){
            public void windowClosing(WindowEvent e){
                tick.stop();panel.automatic.stop();
                frame.dispose();
                context.close();
                if(panel.updates.restart && !UpdateLauncher.launch(dir,args,true)){
                    JOptionPane.showMessageDialog(null,tr("Не удалось перезапустить GTAPortInfo. Откройте приложение через ярлык.","Could not restart GTAPortInfo. Open the app from its shortcut."));
                }
                System.exit(0);
            }
        });
        frame.setVisible(true);
        UpdateLauncher.confirm();
        tick.start();
        panel.start();
    }
    static void fail(Throwable ex){
        ex.printStackTrace();
        while(ex.getCause()!=null && ex!=ex.getCause())ex=ex.getCause();
        String msg=String.valueOf(ex.getMessage());
        if(msg.length()>300)msg=msg.substring(0,300);
        JOptionPane.showMessageDialog(null,tr("Не удалось открыть GTAPortInfo. Проверьте, что приложение уже не запущено\n","Could not launch GTAPortInfo. Check whether it is already running\n")
                +tr("и папка доступна для записи.\n\n","and ensure the folder is writable.\n\n")+msg,"GTAPortInfo",JOptionPane.ERROR_MESSAGE);
        System.exit(1);
    }
}
