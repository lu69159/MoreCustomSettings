package MCS.musicSquare.sources;

import MCS.customMusic.CustomSoundControl;
import arc.Core;
import arc.files.*;
import arc.func.*;
import arc.util.*;

import static MCS.customMusic.MusicTools.*;
import static MCS.musicSquare.sources.Provider.*;
import static mindustry.Vars.*;

public class Track{
    public String url;
    public String pic;
    public String artist;
    public String name;
    public @Nullable ProviderParser.TmpTrack cache;

    private boolean isUsableExtension(byte[] d){
        String extension = musicExtension(d);
        return extension.equals("mp3") || extension.equals("ogg") || extension.equals("wav");
    }

    public void downloadToTmp(Cons<Fi> done, Cons<Throwable> err, boolean isPreview){
        var sound = (CustomSoundControl)control.sound;
        if(!isPreview) ui.loadfrag.show("@downloading");

        var existed = sound.musicLoader.tmp.seq().find(fi -> decodeFileName(fi).equals(artist + " - " + name) && getFileNameWithoutExtension(fi).lastIndexOf("__") >= 0 && getFileNameWithoutExtension(fi).endsWith(String.valueOf(this.hashCode())));
        if(existed != null && existed.length() > 0){
            done.get(existed);
            return;
        }

        if(!isSafeUrl(url) && cache != null){
            Core.executor.submit(() -> {
                cache.update();
                url = cache.url;
                pic = cache.pic;
                artist = cache.artist;
                if(!isSafeUrl(url)){
                    Core.app.post(() -> {
                        if(!isPreview) ui.loadfrag.hide();
                        done.get(null);
                    });
                    return;
                }
                Http.get(url).timeout(Core.settings.getInt("musicSquare-timeout", 15) * 1000).error(err).submit(res -> {
                    byte[] data = res.getResult();

                    if(!isUsableExtension(data)){
                        if(!isPreview) Core.app.post(() -> ui.loadfrag.hide());
                        done.get(null);
                        return;
                    }

                    String ext = musicExtension(data);
                    String sanitized = encodeString(artist + " - " + name);
                    var tmpMusic = sound.musicLoader.tmp.child(sanitized + "__" + this.hashCode() + "." + ext);
                    tmpMusic.writeBytes(data);
                    done.get(tmpMusic);
                });
            });
            return;
        }
        if(!isSafeUrl(url)){
            if(!isPreview) ui.loadfrag.hide();
            done.get(null);
            return;
        }
        Http.get(url).timeout(Core.settings.getInt("musicSquare-timeout", 15) * 1000).error(err).submit(res -> {
            byte[] data = res.getResult();

            if(!isUsableExtension(data)){
                if(!isPreview) Core.app.post(() -> ui.loadfrag.hide());
                done.get(null);
                return;
            }

            String ext = musicExtension(data);

            String sanitized = encodeString(artist + " - " + name);
            var tmpMusic = sound.musicLoader.tmp.child(sanitized + "__" + this.hashCode() + "." + ext);
            tmpMusic.writeBytes(data);
            done.get(tmpMusic);
        });
    }

    public void download(String name){
        downloadToTmp(fi -> {
            Core.app.post(() -> {
                if(fi == null){
                    ui.showInfo("@musicSquare.unusableExt");
                    return;
                }
                var sound = (CustomSoundControl)control.sound;
                sound.musicLoader.moveMusic(fi, name, true, true);
                ui.loadfrag.hide();
                sound.musicLoader.reload(name);
                ui.showInfo("@musicSquare.downloaded");
            });
        },e -> Core.app.post(() -> {
            ui.loadfrag.hide();
            ui.showException(new Exception("Download error: " + e));
        }), false);
    }
}
