package com.aurora.camera.compat.filter;

import android.content.Context;
import com.aurora.camera.compat.Host;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import static de.robv.android.xposed.XposedHelpers.*;

/** Host render identities and resources for the Leica Looks catalog. */
public final class LeicaLooks273 {
    private static final class Look {
        final String name, title, tile, badge;
        final int slot;
        int ordinal, videoOrdinal;
        Look(String name,String title,String tile,String badge,int slot){
            this.name=name;this.title=title;this.tile=tile;this.badge=badge;this.slot=slot;
        }
    }
    private static final Look[] LOOKS = {
        new Look("L_BRIGHT", "color_effect_entry_lc_viv", "master_filter_vivid_mm", "ic_vector_lc_looks_filter_name_icon_vivid", 0),
        new Look("L_NATURAL", "color_effect_entry_lc_nat", "master_filter_natrural_mm", "ic_vector_lc_looks_filter_name_icon_natural", 0),
        new Look("LC_CHR", "color_effect_entry_lc_chr", "master_filter_lc_chr_mm", "ic_vector_lc_looks_filter_name_icon_chrome", 248),
        new Look("LC_CLS", "color_effect_entry_lc_cls", "master_filter_lc_cls_mm", "ic_vector_lc_looks_filter_name_icon_classic", 249),
        new Look("LC_CNT", "color_effect_entry_lc_cnt", "master_filter_lc_cnt_mm", "ic_vector_lc_looks_filter_name_icon_contemporary", 250),
        new Look("LC_ETN", "color_effect_entry_lc_etn", "master_filter_lc_ent_mm", "ic_vector_lc_looks_filter_name_icon_eternal", 251),
        new Look("LC_BRS", "color_effect_entry_lc_brs", "master_filter_lc_brs_mm", "ic_vector_lc_looks_filter_name_icon_brass", 252),
        new Look("LC_TEL", "color_effect_entry_lc_tel", "master_filter_lc_tel_mm", "ic_vector_lc_looks_filter_name_icon_teal", 253),
        new Look("L_DARK", "color_effect_entry_lc_bw_nat", "master_filter_color_monochrome_mm", "ic_vector_lc_looks_filter_name_icon_bwnat", 0),
        new Look("L_DARK_HIGH", "color_effect_entry_lc_bw_hc", "master_filter_color_monochrome_high_contrast_mm", "ic_vector_lc_looks_filter_name_icon_bwhc", 0),
        new Look("LC_IA", "color_effect_entry_lc_ia", "master_filter_lc_ia_mm", "ic_vector_lc_looks_filter_name_icon_ia", 254),
        new Look("L_BLUE", "color_effect_entry_lc_blue", "master_filter_color_blue_mm", "ic_vector_lc_looks_filter_name_icon_blue", 0)
    };
    private static final int VIDEO_BASE=0x41000000;
    private static final Map<Integer,Integer> VIDEO_RANKS=new HashMap<>();
    private static int[][] resources;
    private LeicaLooks273(){}

    static void prepare(Object[] nativeEnums){
        Map<String,Integer> nativeIds=new HashMap<>();
        for(Object item:nativeEnums){
            Enum<?> value=(Enum<?>)item;nativeIds.put(value.name(),value.ordinal());
        }
        for(Look look:LOOKS){
            Integer id=nativeIds.get(look.name);
            Integer video=look.slot==0?nativeIds.get("VIDEO_"+look.name):id;
            if(id==null||video==null)throw new IllegalStateException("Camera Leica look missing: "+look.name);
            look.ordinal=id;look.videoOrdinal=video;
        }
    }
    private static synchronized int[][] resources(Host host)throws ReflectiveOperationException{
        if(resources!=null)return resources;
        Context context=(Context)host.method("com.xiaomi.camera.basic.Global","getContext").invoke(null);
        int[][] ids=new int[LOOKS.length][3];
        for(int i=0;i<LOOKS.length;i++){
            Look look=LOOKS[i];
            ids[i][0]=host.field("Rh.e",look.title).getInt(null);
            ids[i][1]=context.getResources().getIdentifier(look.tile,"drawable",context.getPackageName());
            ids[i][2]=context.getResources().getIdentifier(look.badge,"drawable",context.getPackageName());
            if(ids[i][1]==0||ids[i][2]==0)throw new IllegalStateException("Camera Leica artwork missing: "+look.name);
        }
        return resources=ids;
    }
    public static int rank(int id){
        int ordinal=id&65535;
        for(int i=0;i<LOOKS.length;i++)if(LOOKS[i].ordinal==ordinal)return i;
        return Integer.MAX_VALUE;
    }
    public static boolean contains(int id){return rank(id)!=Integer.MAX_VALUE;}
    static int videoOrdinal(int value){
        int slot=value&65535;return (value&0xffff0000)==VIDEO_BASE&&slot>=248&&slot<=254?slot:0;
    }
    static int videoRank(int value){synchronized(VIDEO_RANKS){return VIDEO_RANKS.getOrDefault(value,Integer.MAX_VALUE);}}
    static String resource(int slot){return new String[]{"lut_l_chr","lut_l_cls","lut_l_cnt","lut_l_etn","lut_l_brs","lut_l_tel","lut_l_ia"}[slot-248];}
    private static Object find(List<?> rows,int still,int video){
        if(rows==null)return null;
        for(Object row:rows){
            int ordinal=(Integer)getObjectField(row,"b");
            if(ordinal==still||ordinal==video)return row;
        }
        return null;
    }
    private static void artwork(Object row,int[] ids){
        setIntField(row,"c",ids[0]);setIntField(row,"e",ids[1]);setIntField(row,"d",ids[2]);
    }
    static void applyVideo(Host host,List<Object> rows,List<?> rear)throws ReflectiveOperationException{
        Class<?> type=host.type("i3.b");
        int[][] icons=resources(host);
        for(int i=0;i<LOOKS.length;i++){
            Look look=LOOKS[i];int[] ids=icons[i];
            Object found=find(rows,look.ordinal,look.videoOrdinal);
            if(found==null&&look.slot==0){found=find(rear,look.ordinal,look.videoOrdinal);if(found!=null)rows.add(found);}
            if(found==null&&look.slot!=0){
                found=newInstance(type,7,look.ordinal,ids[0],ids[1],rows.size());
                setIntField(found,"n",VIDEO_BASE|look.slot);rows.add(found);
            }
            if(found==null)throw new IllegalStateException("Native Leica video filter missing: "+look.name);
            artwork(found,ids);
            synchronized(VIDEO_RANKS){VIDEO_RANKS.put((Integer)getObjectField(found,"n"),i);}
        }
    }
    static void apply(Host host,int category,List<Object> rows)throws ReflectiveOperationException{
        Class<?> type=host.type("i3.b");
        int[][] icons=resources(host);
        for(int i=0;i<LOOKS.length;i++){
            Look look=LOOKS[i];int[] ids=icons[i];
            Object found=find(rows,look.ordinal,look.ordinal);
            if(found==null){found=newInstance(type,category,look.ordinal,ids[0],ids[1],rows.size());rows.add(found);setIntField(found,"f",ids[1]);}
            artwork(found,ids);
        }
    }
}
