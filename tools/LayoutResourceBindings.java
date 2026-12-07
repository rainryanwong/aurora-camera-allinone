import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipFile;

/** Read compiled layout references from the APK; obfuscated layout and dimen names can change independently. */
final class LayoutResourceBindings {
    private static final Pattern ENTRY=Pattern.compile("^\\s*resource (0x[0-9a-f]+) (\\S+).*");
    private static final Pattern XML=Pattern.compile("^\\s*\\([^)]*\\) \\(file\\) (\\S+) type=XML.*");
    private static final int ID=0x010100d0,WIDTH=0x010100f4,HEIGHT=0x010100f5;
    private final Map<String,Integer> byName=new HashMap<>();
    private final Map<Integer,List<String>> layouts=new HashMap<>();

    static void emit(String apk,int monitorLayout)throws IOException,InterruptedException {
        LayoutResourceBindings index=new LayoutResourceBindings();
        Path aapt=Path.of("D:/DevTools/AndroidSdk/build-tools/37.0.0/aapt2.exe");
        Process child=new ProcessBuilder(aapt.toString(),"dump","resources",apk).redirectErrorStream(true).start();
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(child.getInputStream(),StandardCharsets.UTF_8))){
            List<String> files=null;String line;
            while((line=reader.readLine())!=null){
                Matcher entry=ENTRY.matcher(line);
                if(entry.matches()){
                    String name=entry.group(2);int id=Integer.decode(entry.group(1));index.byName.put(name,id);
                    files=name.startsWith("layout/")?index.layouts.computeIfAbsent(id,k->new ArrayList<>()):null;
                } else if(files!=null){
                    Matcher xml=XML.matcher(line);
                    if(xml.matches())files.add(xml.group(1));
                }
            }
        }
        if(child.waitFor()!=0)throw new IOException("aapt2 could not read "+apk);
        try(ZipFile zip=new ZipFile(apk)){
            System.out.println("SOFT_SWITCH_LAYOUT\t"+index.layoutByRoot(zip, aapt, apk, "com.android.camera.ui.TopAlertSlideSwitchButton"));
            List<String> director=index.layouts.get(monitorLayout);
            if(director==null)throw new IOException("Missing native director monitor layout");
            System.out.println("DIRECTOR_TOP_COLOR\t"+java.util.Objects.requireNonNull(index.byName.get("color/top_config_color_mm")));
            System.out.println("DIRECTOR_DOLBY_ICON\t"+java.util.Objects.requireNonNull(index.byName.get("drawable/avd_true_colour_logo")));
            System.out.println("DIRECTOR_SHUTTER_ID\t"+java.util.Objects.requireNonNull(index.byName.get("id/shutter_button")));
            System.out.println("DIRECTOR_FILTER_THUMB_ID\t"+java.util.Objects.requireNonNull(index.byName.get("id/effect_item_image")));
            System.out.println("DIRECTOR_FILTER_INDICATOR_ID\t"+java.util.Objects.requireNonNull(index.byName.get("id/effect_item_selected_indicator")));
            System.out.println("DIRECTOR_FILTER_LIST_ID\t"+java.util.Objects.requireNonNull(index.byName.get("id/master_filter_list")));
            System.out.println("VIDEO_SETTING_TAG_INNER_ID\t"+java.util.Objects.requireNonNull(index.byName.get("id/video_tag")));
            System.out.println("CINE_MENU_ICON\t"+java.util.Objects.requireNonNull(index.byName.get("drawable/ic_mode_cinematic")));
            System.out.println("AP_ITEM_VALUE\t"+java.util.Objects.requireNonNull(index.byName.get("id/manually_item_value")));
            System.out.println("AP_ITEM_AUTO_ICON\t"+java.util.Objects.requireNonNull(index.byName.get("id/manually_item_value_image")));
            System.out.println("AP_ITEM_AUTO_TEXT\t"+java.util.Objects.requireNonNull(index.byName.get("id/manually_item_value_auto")));
            System.out.println("AP_ITEM_KEY\t"+java.util.Objects.requireNonNull(index.byName.get("id/manually_item_key")));
            System.out.println("AP_AUTO_ICON\t"+java.util.Objects.requireNonNull(index.byName.get("drawable/ic_professional_parameter_auto_normal")));
            System.out.println("AP_RESET_ICON\t"+java.util.Objects.requireNonNull(index.byName.get("drawable/ic_pro_panel_reset")));
            int width=index.uniqueDimension(zip,director,"iv_monitor_modify_layout",WIDTH);
            var galleryLayouts=new LinkedHashSet<String>();
            for(var group:index.layouts.values())galleryLayouts.addAll(group);
            int height=index.uniqueDimension(zip,galleryLayouts,"watermark_style_item_image",HEIGHT);
            System.out.println("DIRECTOR_MONITOR_SIZE\t"+width);
            System.out.println("WM_GALLERY_HEIGHT_ID\t"+height);
        }
    }

    private int uniqueDimension(ZipFile zip,Iterable<String> files,String name,int dimension)throws IOException{
        Integer viewId=byName.get("id/"+name);
        if(viewId==null)throw new IOException("Missing id/"+name);
        Set<Integer> matches=new LinkedHashSet<>();
        for(String file:files){
            var entry=zip.getEntry(file);
            if(entry==null)throw new IOException("Missing layout "+file);
            try(var input=zip.getInputStream(entry)){
                readReferences(input.readAllBytes(),viewId,dimension,matches);
            }
        }
        if(matches.size()!=1)throw new IOException("Expected one dimension for "+name+", found "+matches);
        int id=matches.iterator().next();
        if(byName.entrySet().stream().noneMatch(e->e.getValue()==id&&e.getKey().startsWith("dimen/")))
            throw new IOException(name+" size does not resolve to a dimension");
        return id;
    }

    private int layoutByRoot(ZipFile zip, Path aapt, String apk, String tag) throws IOException, InterruptedException {
        Set<Integer> found = new LinkedHashSet<>();
        for (var layout : layouts.entrySet()) {
            for (String path : layout.getValue()) {
                byte[] bytes;
                try (var input=zip.getInputStream(zip.getEntry(path))) { bytes=input.readAllBytes(); }
                // Limit XML decoding to layouts that actually reference this widget.
                if (!new String(bytes, StandardCharsets.UTF_8).contains(tag)
                        && !new String(bytes, StandardCharsets.UTF_16LE).contains(tag)) continue;
                Process child=new ProcessBuilder(aapt.toString(),"dump","xmltree","--file",path,apk).redirectErrorStream(true).start();
                String tree;
                try (var output=child.getInputStream()) { tree=new String(output.readAllBytes(),StandardCharsets.UTF_8); }
                if (child.waitFor()!=0) throw new IOException("Cannot read "+path);
                String first=tree.lines().map(String::strip).filter(line->line.startsWith("E: ")).findFirst().orElse("");
                if (first.startsWith("E: "+tag+" ") || first.equals("E: "+tag)) found.add(layout.getKey());
            }
        }
        if (found.size()!=1) throw new IOException("Ambiguous layout rooted at "+tag+": "+found);
        return found.iterator().next();
    }

    private static void readReferences(byte[] data,int target,int dimension,Set<Integer> matches)throws IOException{
        ByteBuffer b=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        if(b.remaining()<8||b.getShort(0)!=3)throw new IOException("Expected binary Android XML");
        int[] map=new int[0];
        for(int pos=Short.toUnsignedInt(b.getShort(2));pos<data.length;){
            int type=Short.toUnsignedInt(b.getShort(pos)),header=Short.toUnsignedInt(b.getShort(pos+2)),size=b.getInt(pos+4);
            if(header<8||size<header||size>data.length-pos)throw new IOException("Invalid XML chunk");
            if(type==0x0180){
                map=new int[(size-header)/4];
                for(int i=0;i<map.length;i++)map[i]=b.getInt(pos+header+4*i);
            }else if(type==0x0102){
                int ext=pos+header,first=ext+Short.toUnsignedInt(b.getShort(ext+8));
                int stride=Short.toUnsignedInt(b.getShort(ext+10)),count=Short.toUnsignedInt(b.getShort(ext+12));
                if(stride<20||first<ext||first+(long)stride*count>pos+size)throw new IOException("Invalid XML attributes");
                int id=0,value=0;
                for(int i=0;i<count;i++){
                    int attr=first+i*stride,idx=b.getInt(attr+4);
                    if(idx<0||idx>=map.length||b.get(attr+15)!=1)continue;
                    if(map[idx]==ID)id=b.getInt(attr+16);
                    if(map[idx]==dimension)value=b.getInt(attr+16);
                }
                if(id==target){if(value==0)throw new IOException("Layout size is not a reference");matches.add(value);}
            }
            pos+=size;
        }
    }
}
