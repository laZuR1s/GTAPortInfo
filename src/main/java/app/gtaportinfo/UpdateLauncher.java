package app.gtaportinfo;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import org.springframework.boot.system.ApplicationHome;
import static java.nio.file.StandardCopyOption.*;

final class UpdateLauncher {
    private static final String ROOT="desktop.install";
    static final Path HOME=home();
    static final Path UPDATES=HOME.resolve("updates");

    private static Path home(){
        String parent=System.getProperty(ROOT);
        if(parent!=null)return Path.of(parent);
        String app=System.getProperty("jpackage.app-path");
        return app!=null?Path.of(app).getParent():new ApplicationHome(DesktopApp.class).getDir().toPath().toAbsolutePath();
    }
    // The original launcher stays installed. A failed trial falls back to the last working build on next start.
    static boolean launch(Path data,String[] args,boolean restart){
        if(!restart && System.getProperty(ROOT)!=null)return false;
        for(String marker:List.of("pending.json","active.json")){
            try {
                var build=AppUpdates.read(UPDATES,marker,AppUpdates.CURRENT);
                if(build==null)continue;
                Path bin=Path.of(System.getProperty("java.home"),"bin");
                Path java=bin.resolve(Files.exists(bin.resolve("javaw.exe"))?"javaw.exe":"java");
                var command=new ArrayList<>(List.of(java.toString(),"-Djava.awt.headless=false",
                        "-Dfile.encoding=UTF-8","-Dawt.useSystemAAFontSettings=on",
                        "-Ddesktop.data="+data,"-D"+ROOT+"="+HOME));
                if(marker.equals("pending.json")){
                    Files.move(UPDATES.resolve(marker),UPDATES.resolve("trial.json"),ATOMIC_MOVE,REPLACE_EXISTING);
                    command.add("-Ddesktop.trial=true");
                }
                command.add("-jar");
                command.add(UPDATES.resolve(build.filename()).toString());
                command.addAll(List.of(args));
                new ProcessBuilder(command).start();
                return true;
            }catch(IOException|RuntimeException ex){
                System.err.println("Cannot start "+marker+" ("+ex.getClass().getSimpleName()+")");
            }
        }
        return false;
    }
    static void confirm(){
        if(!Boolean.getBoolean("desktop.trial"))return;
        try{
            Files.move(UPDATES.resolve("trial.json"),UPDATES.resolve("active.json"),ATOMIC_MOVE,REPLACE_EXISTING);
        }catch(IOException e){System.err.println("Cannot activate update");}
    }
}
