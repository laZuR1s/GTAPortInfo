package app.gtaportinfo;

import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import static app.gtaportinfo.DesktopStyle.*;

final class WindowFrame extends MouseAdapter {
    private final JFrame frame;
    private final JComponent rim;
    private Point down;
    private Rectangle start;
    private int edges;

    WindowFrame(JFrame frame, DesktopPanel panel) {
        this.frame=frame;
        frame.setUndecorated(true);
        rim=new JPanel(new BorderLayout());
        rim.setBackground(SURFACE);
        rim.setBorder(BorderFactory.createEmptyBorder(5,5,5,5));
        rim.add(panel);
        frame.setContentPane(rim);
        for(JComponent c:new JComponent[]{panel.head,rim}){
            c.addMouseListener(this); c.addMouseMotionListener(this);
        }
        panel.shortcut("control M",()->frame.setState(Frame.ICONIFIED));
    }

    static void maximize(JFrame f){
        if((f.getExtendedState()&Frame.MAXIMIZED_BOTH)!=0){f.setExtendedState(Frame.NORMAL);return;}
        var gc=f.getGraphicsConfiguration();
        var r=gc.getBounds();
        var in=Toolkit.getDefaultToolkit().getScreenInsets(gc);
        f.setMaximizedBounds(new Rectangle(r.x+in.left,r.y+in.top,r.width-in.left-in.right,r.height-in.top-in.bottom));
        f.setExtendedState(Frame.MAXIMIZED_BOTH);
    }
    private int hit(MouseEvent e){
        if(e.getComponent()!=rim||(frame.getExtendedState()&Frame.MAXIMIZED_BOTH)!=0)return 0;
        int x=e.getX(),y=e.getY();
        return (x<10?1:x>=rim.getWidth()-10?2:0)|(y<10?4:y>=rim.getHeight()-10?8:0);
    }
    @Override public void mouseMoved(MouseEvent e){
        int cursor=switch(hit(e)){
            case 1->Cursor.W_RESIZE_CURSOR;case 2->Cursor.E_RESIZE_CURSOR;
            case 4->Cursor.N_RESIZE_CURSOR;case 8->Cursor.S_RESIZE_CURSOR;
            case 5->Cursor.NW_RESIZE_CURSOR;case 6->Cursor.NE_RESIZE_CURSOR;
            case 9->Cursor.SW_RESIZE_CURSOR;case 10->Cursor.SE_RESIZE_CURSOR;
            default->Cursor.DEFAULT_CURSOR;
        };
        rim.setCursor(Cursor.getPredefinedCursor(cursor));
    }
    @Override public void mouseExited(MouseEvent e){rim.setCursor(Cursor.getDefaultCursor());}
    @Override public void mousePressed(MouseEvent e){
        if(!SwingUtilities.isLeftMouseButton(e))return;
        edges=hit(e);
        if(edges==0&&e.getClickCount()==2){maximize(frame);return;}
        down=e.getLocationOnScreen();start=frame.getBounds();
    }
    @Override public void mouseReleased(MouseEvent e){down=null;}
    @Override public void mouseDragged(MouseEvent e){
        if(down==null)return;
        int dx=e.getXOnScreen()-down.x,dy=e.getYOnScreen()-down.y;
        if((frame.getExtendedState()&Frame.MAXIMIZED_BOTH)!=0){
            if(Math.abs(dx)+Math.abs(dy)<5)return;
            double ratio=(down.x-start.x)/(double)start.width;
            frame.setExtendedState(Frame.NORMAL);
            frame.setLocation(e.getXOnScreen()-(int)(frame.getWidth()*ratio),e.getYOnScreen()-24);
            start=frame.getBounds();down=e.getLocationOnScreen();return;
        }
        if(edges==0){frame.setLocation(start.x+dx,start.y+dy);return;}
        var min=frame.getMinimumSize();
        Rectangle b=new Rectangle(start);
        if((edges&1)!=0){b.width=Math.max(min.width,start.width-dx);b.x=start.x+start.width-b.width;}
        if((edges&2)!=0)b.width=Math.max(min.width,start.width+dx);
        if((edges&4)!=0){b.height=Math.max(min.height,start.height-dy);b.y=start.y+start.height-b.height;}
        if((edges&8)!=0)b.height=Math.max(min.height,start.height+dy);
        frame.setBounds(b);
    }

    static JButton tool(boolean search,boolean active,String hint,Runnable action){
        var b=selected("",active,action);
        b.getAccessibleContext().setAccessibleName(hint);b.setToolTipText(hint);
        if(!active)b.putClientProperty("JButton.buttonType","toolBarButton");
        b.setMargin(new Insets(1,1,1,1));
        b.setIcon(new Icon(){
            public int getIconWidth(){return 22;}
            public int getIconHeight(){return 22;}
            public void paintIcon(Component c,Graphics base,int x,int y){
                var g=(Graphics2D)base.create();smooth(g);g.translate(x+11,y+11);
                g.setColor(active?PINK:FG);g.setStroke(new BasicStroke(1.7f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                if(search){g.drawOval(-8,-8,13,13);g.drawLine(4,4,9,9);}
                else{g.drawOval(-7,-7,14,14);g.drawOval(-3,-3,6,6);
                    g.setStroke(new BasicStroke(2.7f));
                    for(int k=0;k<8;k++){g.drawLine(0,-7,0,-10);g.rotate(Math.PI/4);}}
                g.dispose();
            }
        });
        return DesktopStyle.size(b,38,36);
    }

    static JButton control(int kind,String title,Runnable action){
        var b=plain("",action);
        b.setToolTipText(title);
        b.getAccessibleContext().setAccessibleName(title);
        b.setIcon(new Icon(){
            public int getIconWidth(){return 16;}
            public int getIconHeight(){return 16;}
            public void paintIcon(Component c,Graphics graphics,int x,int y){
                var g=(Graphics2D)graphics.create(); smooth(g);
                g.translate(x,y);
                g.setStroke(new BasicStroke(1.6f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                g.setColor(b.getModel().isRollover()?Color.WHITE:FG);
                if(kind==0)g.drawLine(2,9,14,9);
                else if(kind==1)g.drawRoundRect(2,2,12,12,3,3);
                else {g.drawLine(2,2,14,14);g.drawLine(2,14,14,2);}
                g.dispose();
            }
        });
        b.setMargin(new Insets(2,2,2,2));
        if(kind==2)b.putClientProperty("FlatLaf.style","toolbar.hoverBackground: #d43763");
        return DesktopStyle.size(b,34,34);
    }
}
