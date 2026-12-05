package MCS.customMusic;

import arc.Core;
import arc.audio.*;
import arc.files.*;
import arc.util.Log;

import java.nio.charset.*;
import java.util.*;
import java.util.regex.*;


public class MusicTools {
    private static final Pattern pattern = Pattern.compile("[^-0-9a-zA-Z -)(\\[\\]]");

    public static boolean isMusic(Fi fi){
        String extension = getExtension(fi);
        return extension.equalsIgnoreCase("ogg") || extension.equalsIgnoreCase("mp3") || extension.equalsIgnoreCase("wav");
    }

    /**
     * Returns the file name, including its extension, using the Android document provider when needed.
     * (Fuck Android!!!!)
     * */
    public static String getFileName(Fi fi){
        if(fi == null) return "";

        String name = fi.name();
        if(!Core.app.isAndroid() || !fi.extension().isEmpty()){
            return name;
        }

        Log.warn("无法直接获取文件名，尝试通过uri获取...");

        Object cursor = null;
        try{
            Class<?> uriClass = Class.forName("android.net.Uri");
            Object uri = uriClass.getMethod("parse", String.class).invoke(null, fi.path());
            Object resolver = Class.forName("android.content.Context")
                    .getMethod("getContentResolver").invoke(Core.app);
            cursor = Class.forName("android.content.ContentResolver")
                    .getMethod("query", uriClass, String[].class, String.class, String[].class, String.class)
                    .invoke(resolver, uri, new String[]{"_display_name"}, null, null, null);

            if(cursor != null){
                Class<?> cursorClass = Class.forName("android.database.Cursor");
                if((boolean)cursorClass.getMethod("moveToFirst").invoke(cursor)){
                    int index = (int)cursorClass.getMethod("getColumnIndex", String.class)
                            .invoke(cursor, "_display_name");
                    if(index >= 0){
                        String realName = (String)cursorClass.getMethod("getString", int.class).invoke(cursor, index);
                        if(realName != null && !realName.isEmpty()) return realName;
                    }
                }
            }
        }catch(Exception e){
            Log.err("Failed to getFileName: " + e);
        }finally{
            if(cursor != null){
                try{
                    Class.forName("android.database.Cursor").getMethod("close").invoke(cursor);
                }catch(Exception e){
                    Log.err("finally执行失败: " + e);
                }
            }
        }

        Log.warn("最终获取到的文件名:"+name);
        return name;
    }

    public static String getFileNameWithoutExtension(Fi fi){
        if(!Core.app.isAndroid()) return fi.nameWithoutExtension();
        String name = getFileName(fi);
        int dot = name.lastIndexOf('.');
        return dot < 0 ? name : name.substring(0, dot);
    }

    public static String getExtension(Fi fi){
        if(!Core.app.isAndroid()) return fi.extension();
        return getExtensionFromString(getFileName(fi));
    }

    private static String getExtensionFromString(String name){
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1);
    }

    public static boolean isSameMusic(Music current, Music music, boolean replace){
        if(current == null || music == null) return false;
        if(current == music) return true;
        if(replace){
            if(current.getLength() == music.getLength()){
                music = current;
                return true;
            }
        }else{
            return current.getLength() == music.getLength();
        }

        return false;
    }

    public static String getFolderName(String name){
        return name.equals("ambient") ? "a" : name.equals("dark") ? "d" : name.equals("boss") ? "b" : name;
    }

    public static String encodeString(String nameWithoutExtension){
        if(pattern.matcher(nameWithoutExtension).find()){
            return "encodeName_" + encodeName(nameWithoutExtension);
        }else{
            return nameWithoutExtension;
        }
    }
    public static String decodeFileName(Fi file){
        if(file == null) return "";
        String realName = getFileNameWithoutExtension(file);
        int index = realName.lastIndexOf("__");
        if(index < 0) return realName;
        if(!realName.startsWith("encodeName_")) return realName.substring(0, index);

        return decodeName(realName.substring(("encodeName_").length(), index));
    }
    private static String encodeName(String input){
        if(input == null) return null;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(input.getBytes(StandardCharsets.UTF_8));
    }
    private static String decodeName(String input){
        if(input == null || input.length() <= 1) return input;
        try{
            return new String(Base64.getUrlDecoder().decode(input), StandardCharsets.UTF_8);
        }catch(IllegalArgumentException ignore){
            return input;
        }
    }
}
