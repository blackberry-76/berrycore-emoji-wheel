package com.blackberry.emoji.client;

import com.blackberry.emoji.Style;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import com.mojang.blaze3d.Blaze3D;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import static com.blackberry.emoji.client.Paint.*;

final class Settings extends Screen {
    private final Library lib;
    private final String[] slots;
    private final Button[] toggles=new Button[3];
    private int left,top,selected,page,mode,effects;
    private EditBox from,to;
    private Button modeBtn,save,animation,pickerButton;
    private final ColorWheel[] colors;
    private boolean picking;
    private int stop;
    private ColorWheel.Drag drag=ColorWheel.Drag.NONE;
    private long preview;
    private boolean saveError;

    Settings(Library lib) {
        super(Component.translatable("key.berry_emoji.settings"));
        this.lib=lib;
        slots=lib.slots.clone();
        mode=lib.style.mode();
        effects=lib.style.effects();
        colors=new ColorWheel[]{new ColorWheel(lib.style.start()),new ColorWheel(lib.style.end())};
    }

    private static String tr(String key,Object... args) { return I18n.get("berry_emoji."+key,args); }
    private Button button(int x,int y,int w,String label,Runnable action) {
        return addRenderableWidget(Button.builder(Component.literal(label),b -> action.run())
                .bounds(left+x,top+y,w,18).build());
    }
    private EditBox hex(int x,String value,String key) {
        EditBox box = new EditBox(font,left+x,top+128,52,16,Component.literal(tr(key)));
        box.setMaxLength(7);
        box.setValue(value);
        return addRenderableWidget(box);
    }
    private int pages() { return Math.max(1,(lib.icons.size()+9)/10); }

    @Override protected void init() {
        left=(width-310)/2;
        top=(height-224)/2;
        String a=from==null?String.format("#%06X",lib.style.start()):from.getValue();
        String b=to==null?String.format("#%06X",lib.style.end()):to.getValue();
        button(156,5,70,tr("folder"),()->Blaze3D.openPath(lib.folder));
        button(230,5,70,tr("reload"),()->{
            Paint.releaseAll();
            lib.reload();
            page=0;
            preview=Client.now();
        });
        animation=button(156,28,69,"",()->{ effects^=Style.STILL; refresh(); });
        button(228,28,18,"<",()->page=Math.floorMod(page-1,pages()));
        button(282,28,18,">",()->page=(page+1)%pages());
        modeBtn=button(156,106,144,"",()->{mode=(mode+1)%3; refresh();});
        from=hex(174,a,"start");
        to=hex(248,b,"end");
        from.setResponder(value->colors[0].load(parse(from)));
        to.setResponder(value->colors[1].load(parse(to)));
        drag=ColorWheel.Drag.NONE;
        pickerButton=button(8,197,67,"",()->{
            if (picking) { picking=false; refresh(); }
            else openPicker(mode==2 && getFocused()==to?1:stop);
        });
        button(78,197,67,tr("reset"),this::resetDefaults);
        for(int i=0;i<3;i++) {
            int bit=1<<i;
            toggles[i]=button(156+i*49,153,46,"",()->{effects^=bit; refresh();});
        }
        button(156,197,70,tr("cancel"),this::onClose);
        save=button(230,197,70,tr("save"),()->{
            if (!valid()) return;
            try { lib.save(style(),slots); onClose(); }
            catch (IOException ex) { saveError=true; }
        });
        refresh();
    }

    private void refresh() {
        if(mode==0) picking=false;
        if(mode!=2) stop=0;
        pickerButton.setMessage(Component.literal(tr(picking?"return":"picker")));
        animation.setMessage(Component.literal(tr((effects&Style.STILL)==0?"animated":"still",lib.icons.size())));
        modeBtn.setMessage(Component.literal(tr("mode."+mode)));
        from.setEditable(mode>0);
        to.setEditable(mode==2);
        for(int i=0;i<3;i++) {
            boolean on=(effects & (1<<i))!=0;
            toggles[i].setMessage(Component.literal((on?"+ ":"- ")+tr("effect."+i))
                    .withColor(on?0xff9cb1:0xb9afc3));
        }
        preview=Client.now();
    }

    private static String format(int rgb) { return String.format("#%06X",rgb); }

    private void resetDefaults() {
        System.arraycopy(lib.defaultSlots(),0,slots,0,slots.length);
        Style defaults=Style.DEFAULT;
        mode=defaults.mode();
        effects=defaults.effects();
        from.setValue(format(defaults.start()));
        to.setValue(format(defaults.end()));
        selected=page=stop=0;
        drag=ColorWheel.Drag.NONE;
        picking=false;
        saveError=false;
        refresh();
    }

    private void openPicker(int index) {
        if(index==1) mode=2;
        else if(mode==0) mode=1;
        stop=index;
        picking=true;
        drag=ColorWheel.Drag.NONE;
        refresh();
    }

    private void updateColor(double mx,double my) {
        ColorWheel color=colors[stop];
        color.drag(drag,mx-left,my-top);
        (stop==0?from:to).setValue(format(color.rgb()));
    }

    private boolean pressColor(double mx,double my) {
        double x=mx-left,y=my-top;
        drag=ColorWheel.Drag.NONE;
        if(y>=127 && y<145) {
            for(int i=0;i<2;i++) {
                int start=156+74*i;
                if(x>=start && x<start+16) {
                    setFocused(null);
                    openPicker(i);
                    return true;
                }
                if(x>=start+18 && x<start+70 && mode>i) stop=i;
            }
        }
        if(!picking) return false;
        drag=ColorWheel.hit(x,y);
        if(drag==ColorWheel.Drag.NONE) return false;
        setFocused(null);
        updateColor(mx,my);
        return true;
    }

    private static int parse(EditBox box) {
        String s=box.getValue();
        return s.matches("#?[0-9A-Fa-f]{6}")?Integer.parseInt(s.replace("#",""),16):-1;
    }
    private boolean valid() { return (mode==0 || parse(from)>=0) && (mode!=2 || parse(to)>=0); }
    private Style style() {
        int a=parse(from), b=parse(to);
        return new Style(mode,a<0?lib.style.start():a,b<0?lib.style.end():b,effects);
    }

    private int sx(int i) { return left+63+(int)Math.round(43*Math.sin(i*Math.PI/4)); }
    private int sy(int i) { return top+78-(int)Math.round(43*Math.cos(i*Math.PI/4)); }
    private int gx(int i) { return left+157+i%5*29; }
    private int gy(int i) { return top+49+i/5*28; }
    private boolean hit(double mx,double my,int x,int y) { return mx>=x && my>=y && mx<x+26 && my<y+26; }

    private boolean choose(double mx,double my) {
        if(pressColor(mx,my)) return true;
        if(!picking) for(int i=0;i<8;i++) if(hit(mx,my,sx(i),sy(i))) {
            selected=i;
            preview=Client.now();
            return true;
        }
        for(int i=0;i<10 && page*10+i<lib.icons.size();i++) if(hit(mx,my,gx(i),gy(i))) {
            String name=lib.icons.get(page*10+i).name();
            for(int j=0;j<8;j++) if(slots[j].equals(name)) slots[j]=slots[selected];
            slots[selected]=name;
            preview=Client.now();
            return true;
        }
        return false;
    }

    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event,boolean twice) {
        if (event.button()==InputConstants.MOUSE_BUTTON_LEFT && choose(event.x(),event.y())) return true;
        return super.mouseClicked(event,twice);
    }
    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event,double dx,double dy) {
        if(event.button()==InputConstants.MOUSE_BUTTON_LEFT && drag!=ColorWheel.Drag.NONE) {
            updateColor(event.x(),event.y());
            return true;
        }
        return super.mouseDragged(event,dx,dy);
    }
    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        if(event.button()==InputConstants.MOUSE_BUTTON_LEFT && drag!=ColorWheel.Drag.NONE) {
            updateColor(event.x(),event.y());
            drag=ColorWheel.Drag.NONE;
            return true;
        }
        return super.mouseReleased(event);
    }

    private void drawPicker(GuiGraphicsExtractor g) {
        var color=colors[stop];
        int r=ColorWheel.R,y=top+ColorWheel.Y-r,x=left+ColorWheel.BAR_X;
        label(g,tr(stop==0?"start":"end"),left+10,top+33,TEXT);
        String light=tr("value",color.percent());
        label(g,light,left+142-font.width(light),top+33,MUTED);
        icon(g,ColorWheel.DISC,left+ColorWheel.X-r,y,r*2,255,0);
        int hx=left+color.markerX(),hy=top+color.markerY();
        g.fill(hx-4,hy-4,hx+5,hy+5,0xff12101b);
        g.fill(hx-3,hy-3,hx+4,hy+4,0xffffffff);
        g.fill(hx-2,hy-2,hx+3,hy+3,0xff000000|color.rgb());
        int right=x+ColorWheel.BAR_W;
        g.fill(x-1,y-1,right+1,y+2*r+2,0xff66586e);
        for(int dy=0;dy<=r*2;dy++) g.fill(x,y+dy,right,y+dy+1,color.barColor(dy));
        int slider=top+color.barY();
        g.fill(x-3,slider-2,right+3,slider+3,0xff12101b);
        g.fill(x-2,slider-1,right+2,slider+2,0xffffffff);
        g.fill(x,slider,right,slider+1,0xff000000|color.rgb());
    }

    private void swatch(GuiGraphicsExtractor g,int index,int mx,int my) {
        int x=left+156+74*index,y=top+128;
        boolean hover=mx>=x && mx<x+16 && my>=y && my<y+16;
        int edge=hover?TEXT:picking && stop==index?ACCENT:0xff75697c;
        g.fill(x,y,x+16,y+16,edge);
        g.fill(x+2,y+2,x+14,y+14,0xff000000|colors[index].rgb());
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void extractBackground(GuiGraphicsExtractor g) {}
    @Override public void extractRenderState(GuiGraphicsExtractor g) {
        int mx=g.mouseX(),my=g.mouseY();
        int x=left,y=top;
        g.fill(0,0,width,height,0xaa080512);
        panel(g,x,y,310,224,0xff744052,0xff15111e);
        g.fill(x+9,y+26,x+301,y+27,0xff453143);
        g.fill(x+150,y+32,x+151,y+215,0xff453143);
        label(g,title.getString(),x+10,y+10,TEXT);
        long clock=(effects&Style.STILL)==0?Client.now():-1;
        center(g,(page+1)+"/"+pages(),x+264,y+33,TEXT);
        if (picking) {
            if(getFocused()==from) stop=0;
            if(mode==2 && getFocused()==to) stop=1;
            drawPicker(g);
        } else center(g,"#"+(selected+1),x+76,y+87,ACCENT);
        swatch(g,0,mx,my);
        swatch(g,1,mx,my);
        String hovered="";
        if(!picking) for(int i=0;i<8;i++) {
            var entry=lib.slot(slots[i]);
            boolean hover=hit(mx,my,sx(i),sy(i));
            panel(g,sx(i),sy(i),26,26,i==selected?ACCENT:hover?TEXT:0xff57485e,i==selected?0xff542237:PANEL);
            if (entry!=null) {
                icon(g,entry.pixels(),sx(i)+3,sy(i)+3,20,255,clock);
                if (hover) hovered=entry.name();
            } else center(g,"+",sx(i)+13,sy(i)+9,MUTED);
        }
        for(int i=0;i<10;i++) {
            int idx=page*10+i;
            var item=idx<lib.icons.size()?lib.icons.get(idx):null;
            boolean hover=hit(mx,my,gx(i),gy(i));
            boolean current=item!=null && slots[selected].equals(item.name());
            panel(g,gx(i),gy(i),26,26,current?ACCENT:hover?TEXT:0xff403448,PANEL);
            if (item!=null) {
                icon(g,item.pixels(),gx(i)+3,gy(i)+3,20,255,clock);
                if (hover) hovered=item.name();
            }
        }
        var style=style();
        for(int i=0;i<144;i++)
            g.fill(x+156+i,y+146,x+157+i,y+149,0xff000000|style.color(i/143.0));
        var chosen=lib.slot(slots[selected]);
        if (minecraft.player!=null && minecraft.getConnection()!=null) {
            var info=minecraft.getConnection().getPlayerInfo(minecraft.player.getUUID());
            if(info!=null) {
                g.enableScissor(x+5,y+149,x+147,y+181);
                card(g,x+8,y+150,136,info,style,chosen==null?null:chosen.pixels(),picking?500:(Client.now()-preview)%(Style.LIFETIME+250));
                g.disableScissor();
            }
        }
        String help=hovered.isEmpty()?tr(picking?"colorhelp":"help"):hovered;
        center(g,font.plainSubstrByWidth(help,136),x+76,y+184,MUTED);
        save.active=valid();
        String status=saveError?tr("error"):!valid()?tr("hex"):lib.skipped>0?tr("skipped",lib.skipped):tr("effects");
        center(g,font.plainSubstrByWidth(status,144),x+228,y+179,saveError||!valid()||lib.skipped>0?ACCENT:MUTED);
        super.extractRenderState(g);
    }
}
