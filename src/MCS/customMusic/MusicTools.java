package MCS.customMusic;

import arc.Core;
import arc.audio.*;
import arc.files.*;
import arc.util.Log;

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
        if(!Core.app.isAndroid()){
            return name;
        }

        String path = fi.path();
        boolean contentUri = path.startsWith("content:");
        if(!contentUri && !fi.extension().isEmpty()){
            Log.err("NM，URI不对！");
            return name;
        }

        try{
            Class<?> uriClass = Class.forName("android.net.Uri");
            Object uri = uriClass.getMethod("parse", String.class).invoke(null, path);
            Object resolver = Core.app.getClass().getMethod("getContentResolver").invoke(Core.app);

            String originalName = queryDisplayName(resolver, uriClass, uri);
            Object mediaUri = getMediaStoreUri(uriClass, uri);
            String mediaName = mediaUri == null ? null : queryDisplayName(resolver, uriClass, mediaUri);

            String resolvedName = originalName;
            if(mediaName != null && (resolvedName == null || (isLikelyGeneratedName(resolvedName) && !isLikelyGeneratedName(mediaName)))){
                resolvedName = mediaName;
            }

            if(resolvedName == null || resolvedName.isBlank()) resolvedName = name;
            if(getExtensionFromString(resolvedName).isEmpty()){
                String mimeType = getMimeType(resolver, uriClass, uri);
                if(mimeType == null && mediaUri != null) mimeType = getMimeType(resolver, uriClass, mediaUri);
                String extension = getExtensionFromMimeType(mimeType);
                if(!extension.isEmpty()) resolvedName += "." + extension;
            }
            Log.info("这是读到的文件名:" + resolvedName);
            return resolvedName;
        }catch(ReflectiveOperationException | RuntimeException e){
            Log.err("Failed to read Android Uri name: " + e);
            return name;
        }
    }

    private static String queryDisplayName(Object resolver, Class<?> uriClass, Object uri){
        Object cursor = null;
        try{
            cursor = resolver.getClass().getMethod("query", uriClass, String[].class, String.class, String[].class, String.class)
                .invoke(resolver, uri, new String[]{"_display_name"}, null, null, null);
            if(cursor == null) return null;

            Class<?> cursorClass = Class.forName("android.database.Cursor");
            if(!(Boolean)cursorClass.getMethod("moveToFirst").invoke(cursor)) return null;
            int column = (Integer)cursorClass.getMethod("getColumnIndex", String.class).invoke(cursor, "_display_name");
            if(column < 0) return null;

            String value = (String)cursorClass.getMethod("getString", int.class).invoke(cursor, column);
            return value == null || value.isBlank() ? null : value;
        }catch(ReflectiveOperationException | RuntimeException ignored){
            return null;
        }finally{
            if(cursor != null){
                try{
                    Class.forName("android.database.Cursor").getMethod("close").invoke(cursor);
                }catch(ReflectiveOperationException | RuntimeException ignored){
                    // Ignore cursor close failures.
                }
            }
        }
    }

    private static Object getMediaStoreUri(Class<?> uriClass, Object uri){
        try{
            Class<?> mediaStoreClass = Class.forName("android.provider.MediaStore");
            Class<?> contextClass = Class.forName("android.content.Context");
            return mediaStoreClass.getMethod("getMediaUri", contextClass, uriClass).invoke(null, Core.app, uri);
        }catch(ReflectiveOperationException | RuntimeException ignored){
            // Unavailable on older Android versions and for Uris not backed by MediaStore.
            return null;
        }
    }

    private static String getMimeType(Object resolver, Class<?> uriClass, Object uri){
        try{
            return (String)resolver.getClass().getMethod("getType", uriClass).invoke(resolver, uri);
        }catch(ReflectiveOperationException | RuntimeException ignored){
            return null;
        }
    }

    private static String getExtensionFromMimeType(String mimeType){
        if(mimeType == null) return "";
        switch(mimeType.toLowerCase(Locale.ROOT)){
            case "audio/mpeg":
            case "audio/mp3":
                return "mp3";
            case "audio/ogg":
            case "application/ogg":
                return "ogg";
            case "audio/wav":
            case "audio/x-wav":
            case "audio/wave":
            case "audio/vnd.wave":
                return "wav";
            default:
                try{
                    Class<?> mimeTypeMapClass = Class.forName("android.webkit.MimeTypeMap");
                    Object mimeTypeMap = mimeTypeMapClass.getMethod("getSingleton").invoke(null);
                    String extension = (String)mimeTypeMapClass.getMethod("getExtensionFromMimeType", String.class).invoke(mimeTypeMap, mimeType);
                    return extension == null ? "" : extension;
                }catch(ReflectiveOperationException | RuntimeException ignored){
                    return "";
                }
        }
    }

    private static boolean isLikelyGeneratedName(String name){
        String baseName = name;
        int dot = baseName.lastIndexOf('.');
        if(dot > 0) baseName = baseName.substring(0, dot);
        return !baseName.isEmpty() && baseName.matches("\\d+");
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
