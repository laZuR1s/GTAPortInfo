package app.gtaportinfo;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.*;
import java.util.Arrays;
import javax.swing.*;
import static app.gtaportinfo.DesktopStyle.*;

// Only the background is rasterized. Swing paints the card and its text at monitor DPI.
final class CardOverlay extends JPanel {
    final JRootPane root;
    final JPanel card=panel(new BorderLayout());
    final Component previousGlass, previousFocus;
    final BufferedImage background;
    final int height;
    CardOverlay(DesktopPanel parent,Stack body,int height){
        root=parent.getRootPane();this.height=height;
        previousGlass=root.getGlassPane();
        previousFocus=KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        background=capture(root.getContentPane());
        setLayout(null);setOpaque(true);
        setFocusCycleRoot(true);
        setFocusTraversalPolicy(new LayoutFocusTraversalPolicy());
        card.setOpaque(true);
        card.setBackground(BG);
        card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(c(0x464556),1,true),
                BorderFactory.createEmptyBorder(6,6,6,6)));
        var close=WindowFrame.control(2,"Закрыть карточку",this::dismiss);
        var top=row(space(14),small("GTAPortInfo"),glue(),close);
        card.add(top,BorderLayout.NORTH);
        body.block(row(glue(),btn("Закрыть",this::dismiss)),48);
        card.add(scroll(body));add(card);
        card.addMouseListener(new MouseAdapter(){});
        addMouseListener(new MouseAdapter(){
            public void mouseClicked(MouseEvent e){if(!card.getBounds().contains(e.getPoint()))dismiss();}
        });
        addMouseWheelListener(e->{});
        registerKeyboardAction(e->dismiss(),KeyStroke.getKeyStroke("ESCAPE"),WHEN_IN_FOCUSED_WINDOW);
        root.setGlassPane(this);setVisible(true);close.requestFocusInWindow();
    }
    private static BufferedImage capture(Container content){
        int w=Math.max(1,content.getWidth()/3), h=Math.max(1,content.getHeight()/3);
        var small=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        var g=small.createGraphics();smooth(g);
        g.scale(1.0/3,1.0/3);content.printAll(g);g.dispose();
        float[] weights=new float[9];Arrays.fill(weights,1f/9);
        return new ConvolveOp(new Kernel(3,3,weights),ConvolveOp.EDGE_NO_OP,null).filter(small,null);
    }
    @Override public void doLayout(){
        int w=Math.min(804,getWidth()-56),h=Math.min(height,getHeight()-54);
        card.setBounds((getWidth()-w)/2,(getHeight()-h)/2,w,h);
    }
    @Override protected boolean isPaintingOrigin(){return true;}
    @Override protected void paintChildren(Graphics base){
        var g=(Graphics2D)base.create();
        try{smooth(g);super.paintChildren(g);}finally{g.dispose();}
    }
    @Override protected void paintComponent(Graphics base){
        var g=(Graphics2D)base.create();smooth(g);
        g.drawImage(background,0,0,getWidth(),getHeight(),null);
        g.setColor(new Color(3,3,12,145));g.fillRect(0,0,getWidth(),getHeight());g.dispose();
    }
    void dismiss(){
        if(root.getGlassPane()!=this)return;
        setVisible(false);root.setGlassPane(previousGlass);
        if(previousFocus!=null&&previousFocus.isShowing())previousFocus.requestFocusInWindow();
    }
}
