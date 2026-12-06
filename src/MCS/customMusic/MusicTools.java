package MCS.customMusic;

import arc.audio.*;
import arc.files.*;
import arc.util.Log;

import java.io.*;
import java.nio.charset.*;
import java.util.*;
import java.util.regex.*;


public class MusicTools {
    private static final Pattern pattern = Pattern.compile("[^-0-9a-zA-Z -)(\\[\\]]");

    public static boolean isMusic(Fi fi){
        if(fi.isDirectory()) return false;
        String extension = getExtension(fi);
        return extension.equalsIgnoreCase("ogg") || extension.equalsIgnoreCase("mp3") || extension.equalsIgnoreCase("wav");
    }

    //部分安卓系统返回name()为uri格式: audio:1000...

    public static String getExtension(Fi fi){
        if(!fi.extension().isEmpty()) return fi.extension();
        else{
            try(InputStream in = fi.read()){
                return musicExtension(readNBytes(in, 12));
            }catch(IOException e){
                Log.err("Failed to read file extension: " + e.getMessage());
                return "";
            }
        }
    }

    /**
     *
     * @implNote 为兼容Android API 33以下版本而添加的函数
     */
    private static byte[] readNBytes(InputStream in, int len) throws IOException {
        if (len < 0) {
            throw new IllegalArgumentException("len < 0");
        }
        byte[] result = new byte[len];
        int total = 0;
        while (total < len) {
            int n = in.read(result, total, len - total);
            if (n == -1) {
                break;
            }
            if (n == 0) {
                int b = in.read();
                if (b == -1) {
                    break;
                }
                result[total++] = (byte) b;
            } else {
                total += n;
            }
        }
        return total == len ? result : java.util.Arrays.copyOf(result, total);
    }

    public static String musicExtension(byte[] d){
        if(d == null || d.length < 12) return "";
        int b0 = d[0] & 0xFF, b1 = d[1] & 0xFF;
        if(b0 == 'I' && b1 == 'D' && d[2] == '3') return "mp3";       // ID3
        if(b0 == 0xFF && (b1 & 0xE0) == 0xE0) return "mp3";            // MPEG
        if(b0 == 'O' && b1 == 'g' && d[2] == 'g' && d[3] == 'S') return "ogg";
        if(b0 == 'R' && b1 == 'I' && d[2] == 'F' && d[3] == 'F' && d[8] == 'W' && d[9] == 'A' && d[10] == 'V' && d[11] == 'E') return "wav";
        return "";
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

    public static String encodeString(String nameWithoutExtension){
        if(pattern.matcher(nameWithoutExtension).find()){
            return "encodeName_" + encodeName(nameWithoutExtension);
        }else{
            return nameWithoutExtension;
        }
    }
    public static String decodeFileName(Fi file){
        if(file == null) return "";
        String realName = file.nameWithoutExtension();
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
