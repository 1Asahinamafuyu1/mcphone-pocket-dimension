package com.pockettablet.client.app;

import com.november.mcphone.api.client.ui.*;
import com.pockettablet.client.ClientTabletState;
import com.pockettablet.client.WorldList;
import com.pockettablet.net.S2CWorldList.Entry;
import com.pockettablet.data.TabletData;
import com.pockettablet.data.TabletData.*;
import com.pockettablet.net.*;
import com.pockettablet.world.PinnedLevelData;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import java.util.*;

/** Draw the controls and collect their hit rectangles in the same pass. */
public final class DimensionPage implements IPhonePage {
    private record Hit(int x,int y,int w,int h,Runnable action) {}
    private final List<Hit> hits = new ArrayList<>();
    private enum Screen { HOME, CREATE, PEOPLE, MANAGE, ARCHIVES, DETAIL, CONFIRM, INPUT, ROLE, TIMER }
    private Screen screen = Screen.HOME;
    private TabletData last;
    private Terrain terrain = Terrain.SKY_ISLAND;
    private Template template = Template.NATURAL;
    private SkySize size = SkySize.MEDIUM;
    private Access access = Access.PRIVATE;
    private TimeMode time = TimeMode.FOLLOW;
    private WeatherMode weather = WeatherMode.FOLLOW;
    private int page, edit, y, row;
    private boolean bans, archived;
    private int worldPage, pending=-1;
    private Entry target;
    private S2CWorldList snapshot;
    private UUID selected;
    private String input = "";
    private long expires;
    private static String t(String key) { return Component.translatable("pockettablet.app."+key).getString(); }
    private static String label(String key, Enum<?> e) { return t(key+"."+e.name().toLowerCase(Locale.ROOT)); }
    private static <T> T next(T[] values,T value) { return values[(Arrays.asList(values).indexOf(value)+1)%values.length]; }
    private boolean inside() { var mc=Minecraft.getInstance(); return mc.level!=null && PinnedLevelData.isPocket(mc.level); }
    private void go(Screen next) {
        if(screen==Screen.CREATE && last!=null) copySettings(last);
        if(next!=Screen.CONFIRM){ pending=-1; expires=0; }
        if(next!=Screen.DETAIL && next!=Screen.CONFIRM && next!=Screen.TIMER)target=null;
        screen=next; hits.clear(); input="";
    }
    private void copySettings(TabletData d) {
        terrain=d.terrain; template=d.template; size=d.skySize; access=d.access; time=d.timeMode; weather=d.weatherMode;
    }
    private void createMore() {
        go(Screen.CREATE); terrain=Terrain.SKY_ISLAND; template=Template.NATURAL; size=SkySize.MEDIUM;
        access=Access.PRIVATE; time=TimeMode.FOLLOW; weather=WeatherMode.FOLLOW;
    }
    public void onOpen() { last=null; page=0; go(Screen.HOME); TabletNetwork.toServer(new C2SRequestDataPacket()); }
    public void onClose() { go(Screen.HOME); }
    private void sync() {
        var d=ClientTabletState.getAppData(); if (d==last) return;
        if (d==null || last==null || last.slot!=d.slot || last.terrain!=d.terrain) go(Screen.HOME);
        last=d;
        if (d==null) access=Access.PRIVATE;
        else if(screen!=Screen.CREATE) copySettings(d);
    }
    private void submit(int action) { TabletNetwork.toServer(new C2SSubmitSettingsPacket(action,terrain,time,weather,access,size,template)); }
    private void button(PhoneCanvas c,int i,int n,String text,boolean main,Runnable action) {
        int x=c.x()+i*(c.width()+2)/n, w=c.x()+(i+1)*(c.width()+2)/n-x-2;
        int h=row-2; var s=c.style(); var g=c.graphics();
        if(y+h>c.y()+c.height()) return;
        boolean hover=c.hovered(x,y,w,h);
        int bg=main?s.accentColor():hover?s.buttonHoverColor():s.buttonColor();
        g.fill(x+1,y,x+w-1,y+h,bg); g.fill(x,y+1,x+1,y+h-1,bg); g.fill(x+w-1,y+1,x+w,y+h-1,bg);
        if(main&&hover) g.fill(x+1,y,x+w-1,y+h,s.pressedOverlay());
        String shown=c.font().width(text)>w-4?c.font().plainSubstrByWidth(text,Math.max(0,w-10))+"…":text;
        g.drawString(c.font(),shown,x+(w-c.font().width(shown))/2,y+(h-8)/2,main?s.screenBackground():s.bodyColor(),false);
        hits.add(new Hit(x,y,w,h,action)); if(i==n-1)y+=row;
    }
    private void line(PhoneCanvas c,String name,boolean main,Runnable action) { button(c,0,1,name,main,action); }
    private void banner(PhoneCanvas c,int height) {
        if(height<12) return;
        var g=c.graphics();int x=c.x(),w=c.width(),m=x+w/2,b=y+height*2/3;
        boolean dark=time==TimeMode.NIGHT || terrain==Terrain.VOID;
        g.fill(x,y,x+w,y+height,dark?0xff182343:0xff68b4da);
        g.fill(x,y+height/2,x+w,y+height,dark?0xff303869:0xff9adadf);
        g.fill(x+w-13,y+2,x+w-7,y+8,dark?0xffdbe9ff:0xffffe7a0);
        for(int i=0;i<6;i++){ int a=x+3+i*(w-16)/6, v=y+2+(i*7)%Math.max(1,height/3); g.fill(a,v,a+(dark?1:6),v+1,0xfff2faff); }
        int r=terrain==Terrain.SKY_ISLAND?Math.min(20,w/4):terrain==Terrain.VOID?w/3:w/2;
        if(terrain==Terrain.RESOURCE) for(int i=-20;i<=20;i++) { int h=Math.max(0,height/2-Math.abs(i+5)); g.fill(m+i,b-h,m+i+1,b,0xff467c80); }
        int top=terrain==Terrain.VOID?0xffc1c9dc:template==Template.DESERT?0xffffd681:template==Template.SNOW?0xfff8fafc:0xff79bd58;
        g.fill(m-r,b,m+r,b+2,top);
        for(int i=2;i<height-(b-y);i++) {int cut=terrain==Terrain.SKY_ISLAND?(i-2)*r/Math.max(1,height-(b-y)-2):0;
            if(terrain!=Terrain.VOID || i<4) g.fill(m-r+cut,b+i,m+r-cut,b+i+1,terrain==Terrain.VOID?0xff687699:i<5?0xff976441:0xff615268);}
        if(terrain!=Terrain.VOID && b-y>=10){g.fill(m-7,b-7,m-5,b,0xff705038); int leaf=template==Template.CHERRY?0xffffabc9:0xff31785a;
            g.fill(m-11,b-8,m-1,b-4,leaf);g.fill(m-9,b-10,m-3,b-8,leaf);}
        y+=height+2;
    }
    public void render(PhoneCanvas c) {
        hits.clear(); sync(); y=c.y(); row=Math.min(16,Math.max(12,c.height()/9));
        c.graphics().fill(c.x(),y,c.x()+c.width(),y+c.height(),c.style().screenBackground());
        if(snapshot!=WorldList.get()) {
            snapshot=WorldList.get();
            if(target!=null)go(archived?Screen.ARCHIVES:Screen.MANAGE);
        }
        if(screen==Screen.CONFIRM && System.nanoTime()>expires) go(Screen.DETAIL);
        button(c,0,3,t("tab.world"),screen==Screen.HOME,()->go(Screen.HOME));
        button(c,1,3,t("people"),screen==Screen.PEOPLE,()->go(Screen.PEOPLE));
        button(c,2,3,t("manage"),screen==Screen.MANAGE||screen==Screen.ARCHIVES,()->list(false));
        if(inside()) line(c,t("leave"),true,()->{go(Screen.HOME);TabletNetwork.toServer(new C2SEnterPacket());});
        switch(screen) {
            case HOME, CREATE -> {
                boolean create=last==null||screen==Screen.CREATE;
                banner(c,Math.min(46,c.y()+c.height()-y-row*(create?6:5)-2));
                if(create) {
                    line(c,label("terrain",terrain)+"  ›",false,()->{terrain=next(Terrain.values(),terrain); template=Template.DEFAULT;});
                    var options=Template.forTerrain(terrain);
                    button(c,0,5,"‹",false,()->template=options[(Arrays.asList(options).indexOf(template)+options.length-1)%options.length]);
                    int start=c.x()+(c.width()+2)/5, end=c.x()+4*(c.width()+2)/5-2;
                    String title=c.font().plainSubstrByWidth(label("template",template),end-start-2);
                    c.graphics().drawString(c.font(),title,(start+end-c.font().width(title))/2,y+(row-10)/2,c.style().bodyColor(),false);
                    button(c,4,5,"›",false,()->template=next(options,template));
                    if(template==Template.QUARRY)line(c,"320×320 · Y-64..255",false,()->{});
                    if(terrain==Terrain.SKY_ISLAND)line(c,t("sky_size")+"  "+size.side+"×"+size.side,false,()->size=next(SkySize.values(),size));
                    line(c,t("access")+"  "+label("access",access),false,()->access=next(Access.values(),access));
                    line(c,t("create"),true,()->{submit(0);go(Screen.HOME);});
                    line(c,t("archives"),false,()->list(true));
                } else {
                    line(c,label("terrain",terrain)+" #"+last.slot+" · "+label("template",template),false,()->list(false));
                    if(!inside())line(c,t("enter"),true,()->TabletNetwork.toServer(new C2SEnterPacket()));
                    line(c,t("time")+"  "+label("time",time),false,()->{time=next(TimeMode.values(),time);submit(1);});
                    line(c,t("weather")+"  "+label("weather",weather),false,()->{weather=next(WeatherMode.values(),weather);submit(1);});
                    line(c,t("access")+"  "+label("access",access),false,()->{access=next(Access.values(),access);submit(1);});
                }
            }
            case PEOPLE -> people(c);
            case ROLE -> {
                for(Role r:Role.values()) line(c,label("role",r),last.roleOf(selected)==r,()->{
                    if(r==Role.VISITOR && last.roleOf(selected)!=Role.VISITOR) member(3);
                    member(r.ordinal()); });
                line(c,t("remove"),false,()->member(3));line(c,t("ban"),false,()->member(4));
            }
            case MANAGE, ARCHIVES -> worlds(c);
            case DETAIL -> detail(c);
            case CONFIRM -> {
                line(c,title(target),false,()->go(Screen.DETAIL));
                if(pending==2){
                    line(c,t("purgeAtBoot"),false,()->go(Screen.DETAIL));
                    line(c,t("irreversible"),false,()->go(Screen.DETAIL));
                } else line(c,t("keep"),false,()->go(Screen.DETAIL));
                line(c,t("cancel"),true,()->go(Screen.DETAIL));
                line(c,t("confirm")+" · "+t(pending==2?"purge":pending==5?"rebuild":"archive"),false,()->{
                    if(System.nanoTime()<=expires)send(pending,0);else go(Screen.DETAIL);});
            }
            case TIMER -> {
                line(c,"‹ "+title(target),false,()->go(Screen.DETAIL));
                int[] presets={0,1,7,30};
                for(int i=0;i<presets.length;i++) {
                    int days=presets[i];
                    button(c,i,4,days==0?t("off"):days+t("dayUnit"),target.minutes()==days*1440,()->send(3,days*1440));
                }
                line(c,t("minutes"),false,()->{});
                line(c,input+"_",false,()->{});
                boolean valid=!input.isEmpty() && Integer.parseInt(input)<=TabletData.MAX_MINUTES;
                line(c,t(valid?"apply":"range"),valid,this::commit);
                line(c,t("cancel"),false,()->go(Screen.DETAIL));
            }
            case INPUT -> {
                line(c,input.isEmpty()?t("type_name"):input+"_",false,()->{});
                line(c,t(edit==3?"visit_row":edit==4?"ban":"add"),true,this::commit);
                line(c,t("cancel"),false,()->go(Screen.PEOPLE));
            }
        }
    }
    private void confirm(int action){pending=action;expires=System.nanoTime()+8_000_000_000L;go(Screen.CONFIRM);}
    private void list(boolean history){archived=history;worldPage=0;go(history?Screen.ARCHIVES:Screen.MANAGE);}
    private String title(Entry e){return label("terrain",e.terrain())+" #"+e.slot()+" · "+label("template",e.template());}
    private boolean current(Entry e){return last!=null && e.terrain()==last.terrain && e.slot()==last.slot;}
    private void send(int action,int minutes){
        if(snapshot==WorldList.get() && target!=null)
            TabletNetwork.toServer(new C2SWorldAction(action,target.terrain(),target.slot(),minutes));
        go(action==0||action==1?Screen.HOME:archived?Screen.ARCHIVES:Screen.MANAGE);
    }
    private void worlds(PhoneCanvas c){
        button(c,0,2,t("active")+" "+snapshot.active().size(),!archived,()->list(false));
        button(c,1,2,t("archives")+" "+snapshot.history().size(),archived,()->list(true));
        if(!archived)line(c,"+ "+t("create"),false,this::createMore);
        var entries=archived?snapshot.history():snapshot.active();
        int rows=Math.max(1,(c.height()+c.y()-y)/row-1), pages=Math.max(1,(entries.size()+rows-1)/rows);
        worldPage=Math.min(worldPage,pages-1);
        if(entries.isEmpty())line(c,t("none"),false,()->list(!archived));
        for(int i=worldPage*rows;i<Math.min(entries.size(),(worldPage+1)*rows);i++){
            Entry e=entries.get(i);
            String prefix=e.started()?t("inProgress")+" ":e.purge()?t("queued")+" ":"";
            line(c,prefix+title(e),!archived&&current(e),()->{target=e;go(Screen.DETAIL);});
        }
        if(pages>1){button(c,0,2,"‹ "+(worldPage+1)+"/"+pages,false,()->worldPage=Math.max(0,worldPage-1));
            button(c,1,2,"›",false,()->worldPage=Math.min(pages-1,worldPage+1));}
    }
    private void detail(PhoneCanvas c){
        line(c,"‹ "+title(target),false,()->go(archived?Screen.ARCHIVES:Screen.MANAGE));
        if(target.started()){line(c,t("inProgress"),false,()->list(true));return;}
        if(target.purge()){
            line(c,t("purgeAtBoot"),false,()->list(true));
            line(c,t("undo"),true,()->send(6,0));return;
        }
        if(archived){
            line(c,t("restore"),true,()->send(1,0));
            line(c,t("purge"),false,()->confirm(2));return;
        }
        if(current(target))line(c,t("spawn"),false,()->TabletNetwork.toServer(new C2SArchivePacket(1)));
        else line(c,t("select"),true,()->send(0,0));
        if(target.terrain()==Terrain.RESOURCE){
            if(target.template()==Template.QUARRY)line(c,"320×320 · Y-64..255",false,()->{});
            line(c,t("reset")+" · "+(target.minutes()==0?t("off"):target.minutes()+t("minUnit"))+" ›",false,()->go(Screen.TIMER));
        }
        if(current(target)){
            line(c,t("rebuild"),false,()->confirm(5));line(c,t("archive"),false,()->confirm(4));
        }
    }
    private void people(PhoneCanvas c) {
        line(c,t("visit_row"),true,()->{edit=3;go(Screen.INPUT);}); if(last==null)return;
        button(c,0,2,t("add"),false,()->{edit=0;go(Screen.INPUT);});button(c,1,2,t("ban"),false,()->{edit=4;go(Screen.INPUT);});
        var ids=new ArrayList<>(bans?last.banned:last.members.keySet());
        line(c,t(bans?"bans":"friend_list")+" ("+ids.size()+")  ›",false,()->{bans=!bans;page=0;});
        int rows=Math.max(1,(c.height()+c.y()-y)/row-1),pages=Math.max(1,(ids.size()+rows-1)/rows);page=Math.min(page,pages-1);
        for(int i=page*rows;i<Math.min(ids.size(),(page+1)*rows);i++){
            UUID id=ids.get(i);var conn=Minecraft.getInstance().getConnection();var info=conn==null?null:conn.getPlayerInfo(id);
            String name=info==null?id.toString().substring(0,8):info.getProfile().getName();
            line(c,name+" · "+(bans?t("unban"):label("role",last.roleOf(id))),false,()->{selected=id;if(bans)member(5);else go(Screen.ROLE);});
        }
        if(pages>1){button(c,0,2,"‹ "+(page+1)+"/"+pages,false,()->page=Math.max(0,page-1));button(c,1,2,"›",false,()->page=Math.min(pages-1,page+1));}
    }
    private void member(int action){TabletNetwork.toServer(new C2SMemberActionPacket(selected,action));go(Screen.PEOPLE);}
    public boolean mouseClicked(double mx,double my,int button){
        if(button!=0)return false;
        if(last!=ClientTabletState.getAppData() || snapshot!=WorldList.get()){hits.clear();return true;}
        for(Hit h:hits)if(mx>=h.x&&mx<h.x+h.w&&my>=h.y&&my<h.y+h.h){h.action.run();return true;}return false;
    }
    public boolean capturesKeyboard(){return screen==Screen.INPUT || screen==Screen.TIMER;}
    public boolean charTyped(char ch,int mods){if(!capturesKeyboard())return false;
        if(screen==Screen.TIMER){if(ch>='0'&&ch<='9'&&input.length()<6)input+=ch;return true;}
        if(ch>=32&&input.length()<32)input+=ch;return true;}
    private void commit(){String name=input.trim();if(name.isEmpty())return;
        if(screen==Screen.TIMER){int m=Integer.parseInt(name);if(m<=TabletData.MAX_MINUTES)send(3,m);return;}
        if(edit==3)TabletNetwork.toServer(new C2SVisitPacket(name));else TabletNetwork.toServer(new C2SAddByNamePacket(name,edit));go(Screen.PEOPLE);}
    public boolean keyPressed(int key,int scan,int mods){if(!capturesKeyboard())return false;
        if(key==259&&!input.isEmpty())input=input.substring(0,input.length()-1);else if(key==257||key==335)commit();else if(key==256)go(screen==Screen.TIMER?Screen.DETAIL:Screen.PEOPLE);return true;}
}
