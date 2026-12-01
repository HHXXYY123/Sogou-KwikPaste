package local.kwikpaste.sogou;

final class ClipboardRulesTest {
    public static void main(String[] args) {
        expect(ClipboardRules.eligible("跨端\n😀", false, false));
        expect(!ClipboardRules.eligible("password", true, false));
        expect(!ClipboardRules.eligible("previous remote item", false, true));
        expect(!ClipboardRules.eligible(" \n", false, false));
        expect(!ClipboardRules.eligible("字".repeat(65537), false, false));
        expect(ClipboardRules.eligible("字".repeat(65536), false, false));
        System.out.println("CLIPBOARD_RULES_PASS");
    }
    private static void expect(boolean condition) {
        if (!condition) throw new AssertionError("Clipboard eligibility assertion failed");
    }
}
