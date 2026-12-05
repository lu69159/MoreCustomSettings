package MCS.customMusic;

import arc.audio.*;
import arc.files.*;
import arc.struct.*;
import arc.util.*;
import mindustry.gen.*;

import static MCS.customMusic.MusicTools.*;
import static arc.Core.settings;
import static mindustry.Vars.*;

public abstract class MusicSeq{
    final String name;
    Fi folder;
    Seq<Music> originalMusics;
    boolean isNamed;

    public @Nullable Music namedMusic;
    public Seq<Music> musics = new Seq<>();

    public MusicSeq(String name, Fi folder, Music goalNamedMusic){
        this(name, folder, new Seq<>(), true);
    }
    public MusicSeq(String name, Fi folder, Seq<Music> goalMusics, Seq<Music> originalMusics){
        this(name, folder, originalMusics, false);
    }
    public MusicSeq(String name, Fi folder, Seq<Music>originalMusics, boolean isNamed){
        this.name = name;
        this.folder = folder;
        this.originalMusics = originalMusics;
        this.isNamed = isNamed;

        if(!folder.exists()) folder.mkdirs();
        loadCustom();
    }

    public void dispose(){
        if(namedMusic != null) namedMusic.dispose();
        for(var m : musics){
            m.dispose();
        }
    }

    public void loadCustom(){
        dispose();
        namedMusic = null;
        musics.clear();
        if(isNamed){
            for(Fi file : folder.seq()){
                if(isMusic(file) && file.name().lastIndexOf("__") != -1){
                    if(decodeFileName(file).equals(name)){
                        try{
                            namedMusic = new Music(file){
                                @Override
                                public void setLooping(boolean isLooping){}
                            };
                            Log.info("Loaded " + name + " music.");
                            break;
                        }catch(Exception e){
                            ui.showException(e);
                            Log.err("Failed to load " + name + " music, because " + e.getMessage());
                        }
                    }
                }
            }
            if(namedMusic == null) Log.warn(name + " music is null");
        }else{
            for(Fi file : folder.seq()){
                if(isMusic(file) && file.name().lastIndexOf("__") != -1){
                    try{
                        musics.add(new Music(file){
                            @Override
                            public void setLooping(boolean isLooping){}
                        });
                        Log.info("Loaded " + name + " music: " + decodeFileName(file));
                    }catch(Exception e){
                        ui.showException(e);
                        Log.err("Failed to load " + name + " music: " + decodeFileName(file) + ", because " + e.getMessage());
                    }
                }else{
                    Log.warn(file.name() + " in " + name + " folder is not a valid music file.");
                }
            }
        }
        setMusics(settings.getBool("enableCustomMusic", false));
    }

    /**
     * abstract in actually
     */
    public void setMusics(boolean isCustom){}



    protected Seq<Music> getMusics(boolean isCustom){
        return isCustom ? musics : originalMusics;
    }
    protected Music getNamedMusic(boolean isCustom){
        if(isCustom && namedMusic != null) return namedMusic;
        else if(name.equals("menu")) return Musics.menu;
        else if(name.equals("editor")) return Musics.editor;
        else return Musics.launch;
    }
}
