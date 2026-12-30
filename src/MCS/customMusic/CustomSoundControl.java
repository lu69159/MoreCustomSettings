package MCS.customMusic;


import arc.*;
import arc.audio.*;
import arc.files.*;
import arc.math.*;
import arc.struct.*;
import arc.util.*;
import mindustry.audio.*;
import mindustry.gen.*;
import mindustry.type.*;

import static arc.Core.settings;
import static mindustry.Vars.*;
import static mindustry.game.EventType.*;
import static MCS.MCS_EventType.*;
import static MCS.customMusic.MusicTools.*;

public class CustomSoundControl extends SoundControl{
    private boolean preview = false;
    private boolean enabled, disabledLogic;
    private boolean fromLogic;
    private float logicTimer = 0f;
    @Nullable Music lastLogicMusic;

    public @Nullable Music previewMusic;
    public MusicMode mode;

    public Seq<Music> allInGameMusic = new Seq<>();
    public @Nullable Music menuMusic, editorMusic;
    public ObjectMap<Planet, Music> planetMusicMap = new ObjectMap<>();

    public CustomMusicLoader musicLoader;

    public float position = 0f;

    public CustomSoundControl(){
        mode = MusicMode.valueOf(settings.getString("MCS-musicMode", "normal"));
        enabled = settings.getBool("enableCustomMusic", false);
        disabledLogic = settings.getBool("disableLogicMusic", false);
        musicLoader = new CustomMusicLoader(this);
        reloadAllInGameMusic();

        Events.on(MusicBarChangeEvent.class, e -> {
            if(e.enabled){
                mode = MusicMode.valueOf(settings.getString("MCS-musicMode", "normal"));
            }else{
                if(state.rules.disableMusic) state.rules.disableMusic = false;
                mode = MusicMode.normal;
            }
        });
        Events.on(CustomMusicChangeEvent.class, e -> {
            enabled = e.enabled;
            musicLoader.set(e.enabled);
            if(current != null){
                current.stop();
                current = null;
            }
            reloadAllInGameMusic();
            Events.fire(new RebuildMusicBarEvent());
        });
        Events.on(MusicLogicChangeEvent.class, e -> disabledLogic = e.enabled);
    }

    @Override
    public void update(){
        boolean paused = state.isGame() && Core.scene.hasDialog();
        boolean playing = state.isGame();
        //check if current track is finished
        if(current != null && !current.isPlaying()){
            current = null;
            fade = 0f;
        }

        if(timer.get(1, 30f)){
            Core.audio.soundBus.fadeFilterParam(0, Filters.paramWet, paused ? 1f : 0f, 0.4f);
        }

        //play/stop ordinary effects
        if(playing != wasPlaying){
            wasPlaying = playing;

            if(playing){
                Core.audio.soundBus.play();
                setupFilters();
            }else{
                //stopping a single audio bus stops everything else, yay!
                Core.audio.soundBus.stop();
                //play music bus again, as it was stopped above
                Core.audio.musicBus.play();

                Core.audio.soundBus.play();
            }
        }

        Core.audio.setPaused(Core.audio.soundBus.id, state.isPaused());

        if(keepSilent){
            keepSilent = false;
            stop();
        }else if(preview && previewMusic != null){
            if(current != previewMusic){
                if(current != null) current.stop();
                current = previewMusic;
                current.setVolume(Core.settings.getInt("musicvol") / 100f);
                current.setLooping(false);
                current.play();
            }
        }else if(state.isMenu()){
            silenced = false;
            if(position != 0) position = 0f;
            if(ui.planet.isShown()){
                if(enabled && planetMusicMap.get(ui.planet.state.planet) != null){
                    if(current != null && isSameMusic(current, planetMusicMap.get(ui.planet.state.planet), true)){
                        play(current);
                    }else{
                        play(planetMusicMap.get(ui.planet.state.planet));
                    }
                }else{
                    play(ui.planet.state.planet.launchMusic);
                }
            }else if(ui.editor.isShown()){
                if(enabled && editorMusic != null){
                    play(editorMusic);
                }else{
                    play(Musics.editor);
                }
            }else{
                if(enabled && menuMusic != null){
                    play(menuMusic);
                }else{
                    play(Musics.menu);
                }
            }
        }else if(state.rules.editor){
            silenced = false;
            if(enabled && editorMusic != null){
                play(editorMusic);
            }else{
                play(Musics.editor);
            }
        }else{
            silence();

            if(logicTimer > 0) logicTimer -= Time.delta;

            if(!state.rules.disableMusic){
                if(settings.getBool("instantChangeBossMusic", false) && state.boss() != null){
                    if(current == null){
                        var bm = getBossMusic().random(lastRandomPlayed);
                        playOnce(bm);
                        if(current == bm) silenced = true;
                    }else if(!getBossMusic().contains(current)){
                        fade = Mathf.clamp(fade - Time.delta / foutTime);
                        current.setVolume(fade * volumeMultiplier());
                        if(fade <= 0.01f){
                            current.stop();
                            current = null;
                            var bm = getBossMusic().random(lastRandomPlayed);
                            playOnce(bm);
                            if(current == bm) silenced = true;
                        }
                    }
                }else{
                    if(alwaysPlayMusic()){
                        playByMode();
                    }
                    else if(Time.timeSinceMillis(lastPlayed) > 1000 * musicInterval / 60f) {
                        //chance to play it per interval
                        if (Mathf.chance(musicChance)) {
                            lastPlayed = Time.millis();
                            playByMode();
                        }
                    }

                    if(fade < 1f && current != null && allInGameMusic.contains(current)){
                        fade = Mathf.clamp(fade + Time.delta / foutTime);
                        current.setVolume(fade * volumeMultiplier());
                    }
                }
            }
        }
        updateLoops();
    }

    @Override
    protected float volumeMultiplier() {
        return Core.settings.getInt("musicvol") / 100f * Mathf.clamp(state.rules.musicVolume, 0f, 5f);
    }

    public void playByMode(){
        if(current != null) return;
        if(mode == MusicMode.seq){
            if(allInGameMusic.indexOf(lastRandomPlayed) < 1){
                playRandom();
            }else{
                int nextIndex = allInGameMusic.indexOf(lastRandomPlayed) + 1 < allInGameMusic.size ? allInGameMusic.indexOf(lastRandomPlayed) + 1 : 0;
                playOnce(allInGameMusic.get(nextIndex));
            }
        }else if(mode == MusicMode.loop){
            if(lastRandomPlayed != null && allInGameMusic.contains(lastRandomPlayed)) playOnce(lastRandomPlayed);
            else playRandom();
        }else if(mode == MusicMode.shuf){
            playOnce(allInGameMusic.random(lastRandomPlayed));
        }else if(mode == MusicMode.normal){
            playRandom();
        }
    }

    @Override
    public void playMusic(Music music, boolean interrupt){
        if(disabledLogic && calledFromLogic(music)) return;
        super.playMusic(music, interrupt);
    }

    private boolean calledFromLogic(Music music){
        if(logicTimer > 0 && music != null && music == lastLogicMusic) return fromLogic;
        logicTimer = 60f;
        for(StackTraceElement frame : Thread.currentThread().getStackTrace()){
            if("mindustry.logic.LExecutor$PlayMusicI".equals(frame.getClassName())
                    && "run".equals(frame.getMethodName())){
                fromLogic = true;
                return true;
            }
        }
        fromLogic = false;
        return false;
    }

    @Override
    protected Seq<Music> getAmbientMusic() {
        if(enabled){
            return ambientMusic;
        }else{
            return super.getAmbientMusic();
        }
    }
    @Override
    protected Seq<Music> getDarkMusic() {
        if(enabled){
            return darkMusic;
        }else{
            return super.getDarkMusic();
        }
    }
    @Override
    protected Seq<Music> getBossMusic() {
        if(enabled){
            return bossMusic;
        }else{
            return super.getBossMusic();
        }
    }

    @Nullable
    public Music getLastRandomPlayed(){
        return lastRandomPlayed;
    }

    public void playPreView(Music music){
        if(music == null) return;
        if(!preview && current != null) lastRandomPlayed = current;
        preview = true;
        if(!isSameMusic(music, previewMusic, false)) previewMusic = music;
    }
    public void stopPreView(){
        if(preview){
            preview = false;
            if(current != null) current.stop();
            current = null;
            previewMusic.dispose();
            previewMusic = null;
        }
    }
    public boolean isPreview(){
        return preview;
    }

    @Override
    protected void reload(){
        current = null;
        fade = 0f;

        for(var sound : Core.assets.getAll(Sound.class, new Seq<>())){
            var file = Fi.get(Core.assets.getAssetFileName(sound));
            if(file.parent().name().equals("ui")){
                sound.setBus(uiBus);
            }
        }

        Events.fire(new MusicRegisterEvent());
    }

    public void reloadAllInGameMusic(){
        allInGameMusic.clear();
        Seq<Music> tmp = Seq.withArrays(ambientMusic, darkMusic, bossMusic);
        for(var m : tmp){
            if(!allInGameMusic.contains(music -> isSameMusic(m, music, false))){
                allInGameMusic.add(m);
            }
        }
        allInGameMusic.sortComparing(music -> decodeFileName(music.file));
    }
}
