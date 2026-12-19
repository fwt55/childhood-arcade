package org.childhood.arcade;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;

/** Encode without allocating another array proportional to a complete backup. */
final class Utf8Streams {
    static void write(OutputStream out, String text) throws IOException {
        OutputStreamWriter writer = new OutputStreamWriter(out, "UTF-8");
        for (int offset = 0; offset < text.length(); offset += 4096) {
            writer.write(text, offset, Math.min(4096, text.length() - offset));
        }
        writer.flush();
    }
}
