package com.wordtrail.data;

/** File signatures shared by the recording downloader and its Java Sound decoder. */
final class RecordingFormat {
    private RecordingFormat() { }

    static boolean sampled(byte[] bytes) {
        boolean ogg = bytes.length >= 4 && bytes[0] == 'O' && bytes[1] == 'g' && bytes[2] == 'g' && bytes[3] == 'S';
        boolean wave = bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'A' && bytes[10] == 'V' && bytes[11] == 'E';
        return ogg || wave;
    }
}
