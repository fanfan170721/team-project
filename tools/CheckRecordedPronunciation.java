import com.wordtrail.data.OfflinePronunciationClient;
import com.wordtrail.entity.PronunciationClip;
import java.io.*;
import java.nio.file.*;
import javax.sound.sampled.*;
import javazoom.jl.decoder.*;

/** Decodes bytes only. Never opens an audio device. Run with the packaged JAR on the classpath. */
class CheckRecordedPronunciation {
    public static void main(String[] args) throws Exception {
        byte[] bytes;
        if((args.length==2 || args.length==3 || args.length==4) && args[0].equals("--word")) {
            String accent=args.length>=3 ? args[2] : "en-US";
            OfflinePronunciationClient speech=args.length==4 ? new OfflinePronunciationClient(Path.of(args[3])) : new OfflinePronunciationClient();
            PronunciationClip clip=speech.fetch(args[1],accent);
            if(args.length==4 && (!clip.source().contains("Piper") || !clip.accent().equals(accent))) {
                throw new IllegalStateException("The packaged neural voice was not used.");
            }
            bytes=clip.audio();
            System.out.println("Synthesized: "+args[1]+" | "+clip.accent()+" | "+clip.source()+" | "+clip.license());
        } else {
            bytes=Files.readAllBytes(Path.of(args[0]));
        }
        int samples=0;
        if(bytes[0]=='O' || bytes[0]=='R') {
            try(AudioInputStream encoded=AudioSystem.getAudioInputStream(new ByteArrayInputStream(bytes))) {
                AudioFormat source=encoded.getFormat();
                AudioFormat pcm=new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,source.getSampleRate(),16,
                        source.getChannels(),source.getChannels()*2,source.getSampleRate(),false);
                try(AudioInputStream decoded=AudioSystem.getAudioInputStream(pcm,encoded)) {
                    byte[] pcmBytes=decoded.readNBytes(4*1024*1024);
                    boolean signal=false;
                    for (byte sample : pcmBytes) { if (sample != 0) { signal=true; break; } }
                    if (!signal) { throw new IllegalStateException("Silent recording."); }
                    samples=pcmBytes.length;
                }
            }
        } else {
            Bitstream stream=new Bitstream(new ByteArrayInputStream(bytes));
            Decoder decoder=new Decoder(); Header frame;
            while((frame=stream.readFrame())!=null) {
                samples+=((SampleBuffer)decoder.decodeFrame(frame,stream)).getBufferLength();
                stream.closeFrame();
            }
            stream.close();
        }
        if(samples<100) { throw new IllegalStateException("Recording did not decode."); }
        System.out.println("PASS: decoded "+samples+" samples/bytes silently; no audio device was opened.");
    }
}
