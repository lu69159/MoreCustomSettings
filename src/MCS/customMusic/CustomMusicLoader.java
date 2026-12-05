package MCS.customMusic;

import arc.*;
import arc.audio.*;
import arc.files.*;
import arc.struct.*;
import arc.util.*;
import mindustry.gen.*;
import mindustry.ui.*;

import static MCS.MCS_EventType.*;
import static MCS.customMusic.MusicTools.*;
import static arc.Core.settings;
import static mindustry.Vars.*;

public class CustomMusicLoader {
    public Fi musicFolder, tmp;
    public MusicSeq menu, editor, ambient, dark, boss;
    public Seq<MusicSeq> planets = new Seq<>();
    final CustomSoundControl sound;

    //TODO：ambient, dark, boss对应名称直接改为文件夹名，避免重复转换
    public CustomMusicLoader(CustomSoundControl sound){
        this.sound = sound;
        musicFolder = Core.settings.getDataDirectory().child("MCS-music");
        init();

        tmp = musicFolder.child("tmp");
        tmp.mkdirs();

        Events.on(ImportMusicEvent.class, e -> importMusic(e.name));
        Events.on(MoveMusicEvent.class, e -> moveMusic(e.music.file, e.name, e.isCopied, false));
    }

    public void init(){
        menu = new MusicSeq("menu", musicFolder, sound.menuMusic){
            @Override
            public void setMusics(boolean isCustom) {
                sound.menuMusic = getNamedMusic(isCustom);
            }
        };
        editor = new MusicSeq("editor", musicFolder, sound.editorMusic){
            @Override
            public void setMusics(boolean isCustom){
                sound.editorMusic = getNamedMusic(isCustom);
            }
        };
        ambient = new MusicSeq("ambient", musicFolder.child("a"), sound.ambientMusic, Seq.with(Musics.game1, Musics.game3, Musics.game6, Musics.game8, Musics.game9, Musics.fine)){
            @Override
            public void setMusics(boolean isCustom) {
                sound.ambientMusic = getMusics(isCustom);
            }
        };
        dark = new MusicSeq("dark", musicFolder.child("d"), sound.darkMusic, Seq.with(Musics.game2, Musics.game5, Musics.game7, Musics.game4)){
            @Override
            public void setMusics(boolean isCustom) {
                sound.darkMusic = getMusics(isCustom);
            }
        };
        boss = new MusicSeq("boss", musicFolder.child("b"), sound.bossMusic, Seq.with(Musics.boss1, Musics.boss2, Musics.game2, Musics.game5)){
            @Override
            public void setMusics(boolean isCustom) {
                sound.bossMusic = getMusics(isCustom);
            }
        };

        sound.planetMusicMap.clear();
        for(var p : content.planets()){
            if(!p.accessible) continue;
            planets.add(new MusicSeq(p.name, musicFolder.child("planets"), sound.planetMusicMap.get(p)){
                @Override
                public void setMusics(boolean isCustom) {
                    sound.planetMusicMap.put(content.planet(name), getNamedMusic(isCustom));
                }
            });
        }
    }

    public void reload(String name){
        if(name.equals("planets") || content.planets().find(p -> p.name.equals(name)) != null){
            sound.planetMusicMap.clear();
            for(var m : planets){
                m.loadCustom();
            }
        }else{
            var seq = Seq.with(menu, editor, ambient, dark, boss).find(ms -> ms.name.equals(name));
            if(seq != null){
                seq.loadCustom();
                sound.reloadAllInGameMusic();
            }
            else ui.showException(new Exception("Failed to reload: Not such musicSeq found"));
        }
    }
    public void reloadAll(){
        menu.loadCustom();
        editor.loadCustom();
        ambient.loadCustom();
        dark.loadCustom();
        boss.loadCustom();

        sound.planetMusicMap.clear();
        for(var p : planets){
            p.loadCustom();
        }
        sound.reloadAllInGameMusic();
    }

    public void set(boolean isCustom){
        menu.setMusics(isCustom);
        editor.setMusics(isCustom);
        ambient.setMusics(isCustom);
        dark.setMusics(isCustom);
        boss.setMusics(isCustom);
        for(var m : planets){
            m.setMusics(isCustom);
        }
    }

    public void delete(){
        musicFolder.deleteDirectory();
        menu.dispose();
        editor.dispose();
        ambient.dispose();
        dark.dispose();
        boss.dispose();
        sound.planetMusicMap.clear();
        for(var p : planets){
            p.dispose();
        }
        init();
        sound.reloadAllInGameMusic();
    }

    public void renameMusic(Music m, String newName){
        try{
            if(decodeFileName(m.file).equals("menu")){
                settings.put("MCSmenuMusicName", newName);
            }
            else if(decodeFileName(m.file).equals("editor")){
                settings.put("MCSeditorMusicName", newName);
            }
            else{
                boolean[] isPlanetMusic = { false };
                planets.each(p -> {
                    if(p.namedMusic == m){
                        settings.put("MCSplanetMusicName-" + p.name, newName);
                        isPlanetMusic[0] = true;
                    }
                });
                if(isPlanetMusic[0]) return;

                m.file.moveTo(m.file.parent().child(encodeString(newName) + "__" + m.file.length() + "." + m.file.extension()));
                reload(m.file.parent().name());
                Events.fire(new RebuildMusicBarEvent());
            }
            Events.fire(new RebuildMusicListEvent());
        }catch(Exception e){
            ui.showException(e);
        }
    }
    public void moveMusic(Fi from, String name, boolean isCopied, boolean isDownloaded){
        boolean done = false;
        if(name.equals("ambient") || name.equals("dark") || name.equals("boss")){
            if(importMusicFromFi(Seq.with(from).toArray(), getFolderName(name),false, isCopied)) done = true;
        }else{
            if(importNamedMusicFromFi(Seq.with(from).toArray(), name, false, isCopied)) done = true;
        }
        if(done){
            if(!isDownloaded) ui.showInfo(isCopied ? "@importMusic.copied" : "@importMusic.moved");
            reloadAll();
            Events.fire(new RebuildMusicBarEvent());
            Events.fire(new RebuildMusicListEvent());
        }
    }
    public void importMusic(String name){
        if(name.equals("ambient") || name.equals("dark") || name.equals("boss")){
            FileChooser.open("ogg", "mp3", "wav").submitMulti(files -> {
                if(importMusicFromFi(files, getFolderName(name), true, true)){
                    ui.showInfo("@importMusic.imported");
                    reload(name);
                    Events.fire(new RebuildMusicBarEvent());
                }else{
                    ui.showErrorMessage("@importMusic.failed");
                }
            });
        }else{
            FileChooser.open("ogg", "mp3", "wav").submitMulti(files -> {
                if(importNamedMusicFromFi(files, name, true, true)){
                    ui.showInfo("@importMusic.imported");
                    reload(name);
                }else{
                    ui.showErrorMessage("@importMusic.failed");
                }
            });
        }
    }

    private boolean importMusicFromFi(Fi[] files, String folderName, boolean isImport, boolean isCopied){
        boolean successImported = true;
        for(var fi : files){
            String realName = getFileName(fi);
            if(!isMusic(fi)){
                ui.showErrorMessage("@musicSquare.unusableExt");
                Log.err("Invalid file: " + realName);
                successImported = false;
                break;
            }
            try{
                String extension = getExtension(fi);
                Fi folder = Core.settings.getDataDirectory().child("MCS-music").child(folderName);
                if(!folder.exists()) folder.mkdirs();

                Fi to = folder.child(encodeString(isImport ? getFileNameWithoutExtension(fi) : getMusicName(fi)) + "__" + fi.length() + "." + extension);
                if(isImport || isCopied) fi.copyTo(to);
                else fi.moveTo(to);
            }catch(Exception e){
                ui.showException(e);
                successImported = false;
            }
        }
        return successImported;
    }
    private boolean importNamedMusicFromFi(Fi[] files, String fileName, boolean isImport, boolean isCopied){
        boolean isPlanets = !fileName.equals("menu") && !fileName.equals("editor"),
                successImported = false;
        Fi folder = isPlanets ? musicFolder.child("planets") : musicFolder;
        if(!folder.exists()) folder.mkdirs();

        var fi = files[0];
        String realName = getFileName(fi);

        if(!isMusic(fi)){
            ui.showErrorMessage("@musicSquare.unusableExt");
            Log.err("Invalid file: " + realName);
            return false;
        }

        try{
            for(var f : folder.seq()){
                if(!f.isDirectory()){
                    if(decodeFileName(f).equals(fileName)) f.delete();
                }
            }

            String settingName = fileName.equals("menu") ? "MCSmenuMusicName" : fileName.equals("editor") ? "MCSeditorMusicName" : "MCSplanetMusicName-" + fileName;
            String extension = getExtension(fi);
            Fi to = folder.child(encodeString(fileName) + "__" + fi.length() + "." + extension);
            if(isImport){
                Core.settings.put(settingName, getFileNameWithoutExtension(fi));
                fi.copyTo(to);
            }else{
                Core.settings.put(settingName, getMusicName(fi));
                if(isCopied) fi.copyTo(to);
                else fi.moveTo(to);
            }
            successImported = true;
        }catch(Exception e){
            ui.showException(e);
        }
        return successImported;
    }

    public String getMusicName(Fi file){
        if(file == null) return "";
        String name = decodeFileName(file);
        if(file.parent().equals(musicFolder)) return settings.getString(name.equals("menu") ? "MCSmenuMusicName" : "MCSeditorMusicName", "unknown music");
        else if(file.parent().equals(musicFolder.child("planets"))) return settings.getString("MCSplanetMusicName-" + name, "unknown music");
        else return name;
    }

    public MusicSeq getMusicSeq(String name){
        var seq1 = Seq.with(menu, editor, ambient, dark, boss).find(s -> s.name.equals(name));
        if(seq1 != null) return seq1;
        else{
            return planets.find(s -> s.name.equals(name));
        }
    }
}
