package MCS.customMusic;

import arc.Core;
import arc.audio.*;
import arc.files.*;

import java.io.File;
import java.nio.charset.*;
import java.util.*;
import java.util.regex.*;

import static mindustry.Vars.*;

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
        if(!name.startsWith("audio:") || !getExtensionFromString(name).isEmpty() || Core.app == null || !Core.app.isAndroid()){
            return name;
        }
        try{
            Class<?> uriClass = Class.forName("android.net.Uri");
            Object uri = uriClass.getMethod("parse", String.class).invoke(null, fi.path());
            Object resolver = Core.app.getClass().getMethod("getContentResolver").invoke(Core.app);
            Object cursor = resolver.getClass().getMethod("query", uriClass, String[].class, String.class, String[].class, String.class)
                .invoke(resolver, uri, new String[]{"_display_name"}, null, null, null);
            if(cursor == null) return name;

            try{
                Class<?> cursorClass = Class.forName("android.database.Cursor");
                if((Boolean)cursorClass.getMethod("moveToFirst").invoke(cursor)){
                    int column = (Integer)cursorClass.getMethod("getColumnIndex", String.class).invoke(cursor, "_display_name");
                    if(column >= 0){
                        String displayName = (String)cursorClass.getMethod("getString", int.class).invoke(cursor, column);
                        if(displayName != null && !displayName.isBlank()) return displayName;
                    }
                }
            }finally{
                Class.forName("android.database.Cursor").getMethod("close").invoke(cursor);
            }
        }catch(ReflectiveOperationException | RuntimeException ignored){
            // Keep the synthetic name so the caller can report the unsupported file clearly.
        }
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
