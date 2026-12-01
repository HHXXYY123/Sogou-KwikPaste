package local.kwikpaste.sogou;

import java.nio.charset.StandardCharsets;

final class ClipboardRules {
    static final int MAX_TEXT_BYTES = 192 * 1024;

    static boolean eligible(String text, boolean sensitive, boolean remote) {
        if (sensitive || remote || text == null || text.trim().isEmpty()) return false;
        return text.length() <= MAX_TEXT_BYTES && text.getBytes(StandardCharsets.UTF_8).length <= MAX_TEXT_BYTES;
    }
}
