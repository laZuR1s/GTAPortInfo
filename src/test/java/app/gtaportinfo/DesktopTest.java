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

@SpringBootTest(classes=DesktopApp.class,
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
        assertFalse(collector.start());
        assertEquals(9,model.ranking().size());
        assertEquals(2,model.data.history().get("victory-bogdy").size());
    }
    @Test void hardwareAndOrdering(){
        model.gpu="RTX 4070";
        assertEquals(6,model.results().size());
        assertEquals(29.0,model.results().getFirst().fps());
        model.vendor="AMD"; model.sort=1;
        assertEquals(38.3,model.fps(model.ranking().getFirst()));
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
        String repo=model.ranking().get(1).repo();
        var v=versions.get(repo);
        versions.put(repo,new Lab.Version(repo,"updated","release",null,v.checked()+1));
        var next=new Data(d.lab(),d.samples(),versions,d.history(),d.state());
        model.accept(next);
        model.accept(next);
        var restored=new DesktopModel(dir,next);
        assertEquals(1,restored.news.size());assertTrue(restored.unread);
        assertEquals(4,restored.picked.size());assertEquals("RTX 4070",restored.gpu);
    }
    @Test void followingIsSeparateAndSurvivesRelaunch() throws Exception {
        for(var p:model.ranking())model.subscribe(p.id());
        var restored=new DesktopModel(dir,model.data);
        restored.query="no matches";
        assertEquals(9,restored.subscriptions().size());
        assertTrue(restored.picked.isEmpty());
        restored.subscribe("vodka-rdna");
        assertEquals(8,new DesktopModel(dir,model.data).subscriptions().size());
        assertTrue(model.subscriptions().stream().filter(p->!model.released(p).equals("—")).count()>=3);
        assertNotEquals("—",model.released(model.subscriptions().stream().filter(p->p.id().equals("victory-bogdy")).findFirst().orElseThrow()));
    }
    @Test void searchPreferencesAndTracking() throws Exception {
        DesktopStyle.loadImages();
        SwingUtilities.invokeAndWait(()->{
            FlatDarkLaf.setup();DesktopStyle.theme();
            var root=new JRootPane();
            var view=new DesktopPanel(model,()->false);root.setContentPane(view);
            view.navigate(6);render(root,1270,825,"catalog");
            view.catalog.input.setText("Vodka Continued");
            assertNotNull(findButton(view,"Карточка"));
            assertNull(findButton(view,"Изменения"));
            findButton(view,"Подписаться").doClick();
            assertEquals("vodka-continued",model.subscriptions().getFirst().id());
            assertTrue(model.tracked.isEmpty());
            view.catalog.input.setText("https://git.gtahub.st/team/project");
            assertNotNull(findButton(view,"Изменения"));
            findButton(view,"Подписаться").doClick();
            assertTrue(model.tracked.contains("git.gtahub.st/team/project"));
            assertTrue(model.picked.isEmpty());
            view.navigate(4);render(root,1020,640,"following");
            findButton(view,"Изменения").doClick();
            render(root,1270,825,"changelog");
            ((CardOverlay)root.getGlassPane()).dismiss();
            view.navigate(5);render(root,1060,960,"settings");
            model.setting("english",true);
            I18n.use(true);
            try{
                view.navigate(0);render(root,1270,825,"english");
                assertNotNull(findButton(view,"My PC"));
                view.navigate(2);render(root,1020,680,"computerEn");
                view.navigate(5);render(root,1020,900,"settingsEn");
                view.navigate(6);view.catalog.input.setText("https://git.gtahub.st/team/project");
                assertNotNull(findButton(view,"Changelog"));
            }finally{I18n.use(false);}
        });
        var restored=new DesktopModel(dir,model.data);
        assertTrue(restored.tracked.contains("git.gtahub.st/team/project"));
        assertTrue(I18n.english);I18n.use(false);
    }
    @Test void overlayClick() throws Exception {
        DesktopStyle.loadImages();
        SwingUtilities.invokeAndWait(()->{
            FlatDarkLaf.setup(); DesktopStyle.theme();
            var root=new JRootPane();
            var view=new DesktopPanel(model,()->false);
            root.setContentPane(view);
            render(root,1300,860,"normal");
            view.details(model.ranking().get(1));
            var overlay=(CardOverlay)root.getGlassPane();
            render(root,1300,860,"overlay");
            overlay.dispatchEvent(new java.awt.event.MouseEvent(overlay,java.awt.event.MouseEvent.MOUSE_CLICKED,
                    0,0,5,5,1,false));
            assertFalse(root.getGlassPane() instanceof CardOverlay);
            view.followButton(model.ranking().getFirst()).doClick();
            view.navigate(4);
            render(root,1060,650,"subscriptions");
            assertEquals(1,model.subscriptions().size());
            var plus=findButton(root,"+");
            assertEquals("Добавить в сравнение",plus.getToolTipText());
            plus.doClick();
            assertEquals(1,model.picked.size());
            var minus=findButton(root,"−");
            assertEquals("Убрать из сравнения",minus.getToolTipText());
            minus.doClick();
            assertTrue(model.picked.isEmpty());
            assertEquals(1,model.subscriptions().size());
        });
    }
    private static JButton findButton(Container container,String label){
        for(var c:container.getComponents()){
            if(c instanceof JButton button && label.equals(button.getText()))return button;
            if(c instanceof Container child){
                var button=findButton(child,label);
                if(button!=null)return button;
            }
        }
        return null;
    }
    @Test void updateIsOfferedWithoutInterruptingWork() throws Exception {
        DesktopStyle.loadImages();
        SwingUtilities.invokeAndWait(()->{
            FlatDarkLaf.setup(); DesktopStyle.theme();
            var view=new DesktopPanel(model,()->false);
            view.updates.check();
            assertFalse(view.updates.available());
            var d=model.data;
            model.data=new Data(d.lab(),d.samples(),d.versions(),d.history(),
                    new Collector.State(true,false,0,"ok","ok","ok"));
            view.updates.offer(new AppUpdates.Release("1.0.2",45,20_700_000,"b".repeat(64)));
            assertEquals(0,view.tab);
            assertNotNull(findButton(view,"● Обновления"));
            view.navigate(3);
            render(view,966,623,"updateAvailable");
            assertTrue(findButton(view,"Обновить до 1.0.2").isEnabled());
            view.updates.offer(null);
            assertTrue(findButton(view,"Проверить обновления").isEnabled());
            assertFalse(view.updates.available());
        });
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
            assertFalse(findButton(view,"Проверить обновления").isEnabled());
            view.navigate(0);
            var details=DesktopDetails.body(view,model.ranking().get(1));
            render(details,746,1110,"details");
        });
    }
    static void layoutTree(Container root){
        root.doLayout();
        for(Component c:root.getComponents())if(c instanceof Container p)layoutTree(p);
    }
    static void render(JComponent view,int w,int h,String name){
        view.setSize(w,h); layoutTree(view);layoutTree(view);
        double scale=Double.parseDouble(System.getProperty("previewScale","1"));
        var image=new BufferedImage((int)(w*scale),(int)(h*scale),BufferedImage.TYPE_INT_RGB);
        var g=image.createGraphics();g.scale(scale,scale);view.printAll(g);g.dispose();
        assertTrue(view.getComponentCount()>1);
        if(Boolean.getBoolean("preview"))try{
            ImageIO.write(image,"png",new File("target/"+name+".png"));
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
}
