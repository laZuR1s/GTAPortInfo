package app.gtaportinfo;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

record PcDetector(List<String> gpu,String cpu,int ram) {
    // Only device model names and the installed memory total leave the child process.
    private static final String QUERY="""
        [Console]::OutputEncoding=[Text.UTF8Encoding]::new($false)
        $ErrorActionPreference='SilentlyContinue'
        $g=@(Get-CimInstance Win32_VideoController | ForEach-Object {$_.Name})
        $c=(Get-CimInstance Win32_Processor | Select-Object -First 1).Name
        $r=(Get-CimInstance Win32_PhysicalMemory | Measure-Object -Sum -Property Capacity).Sum
        if(!$r){$r=(Get-CimInstance Win32_ComputerSystem).TotalPhysicalMemory}
        @{gpu=$g;cpu=[string]$c;ram=[int][math]::Round($r/1GB)}|ConvertTo-Json -Compress
        """;
    static PcDetector detect()throws IOException,InterruptedException {
        if(!System.getProperty("os.name","").startsWith("Windows"))throw new IOException("Windows only");
        String exe=Path.of(System.getenv("SystemRoot"),"System32","WindowsPowerShell","v1.0","powershell.exe").toString();
        var p=new ProcessBuilder(exe,"-NoProfile","-NonInteractive","-WindowStyle","Hidden","-Command",QUERY)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try{
            if(!p.waitFor(16,TimeUnit.SECONDS)||p.exitValue()!=0)throw new IOException("CIM unavailable");
            try(var in=p.getInputStream()){
                var pc=new ObjectMapper().readValue(in,PcDetector.class);
                if(pc.gpu()==null||pc.cpu()==null||pc.gpu().isEmpty()&&pc.ram()==0&&pc.cpu().isBlank())throw new IOException();
                return pc;
            }
        }finally{if(p.isAlive())p.destroyForcibly();}
    }
    static String normalized(String raw){
        return raw.toLowerCase(Locale.ROOT).replaceAll("\\((r|tm)\\)|®|™","")
            .replaceAll("@.*|\\s+\\d+-core.*|\\s+with radeon.*|\\s+processor.*","")
            .replaceAll("\\b(\\d+th gen|amd|nvidia|geforce|radeon|intel|core|cpu|gpu|graphics)\\b","")
            .replaceAll("[^a-z0-9]","");
    }
    static Optional<String> match(String raw,List<String> options){
        String model=normalized(raw);
        if(model.isEmpty())return Optional.empty();
        return options.stream().filter(s->normalized(s).equals(model)).findFirst();
    }
    boolean apply(DesktopModel m){
        var cards=m.gpus();
        var matched=gpu.stream().map(s->match(s,cards)).flatMap(Optional::stream).findFirst();
        if(matched.isEmpty())return false;
        m.gpu=matched.get();
        m.cpu=match(cpu,m.cpus()).orElse(DesktopModel.ANY_CPU);
        m.ram=m.rams().contains(ram+" ГБ")?ram+" ГБ":DesktopModel.ANY_RAM;
        m.save();
        return true;
    }
}
