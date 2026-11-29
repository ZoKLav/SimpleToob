package com.simpletoob.app;

import android.content.Context;
import java.util.*;
import org.schabi.newpipe.extractor.stream.*;

// -----------------------------------------------------------------------------
// AudioTrackPolicy
// -----------------------------------------------------------------------------
/** Original role outranks bitrate. No UI language, content locale or device region enters this policy. */
final class AudioTrackPolicy {
    private AudioTrackPolicy(){}
    static int role(AudioStream stream){AudioTrackType type=stream.getAudioTrackType();return type==AudioTrackType.ORIGINAL?4:type==null?3:type==AudioTrackType.SECONDARY?2:type==AudioTrackType.DUBBED?1:0;}
    static String key(AudioStream stream){String id=stream.getAudioTrackId();if(id!=null&&!id.isEmpty())return id;return (stream.getAudioLocale()==null?"und":stream.getAudioLocale().toLanguageTag())+":"+(stream.getAudioTrackType()==null?"unknown":stream.getAudioTrackType().name());}
    static List<AudioStream> selected(List<AudioStream> streams,String explicit){
        if(streams.isEmpty())return Collections.emptyList();String chosen=explicit;
        if(chosen==null||chosen.isEmpty()||streams.stream().noneMatch(s->key(s).equals(explicit))){AudioStream best=Collections.max(streams,Comparator.comparingInt(AudioTrackPolicy::role).thenComparingInt(AudioStream::getAverageBitrate).thenComparing(AudioTrackPolicy::key));chosen=key(best);}
        List<AudioStream> result=new ArrayList<>();for(AudioStream stream:streams)if(key(stream).equals(chosen))result.add(stream);return result;
    }
    static List<AudioStream> tracks(List<AudioStream> streams){LinkedHashMap<String,AudioStream> tracks=new LinkedHashMap<>();for(AudioStream stream:streams){String key=key(stream);AudioStream previous=tracks.get(key);if(previous==null||previous.getAverageBitrate()<stream.getAverageBitrate())tracks.put(key,stream);}List<AudioStream> result=new ArrayList<>(tracks.values());result.sort(Comparator.comparingInt(AudioTrackPolicy::role).reversed().thenComparing(AudioTrackPolicy::key));return result;}
}

// -----------------------------------------------------------------------------
// AudioTrackLabels
// -----------------------------------------------------------------------------
final class AudioTrackLabels {
    private AudioTrackLabels(){}
    static String label(Context context,AudioStream stream){AudioTrackType type=stream.getAudioTrackType();String kind=type==AudioTrackType.ORIGINAL?"Original audio":type==AudioTrackType.DUBBED?"Dubbed audio":type==AudioTrackType.DESCRIPTIVE?"Audio description":type==AudioTrackType.SECONDARY?"Alternate audio":"Unlabelled audio";String language=stream.getAudioLocale()==null?(stream.getAudioTrackName()==null||stream.getAudioTrackName().isEmpty()?I18n.text(context,"Unknown language"):stream.getAudioTrackName()):stream.getAudioLocale().getDisplayName(AppLanguage.locale(context));return I18n.text(context,kind)+" · "+language;}
    static String[] labels(Context context,java.util.List<AudioStream> tracks){String[] result=new String[tracks.size()];for(int i=0;i<result.length;i++)result[i]=label(context,tracks.get(i));return result;}
}

// -----------------------------------------------------------------------------
// PlaybackPolicy
// -----------------------------------------------------------------------------
final class PlaybackPolicy {
    private PlaybackPolicy(){}
    public static boolean avc(String codec){return codec!=null&&(codec.toLowerCase(java.util.Locale.ROOT).startsWith("avc")||codec.toLowerCase(java.util.Locale.ROOT).contains("h264"));}
    public static long score(int height,String codec,boolean combined,String preference,int max){
        long under=height<=max?1_000_000L:0;long size=height<=max?height:10000-height;
        long preferred=preference.equals("AVC first")&&avc(codec)?100_000_000L:preference.equals("VP9 first")&&codec!=null&&codec.startsWith("vp9")?100_000_000L:0;
        return preferred+under+size*10+(combined?1:0);
    }
}
