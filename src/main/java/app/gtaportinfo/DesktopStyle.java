package app.gtaportinfo;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;
import static app.gtaportinfo.DesktopModel.*;
import static app.gtaportinfo.Lab.Port;

final class DesktopStyle {
    static final Color BG=c(0x0d0d1a), SURFACE=c(0x191b2e), HEADER=c(0x28283f), LINE=c(0x484960),
        FG=c(0xf8f7ff), MUTED=c(0xc7c9de), PINK=c(0xff78ab), MINT=c(0x66e5c1), GOLD=c(0xffcb76),
        PURPLE=c(0xb993fe), LOW=c(0x30324a);
    static BufferedImage logo,city,frost;
    static int glass=55;
    static void backdrop(Graphics2D g,int w,int h){
        g.setColor(BG);g.fillRect(0,0,w,h);
        if(glass==0||w<1||h<1)return;
        if(frost!=null){
            g.setComposite(AlphaComposite.SrcOver.derive(glass*.0042f));
            g.drawImage(frost,0,0,w,h,null);
            g.setComposite(AlphaComposite.SrcOver);
        }
        float radius=Math.max(w,h)*.78f;
        g.setPaint(new RadialGradientPaint(0,0,radius,new float[]{0,1},
                new Color[]{new Color(88,91,199,glass+15),new Color(46,21,88,0)}));
        g.fillRect(0,0,w,h);
        g.setPaint(new RadialGradientPaint(w,h,radius,new float[]{0,1},
                new Color[]{new Color(147,50,116,glass),new Color(71,16,68,0)}));
        g.fillRect(0,0,w,h);
    }
    static void sheet(Graphics base,JComponent comp,Color fill,int arc){
        var g=(Graphics2D)base.create();smooth(g);
        int w=comp.getWidth()-1,h=comp.getHeight()-1;
        int alpha=255-glass;
        g.setColor(new Color(fill.getRed(),fill.getGreen(),fill.getBlue(),alpha));
        g.fillRoundRect(0,0,w,h,arc,arc);
        g.setPaint(new GradientPaint(0,0,new Color(224,230,255,glass/4),0,Math.max(2,h),new Color(135,141,205,3)));
        g.fillRoundRect(0,0,w,h,arc,arc);
        g.setPaint(new GradientPaint(0,0,new Color(232,235,255,24+glass/3),0,Math.max(h,1),new Color(196,178,250,16)));
        g.drawRoundRect(0,0,w,h,arc,arc);g.dispose();
    }
    static JPanel sheetPanel(LayoutManager layout,Color color,int arc){
        var p=new JPanel(layout){
            protected void paintComponent(Graphics g){sheet(g,this,getBackground(),arc);}
        };
        p.setOpaque(false);p.setBackground(color);return p;
    }
    static void loadImages() throws IOException {
        logo=ImageIO.read(DesktopStyle.class.getResource("/logo.png"));
        city=ImageIO.read(DesktopStyle.class.getResource("/city.png"));
        frost=new BufferedImage(36,19,BufferedImage.TYPE_INT_RGB);
        var g=frost.createGraphics();g.drawImage(city.getScaledInstance(36,19,Image.SCALE_AREA_AVERAGING),0,0,null);g.dispose();
    }
    static Color c(int n){return new Color(n);}
    static Font font(int size,boolean bold){return new Font("Segoe UI",bold?Font.BOLD:Font.PLAIN,size);}
    static void theme(){
        UIManager.getLookAndFeelDefaults().put(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        UIManager.put(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        UIManager.put("defaultFont",font(14,false));
        UIManager.put("Panel.background",BG);
        UIManager.put("Label.foreground",FG);
        UIManager.put("Button.arc",22);
        UIManager.put("Component.arc",20);
        UIManager.put("TextComponent.arc",20);
        UIManager.put("Component.focusColor",PINK);
        UIManager.put("Component.borderColor",LINE);
        UIManager.put("Button.background",LOW);
        UIManager.put("Button.hoverBackground",c(0x353647));
        UIManager.put("Button.focusedBackground",c(0x303141));
        UIManager.put("Button.foreground",FG);
        UIManager.put("Button.minimumWidth",0);
        UIManager.put("ComboBox.background",LOW);
        UIManager.put("Slider.trackValueColor",PINK);
        UIManager.put("Slider.thumbColor",PINK);
        UIManager.put("ComboBox.buttonBackground",LOW);
        UIManager.put("TextField.background",LOW);
        UIManager.put("ScrollPane.background",BG);
        UIManager.put("ScrollBar.track",BG);
        UIManager.put("ScrollBar.thumb",c(0x454658));
        UIManager.put("ScrollBar.width",10);
        UIManager.put("ScrollBar.thumbArc",12);
        UIManager.put("ToolTip.background",HEADER);
        UIManager.put("OptionPane.background",BG);
        UIManager.put("OptionPane.messageForeground",FG);
    }
    static void smooth(Graphics2D g){
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }
    static JPanel panel(LayoutManager l){
        JPanel p=new JPanel(l);
        p.setOpaque(false);
        return p;
    }
    static JPanel line(int gap){
        return panel(new FlowLayout(FlowLayout.LEFT,gap,0));
    }
    static JPanel row(Component...parts){
        JPanel bar=panel(null);
        bar.setLayout(new BoxLayout(bar,BoxLayout.X_AXIS));
        for(Component part:parts)bar.add(part);
        return bar;
    }
    static Component space(int size){return Box.createHorizontalStrut(size);}
    static Component glue(){return Box.createHorizontalGlue();}
    static JLabel text(String s,int size,boolean bold,Color color){
        JLabel l=new JLabel();
        l.putClientProperty("html.disable",true);
        l.setText(s);
        l.setForeground(color);
        l.setFont(font(size,bold));
        return l;
    }
    static JLabel title(String s){return text(s,22,true,FG);}
    static JLabel small(String s){return text(s,14,false,MUTED);}
    static JButton btn(String label,Runnable action){
        JButton b=new JButton();
        b.putClientProperty("html.disable",true);
        b.setText(label);
        b.setFont(font(14,true));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setMargin(new Insets(6,12,6,12));
        b.addActionListener(e->action.run());
        return b;
    }
    static JButton selected(String s,boolean on,Runnable cb){
        JButton b=btn(s,cb);
        if(on){
            b.setBackground(c(0x5c2b52));b.setForeground(c(0xffc2df));
            b.putClientProperty("FlatLaf.style","borderColor: #b76094; hoverBackground: #622b44; focusedBackground: #542642");
        }
        return b;
    }
    static JButton plain(String s,Runnable cb){
        boolean external=s.endsWith(" ↗");
        if(external)s=s.substring(0,s.length()-2).stripTrailing();
        JButton b=btn(s,cb);
        b.putClientProperty("JButton.buttonType","toolBarButton");
        b.setForeground(MUTED);
        b.setMargin(new Insets(4,7,4,7));
        if(external){
            b.setHorizontalTextPosition(SwingConstants.LEFT);
            b.setIcon(new Icon(){
                public int getIconWidth(){return 12;}
                public int getIconHeight(){return 12;}
                public void paintIcon(Component c,Graphics base,int x,int y){
                    var g=(Graphics2D)base.create();smooth(g);g.setColor(c.getForeground());
                    g.setStroke(new BasicStroke(1.5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                    g.drawLine(x+2,y+10,x+10,y+2);g.drawLine(x+3,y+2,x+10,y+2);g.drawLine(x+10,y+2,x+10,y+9);g.dispose();
                }
            });
            b.setMargin(new Insets(2,1,2,1));
        }
        return b;
    }
    static JButton primary(String s,Runnable cb){
        var b=btn(s,cb);
        b.setBackground(PINK); b.setForeground(c(0x270f1a));
        b.putClientProperty("FlatLaf.style","hoverBackground: #ff9dc3; focusedBackground: #ff94bd; pressedBackground: #ef659a; borderColor: #ff78ab");
        return b;
    }
    static <T extends JComponent> T size(T component,int width,int height){
        var d=new Dimension(width,height);
        component.setPreferredSize(d);component.setMaximumSize(d);component.setMinimumSize(d);
        return component;
    }
    static JComboBox<String> combo(List<String> options,String selected,Consumer<String> action){
        var b=new JComboBox<>(options.toArray(String[]::new));
        b.putClientProperty("JComboBox.isTableCellEditor",false);
        b.setMaximumRowCount(16);
        b.setSelectedItem(selected);
        b.setRenderer(new DefaultListCellRenderer(){
            public Component getListCellRendererComponent(JList<?> list,Object value,int i,boolean active,boolean focus){
                putClientProperty("html.disable",true);
                return super.getListCellRendererComponent(list,value,i,active,focus);
            }
        });
        b.addActionListener(e->{ if(b.getSelectedItem()!=null)action.accept((String)b.getSelectedItem()); });
        return b;
    }
    static JScrollPane scroll(JComponent content){
        JScrollPane pane=new JScrollPane(content);
        pane.setBorder(null);
        pane.getVerticalScrollBar().setUnitIncrement(24);
        pane.getHorizontalScrollBar().setUnitIncrement(24);
        pane.setOpaque(false);pane.getViewport().setOpaque(false);
        pane.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        return pane;
    }
    static class Stack extends JPanel implements Scrollable {
        Stack(int pad){
            setLayout(new BoxLayout(this,BoxLayout.Y_AXIS));
            setBorder(new EmptyBorder(pad,pad,pad,pad));setBackground(BG);setOpaque(false);
        }
        void gap(int pixels){add(Box.createVerticalStrut(pixels));}
        void block(JComponent c,int height){
            c.setAlignmentX(LEFT_ALIGNMENT);
            c.setMinimumSize(new Dimension(1,height));
            c.setMaximumSize(new Dimension(Integer.MAX_VALUE,height));
            c.setPreferredSize(new Dimension(1,height));
            add(c);
        }
        void label(String s){gap(10);block(text(s,17,true,FG),36);}
        public Dimension getPreferredScrollableViewportSize(){return getPreferredSize();}
        public int getScrollableUnitIncrement(Rectangle r,int o,int d){return 24;}
        public int getScrollableBlockIncrement(Rectangle r,int o,int d){return Math.max(36,r.height-50);}
        public boolean getScrollableTracksViewportWidth(){return true;}
        public boolean getScrollableTracksViewportHeight(){return false;}
    }
    // Positive column sizes are desktop pixels, negative sizes are shares of free space.
    static JPanel cells(Color fill,int[] widths,Component...components){
        return cells(fill, ignored->widths,components);
    }
    static JPanel cells(Color fill,java.util.function.IntFunction<int[]> columns,Component...components){
        JPanel p=new JPanel(null){
            protected void paintComponent(Graphics g){sheet(g,this,getBackground(),18);}
            public void doLayout(){
                int[] widths=columns.apply(getWidth());
                int space=getWidth()-22,weight=0,x=11;
                for(int w:widths)if(w>0)space-=w;else weight-=w;
                for(int i=0;i<widths.length;i++){
                    int w=widths[i]>0?widths[i]:Math.max(1,-widths[i]*space/weight);
                    Component cell=getComponent(i);
                    cell.setVisible(widths[i]!=0);
                    if(widths[i]==0)continue;
                    int h=cell instanceof AbstractButton?Math.min(33,getHeight()-4):
                            cell instanceof JComboBox<?>?Math.min(38,getHeight()-6):getHeight()-2;
                    cell.setBounds(x+4,(getHeight()-h)/2,Math.max(1,w-8),h);
                    x+=w;
                }
            }
        };
        p.setBackground(fill);
        p.setOpaque(false);
        for(Component cell:components)p.add(cell);
        return p;
    }
    static JPanel two(String top,String bottom,Color color){
        JPanel p=panel(new GridLayout(2,1));
        JLabel a=text(top,15,true,color),b=text(bottom,14,false,MUTED);
        a.setVerticalAlignment(SwingConstants.BOTTOM);b.setVerticalAlignment(SwingConstants.TOP);
        p.add(a);p.add(b);
        return p;
    }
    static JComponent badge(String s,Color color){
        JLabel label=new JLabel(s,SwingConstants.CENTER){
            protected void paintComponent(Graphics g0){
                Graphics2D g=(Graphics2D)g0.create();smooth(g);
                g.setColor(new Color(color.getRed(),color.getGreen(),color.getBlue(),31));
                g.fillRoundRect(0,0,getWidth(),getHeight(),14,14);
                g.dispose(); super.paintComponent(g0);
            }
        };
        label.putClientProperty("html.disable",true);
        label.setForeground(color);label.setFont(font(13,true));
        return label;
    }
    static JPanel center(JComponent child,int w,int h){
        JPanel p=panel(new GridBagLayout());p.add(size(child,w,h));return p;
    }
    static JComponent graph(double value){
        JPanel bar=panel(new BorderLayout(6,0));
        bar.add(text(percent(value),14,true,FG),BorderLayout.WEST);
        bar.add(new JComponent(){
            protected void paintComponent(Graphics original){
                Graphics2D g=(Graphics2D)original.create();smooth(g);
                int y=getHeight()/2-3, w=Math.max(0,getWidth()-12);
                g.setColor(c(0x393949));g.fillRoundRect(0,y,w,6,6,6);
                g.setPaint(new GradientPaint(0,0,PURPLE,w,0,c(0xf68bf8)));
                g.fillRoundRect(0,y,(int)(w*value),6,6,6);g.dispose();
            }
        });
        return bar;
    }
    static JPanel portName(Port p,String version){
        Color[] colors={c(0x74daff),PURPLE,c(0xff9369),PINK,MINT,GOLD,c(0x94abff)};
        String tag=p.name().replaceAll("[^0-9A-Za-z]","");
        if(tag.isBlank())tag="VI";
        tag=tag.substring(0,Math.min(2,tag.length())).toUpperCase(java.util.Locale.ROOT);
        var box=new JPanel(new BorderLayout(9,0)){
            public void doLayout(){
                getComponent(0).setVisible(getWidth()>=182);
                super.doLayout();
            }
        };
        box.setOpaque(false);
        box.add(center(badge(tag,colors[Math.floorMod(p.id().hashCode(),colors.length)]),36,36),BorderLayout.WEST);
        box.add(two(p.name(),version,FG));return box;
    }
    static class Banner extends JComponent {
        final Lab.Snapshot snapshot;
        Banner(Lab.Snapshot snapshot){this.snapshot=snapshot;}
        protected void paintComponent(Graphics original){
            var g=(Graphics2D)original.create(); smooth(g);
            int w=getWidth(),h=getHeight();
            g.clip(new RoundRectangle2D.Double(0,0,w,h,32,32));
            Color night=c(0x13162e);
            g.setColor(night); g.fillRect(0,0,w,h);
            int width=(int)(w*.69), height=width/3;
            g.drawImage(city,w-width,(int)((h-height)*.59),width,height,null);
            g.setPaint(new GradientPaint(w*.31f,0,night,w*.62f,0,new Color(19,22,46,0)));
            g.fillRect(0,0,w,h);
            g.setColor(PINK);g.fillRect(32,33,24,2);
            g.setFont(font(12,true));g.drawString(I18n.tr("М О Н И Т О Р И Н Г   П О Р Т О В","P O R T   M O N I T O R"),66,38);
            g.setFont(new Font("Arial",Font.BOLD,48));g.setColor(FG);
            g.drawString("GTA VI",30,96);
            int x=30+g.getFontMetrics().stringWidth("GTA VI ");
            g.setPaint(new GradientPaint(x,0,c(0xff996d),x+145,0,c(0xd967fc)));g.drawString(I18n.tr("на ПК","on PC"),x,96);
            g.setFont(font(14,true));g.setColor(c(0xdcd8ee));
            g.drawString(snapshot.ports().size()+I18n.tr(" портов      /      "," ports      /      ")+snapshot.testers()+I18n.tr(" тестировщиков      /      "," testers      /      ")
                +snapshot.reports()+I18n.tr(" отчётов"," reports"),33,137);
            g.dispose();
        }
    }
}
