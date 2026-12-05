package MCS.customMusic;

import arc.files.Fi;
import arc.Core;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import arc.util.Log;

import java.lang.reflect.Field;

public class AndroidFiUtils {

    /**
     * 从 Mindustry Android FileChooser 返回的 Fi 获取真实文件名
     */
    public static String getRealName(Fi fi) {
        if (fi == null) return null;

        try {
            Uri uri = null;
            Context context = null;

            // 遍历 Fi 匿名子类捕获的字段
            Class<?> clazz = fi.getClass();
            while (clazz != null) {
                for (Field field : clazz.getDeclaredFields()){
                    field.setAccessible(true);
                    Object value = field.get(fi);
                    if (value instanceof Uri) {
                        uri = (Uri)value;
                    }
                    if (value instanceof Context) {
                        context = (Context)value;
                    }
                }
                clazz = clazz.getSuperclass();
            }

            // 通过原始 Uri 查询文件名
            if (uri != null && context != null) {
                try (Cursor cursor = context.getContentResolver().query(
                        uri,
                        new String[]{OpenableColumns.DISPLAY_NAME},
                        null,
                        null,
                        null
                )) {
                    if (cursor != null && cursor.moveToFirst()) {
                        int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                        if (index >= 0) {
                            String name = cursor.getString(index);
                            if (name != null && !name.isEmpty()) {
                                return name;
                            }
                        }
                    }
                }
            }

        } catch (Exception e) {
            Log.err("遇到错误");
        }

        // 无法获取时回退到原始名称
        Log.err("无法获取");
        return fi.name();
    }
}