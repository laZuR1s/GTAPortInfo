package app.gtaportinfo;

import com.formdev.flatlaf.FlatDarkLaf;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.swing.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import static org.junit.jupiter.api.Assertions.*;
import static app.gtaportinfo.DesktopModel.*;

@SpringBootTest(classes=DesktopApp.class,webEnvironment=SpringBootTest.WebEnvironment.NONE,
    properties={"app.online=false","spring.datasource.url=jdbc:h2:mem:desktop;MODE=PostgreSQL"})
class DesktopTest {
    @Autowired Store store;
    @Autowired Collector collector;
    @Autowired ObjectMapper mapper;
    @TempDir Path dir;
    DesktopModel model;

    @BeforeEach void setup() throws Exception {
        model=new DesktopModel(dir,DesktopModel.Data.load(store,collector,mapper));
    }
    @Test void nativeOnly(){
        assertThrows(ClassNotFoundException.class,()->Class.forName("org.apache.catalina.startup.Tomcat"));
        assertThrows(ClassNotFoundException.class,()->Class.forName("org.springframework.web.servlet.DispatcherServlet"));
        assertFalse(collector.start());
        assertEquals(11,model.ranking().size());
        assertEquals(2,model.data.history().get("vodka").size());
    }
    @Test void hardwareAndOrdering(){
        model.gpu="RTX 4070";
        assertEquals(8,model.results().size());
        assertEquals(29,model.results().getFirst().fps());
        model.vendor="AMD"; model.sort=1;
        assertEquals(31.7,model.fps(model.ranking().getFirst()));
        model.minFps=30;model.vram=12;
        assertTrue(model.ranking().stream().allMatch(p->p.vram()<=12&&model.fps(p)>=30));
        model.query="not-a-port";assertTrue(model.ranking().isEmpty());
    }
    @Test void persistentSettingsAndAlerts() throws Exception {
        model.gpu="RTX 4070";
        for(int i=0;i<4;i++)assertTrue(model.toggle(model.ranking().get(i)));
        assertFalse(model.toggle(model.ranking().get(4)));
        var d=model.data;
        var versions=new HashMap<>(d.versions());
        String repo=model.ranking().getFirst().repo();
        var v=versions.get(repo);
        versions.put(repo,new Lab.Version(repo,"updated","release",null,v.checked()+1));
        var next=new Data(d.lab(),d.samples(),versions,d.history(),d.state());
        model.accept(next);
        model.accept(next);
        var restored=new DesktopModel(dir,next);
        assertEquals(1,restored.news.size());assertTrue(restored.unread);
        assertEquals(4,restored.picked.size());assertEquals("RTX 4070",restored.gpu);
    }
    @Test void navigationAndCharts() throws Exception {
        DesktopStyle.loadImages();
        SwingUtilities.invokeAndWait(()->{
            FlatDarkLaf.setup(); DesktopStyle.theme();
            DesktopPanel view=new DesktopPanel(model,()->false);
            render(view,1270,825,"rating");
            render(view,966,623,"compact");
            view.search.setText("vodka");
            assertEquals(2,model.ranking().size());
            view.search.setText("");
            view.toggle(model.ranking().get(0));view.toggle(model.ranking().get(1));
            view.navigate(1);render(view,1120,740,"compare");
            model.gpu="RTX 4070";
            view.navigate(2);render(view,1120,740,"pc");
            view.navigate(3);render(view,1120,740,"updates");
            view.navigate(0);
            var details=DesktopDetails.body(view,model.ranking().getFirst());
            render(details,746,1110,"details");
        });
    }
    static void layoutTree(Container root){
        root.doLayout();
        for(Component c:root.getComponents())if(c instanceof Container p)layoutTree(p);
    }
    static void render(JComponent view,int w,int h,String name){
        view.setSize(w,h); layoutTree(view);layoutTree(view);
        var image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();view.printAll(g);g.dispose();
        assertTrue(view.getComponentCount()>1);
        if(Boolean.getBoolean("preview"))try{
            ImageIO.write(image,"png",new File("target/"+name+".png"));
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
}
