package local.kwikpaste.sogou;

import java.io.*;
import java.nio.file.*;
import java.util.Arrays;

final class ImageRulesTest {
    static int n;
    static void expect(boolean ok) { if (!ok) throw new AssertionError("case " + n); n++; }
    static void reject(Callable call) throws Exception {
        try { call.run(); throw new AssertionError("accepted " + n); } catch (IOException ok) { n++; }
    }
    interface Callable { void run() throws Exception; }
    public static void main(String[] args) throws Exception {
        expect(ImageRules.validBounds(1800, 1200));
        expect(!ImageRules.validBounds(0, 100));
        expect(!ImageRules.validBounds(16384, 16384));
        expect(!ImageRules.validBounds(Integer.MAX_VALUE, 1));
        expect(ImageRules.eligible(true,false,false,1,"content","photos","ime"));
        expect(!ImageRules.eligible(false,false,false,1,"content","photos","ime"));
        expect(!ImageRules.eligible(true,true,false,1,"content","photos","ime"));
        expect(!ImageRules.eligible(true,false,true,1,"content","photos","ime"));
        expect(!ImageRules.eligible(true,false,false,2,"content","photos","ime"));
        expect(!ImageRules.eligible(true,false,false,1,"file","photos","ime"));
        expect(!ImageRules.eligible(true,false,false,1,"content","ime.provider","ime"));
        expect(!ImageRules.eligible(true,false,false,1,"content","0@ime.provider","ime"));
        byte[] b = new byte[ImageRules.LIMIT + 1];
        b[100] = 123;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageRules.copy(new ByteArrayInputStream(b,0,b.length-1),out);
        expect(Arrays.equals(Arrays.copyOf(b,b.length-1),out.toByteArray()));
        reject(() -> ImageRules.copy(new ByteArrayInputStream(b),OutputStream.nullOutputStream()));
        reject(() -> ImageRules.copy(InputStream.nullInputStream(),out));
        Path root = Files.createTempDirectory("kwp-img");
        try {
            File dir = Files.createDirectory(root.resolve("cache")).toFile();
            File f = Files.write(dir.toPath().resolve("item.image"),new byte[]{1}).toFile();
            expect(ImageRules.source(root.toFile(), f.getPath()).equals(f));
            reject(() -> ImageRules.source(root.toFile(), new File(dir,"../cache/item.image").getPath()));
            reject(() -> ImageRules.source(root.toFile(), root.resolve("identity.json").toString()));
            File old = Files.createFile(dir.toPath().resolve("old.png")).toFile();
            long now = System.currentTimeMillis();
            old.setLastModified(now - ImageRules.TTL - 1000);
            ImageRules.prune(dir, now);
            expect(!old.exists() && f.exists());
        } finally {
            try (var files = Files.walk(root)) { files.sorted(java.util.Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
        }
        System.out.println("IMAGE_RULES_PASS " + n);
    }
}
