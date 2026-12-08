package com.neuroalz.service;

import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
public class SpeechToTextService {

    public String transcribeAudio(String audioFilename) throws Exception {
        Path audioPath = Paths.get("uploads/conversations/").resolve(audioFilename).toAbsolutePath().normalize();
        File audioFile = audioPath.toFile();

        if (!audioFile.exists()) {
            throw new Exception("Recorded audio file could not be found.");
        }

        // Check for ffmpeg
        String ffmpegCommand = null;
        
        String envFfmpegPath = System.getenv("FFMPEG_PATH");
        if (envFfmpegPath != null && !envFfmpegPath.trim().isEmpty()) {
            File envFile = new File(envFfmpegPath);
            if (envFile.exists() && envFile.isFile()) {
                ffmpegCommand = envFile.getAbsolutePath();
            }
        }
        
        if (ffmpegCommand == null) {
            Path localFfmpeg = Paths.get("tools", "ffmpeg", "ffmpeg.exe").toAbsolutePath().normalize();
            if (localFfmpeg.toFile().exists() && localFfmpeg.toFile().isFile()) {
                ffmpegCommand = localFfmpeg.toString();
            }
        }
        
        if (ffmpegCommand == null) {
            throw new Exception("FFmpeg is not installed or could not be found. Please configure FFmpeg before generating the memory.");
        }

        try {
            ProcessBuilder pbTest = new ProcessBuilder(ffmpegCommand, "-version");
            pbTest.redirectErrorStream(true);
            Process pTest = pbTest.start();
            pTest.waitFor();
            System.out.println("FFmpeg executable: " + ffmpegCommand);
            System.out.println("FFmpeg available: true");
        } catch (Exception e) {
            throw new Exception("FFmpeg is not installed or could not be found. Please configure FFmpeg before generating the memory.");
        }

        // Check for whisper
        Path whisperPath = Paths.get("whisper-bin", "main.exe").toAbsolutePath().normalize();
        if (!whisperPath.toFile().exists()) {
            throw new Exception("Local speech recognition is not available. Please start the Whisper service.");
        }

        Path modelPath = Paths.get("ggml-base.en.bin").toAbsolutePath().normalize();
        if (!modelPath.toFile().exists()) {
            throw new Exception("Local speech recognition model not found.");
        }

        System.out.println("[WHISPER] input file: " + audioPath.toString());
        System.out.println("[WHISPER] input size: " + audioFile.length());
        
        String inputFormat = audioFilename.substring(audioFilename.lastIndexOf('.') + 1);
        System.out.println("[WHISPER] input format: " + inputFormat);

        Path tempWav = Paths.get("uploads/conversations/").resolve(audioFilename + ".wav").toAbsolutePath().normalize();
        
        // Run FFmpeg to convert to 16kHz WAV
        ProcessBuilder pbFfmpeg = new ProcessBuilder(
                ffmpegCommand,
                "-y", // overwrite
                "-i", audioPath.toString(),
                "-ar", "16000",
                "-ac", "1",
                "-c:a", "pcm_s16le",
                tempWav.toString()
        );
        pbFfmpeg.redirectErrorStream(true);
        Process ffmpegProc = pbFfmpeg.start();
        ffmpegProc.waitFor();

        if (!tempWav.toFile().exists() || tempWav.toFile().length() == 0) {
            throw new Exception("Failed to convert audio using FFmpeg.");
        }
        
        System.out.println("[WHISPER] converted WAV: " + tempWav.toString());
        System.out.println("[WHISPER] transcription started...");

        // Run Whisper
        ProcessBuilder pbWhisper = new ProcessBuilder(
                whisperPath.toString(),
                "-m", modelPath.toString(),
                "-f", tempWav.toString(),
                "-otxt"
        );
        pbWhisper.redirectErrorStream(true);
        Process whisperProc = pbWhisper.start();
        whisperProc.waitFor();

        Path resultTxt = Paths.get("uploads/conversations/").resolve(audioFilename + ".wav.txt").toAbsolutePath().normalize();
        String text = "";
        if (resultTxt.toFile().exists()) {
            text = Files.readString(resultTxt);
            text = text.replaceAll("\\[.*?\\]", "").replaceAll("\\(.*?\\)", "").trim();
            Files.deleteIfExists(resultTxt);
        }

        System.out.println("[WHISPER] transcription completed: " + text);

        // Cleanup temp file
        Files.deleteIfExists(tempWav);

        if (text.isEmpty()) {
            throw new Exception("Whisper could not detect understandable speech in the recording.");
        }
        
        return text;
    }
}
