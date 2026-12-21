package dev.sails.patcher;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Self-contained tests for SailsPatcher. Compiled and launched by the
 * patcher test scripts; requires a JDK (fixture compilation).
 */
public final class SailsPatcherSelfTest {
    // Git Hub@ Star sails Clover
    private static final String MC = "26.4.1";
    private static final String PATCHSET = "26.4.1-sails.99";

    private SailsPatcherSelfTest() {
    }

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("sails-patcher-test-");
        try {
            runAll(tmp);
        } finally {
            deleteTree(tmp);
        }
        System.out.println("[sails-patcher-test] all tests passed");
    }

    private static void runAll(Path tmp) throws Exception {
        byte[] fixture = compileFixture(tmp);
        Path patchset = tmp.resolve("patchset");
        writePatchset(patchset, PATCHSET, clientSpec());

        Map<String, byte[]> inputEntries = new LinkedHashMap<>();
        inputEntries.put("demo/Fixture.class", fixture);
        inputEntries.put("assets/minecraft/texts/splashes.txt", utf8("Hello\n"));
        inputEntries.put("assets/minecraft/texts/config.txt", utf8("alpha\nbeta\ngamma\n"));
        inputEntries.put("assets/minecraft/texts/crlf.txt", utf8("A\r\nB\r\n"));
        inputEntries.put("assets/minecraft/texts/replace.txt", utf8("old\n"));
        inputEntries.put("assets/minecraft/texts/remove.txt", utf8("bye\n"));
        inputEntries.put("legacy/a.txt", utf8("a\n"));
        inputEntries.put("legacy/sub/b.txt", utf8("b\n"));
        inputEntries.put("META-INF/TEST.SF", utf8("sig\n"));
        inputEntries.put("META-INF/TEST.RSA", utf8("sig\n"));
        inputEntries.put("data/keep.bin", new byte[]{1, 2, 3, 4});

        Path inputJar = tmp.resolve("input.jar");
        writeJar(inputJar, inputEntries);
        Path outputJar = tmp.resolve("out/client.jar");
        runPatcher(inputJar, outputJar, "client", MC, PATCHSET, patchset);

        Map<String, byte[]> out = readJar(outputJar);
        byte[] outClass = out.get("demo/Fixture.class");
        check(outClass != null, "patched class missing");
        check(hasUtf8Constant(outClass, "Minecraft Sails Edition"), "exact class string replacement failed");
        check(!hasUtf8Constant(outClass, "Minecraft"), "old title constant still present");
        check(hasUtf8Constant(outClass, "hello-123-sails"), "regex class string replacement failed");
        check(!hasUtf8Constant(outClass, "hello-123"), "old regex constant still present");

        checkEquals("Hello\nSails Edition!\n", text(out, "assets/minecraft/texts/splashes.txt"));
        checkEquals("header\nalpha\ninserted\nbeta2\n", text(out, "assets/minecraft/texts/config.txt"));
        checkEquals("A\r\nB\r\nCRLF line\r\n", text(out, "assets/minecraft/texts/crlf.txt"));
        checkEquals("hello from Sails\n", text(out, "assets/minecraft/texts/new.txt"));
        checkEquals("replaced by overlay\n", text(out, "assets/minecraft/texts/replace.txt"));
        check(!out.containsKey("assets/minecraft/texts/remove.txt"), "entry-delete failed");
        check(!out.containsKey("legacy/a.txt") && !out.containsKey("legacy/sub/b.txt"),
                "entry-delete-prefix failed");
        check(!out.containsKey("META-INF/TEST.SF") && !out.containsKey("META-INF/TEST.RSA"),
                "signature files not stripped");
        check(Arrays.equals(new byte[]{1, 2, 3, 4}, out.get("data/keep.bin")), "untouched binary changed");
        check(countOccurrences(text(out, "assets/minecraft/texts/splashes.txt"), "Sails Edition!") == 1,
                "resource-ensure-line duplicated line");

        Path outputJar2 = tmp.resolve("out/client2.jar");
        runPatcher(inputJar, outputJar2, "client", MC, PATCHSET, patchset);
        check(Arrays.equals(Files.readAllBytes(outputJar), Files.readAllBytes(outputJar2)),
                "patcher output is not deterministic");

        Path serverPatchset = tmp.resolve("server-patchset");
        String headerOnly = String.join("\n",
                "spec-version\t2",
                "mc-version\t" + MC,
                "patchset-version\t" + PATCHSET,
                "") + "\n";
        writePatchset(serverPatchset, PATCHSET, headerOnly);
        Files.writeString(serverPatchset.resolve("patches/server.patch"), headerOnly, StandardCharsets.UTF_8);
        Path serverOut = tmp.resolve("out/server.jar");
        runPatcher(inputJar, serverOut, "server", MC, PATCHSET, serverPatchset);
        check(Arrays.equals(Files.readAllBytes(inputJar), Files.readAllBytes(serverOut)),
                "empty spec should copy vanilla jar byte-for-byte");

        Path sentinel = tmp.resolve("out/sentinel.jar");
        Files.writeString(sentinel, "SENTINEL", StandardCharsets.UTF_8);
        expectFailure(() -> runPatcher(inputJar, sentinel, "client", MC, "26.4.1-sails.1", patchset),
                "targets patchset version");
        checkEquals("SENTINEL", Files.readString(sentinel, StandardCharsets.UTF_8));

        Path badPatchset = tmp.resolve("bad-patchset");
        writePatchset(badPatchset, PATCHSET, String.join("\n",
                "spec-version\t2",
                "mc-version\t" + MC,
                "patchset-version\t" + PATCHSET,
                "resource-append-line\tassets/missing.txt\tNope",
                "") + "\n");
        expectFailure(() -> runPatcher(inputJar, sentinel, "client", MC, PATCHSET, badPatchset),
                "not found");
        checkEquals("SENTINEL", Files.readString(sentinel, StandardCharsets.UTF_8));

        Path conflictPatchset = tmp.resolve("conflict-patchset");
        writePatchset(conflictPatchset, PATCHSET, String.join("\n",
                "spec-version\t2",
                "mc-version\t" + MC,
                "patchset-version\t" + PATCHSET,
                "resource-copy\toverlay/client/hello.txt\tassets/minecraft/texts/new.txt",
                "entry-delete\tassets/minecraft/texts/new.txt",
                "") + "\n");
        expectFailure(() -> runPatcher(inputJar, sentinel, "client", MC, PATCHSET, conflictPatchset),
                "conflict");
        checkEquals("SENTINEL", Files.readString(sentinel, StandardCharsets.UTF_8));

        SailsPatcherV3SelfTest.runAll(tmp);
    }

    private static String clientSpec() {
        return String.join("\n",
                "# Sails Patcher self-test spec",
                "spec-version\t2",
                "mc-version\t" + MC,
                "patchset-version\t" + PATCHSET,
                "class-string-replace\tdemo/Fixture.class\tMinecraft\tMinecraft Sails Edition",
                "class-string-replace-regex\tdemo/Fixture.class\thello-([0-9]+)\thello-$1-sails",
                "resource-append-line\tassets/minecraft/texts/splashes.txt\tSails Edition!",
                "resource-prepend-line\tassets/minecraft/texts/config.txt\theader",
                "resource-insert-line-after\tassets/minecraft/texts/config.txt\talpha\tinserted",
                "resource-delete-line\tassets/minecraft/texts/config.txt\tgamma",
                "resource-replace\tassets/minecraft/texts/config.txt\tbeta\tbeta2",
                "resource-ensure-line\tassets/minecraft/texts/config.txt\theader",
                "resource-ensure-line\tassets/minecraft/texts/splashes.txt\tSails Edition!",
                "resource-append-line\tassets/minecraft/texts/crlf.txt\tCRLF line",
                "resource-copy\toverlay/client/hello.txt\tassets/minecraft/texts/new.txt",
                "resource-copy\toverlay/client/replace.txt\tassets/minecraft/texts/replace.txt",
                "entry-delete\tassets/minecraft/texts/remove.txt",
                "entry-delete-prefix\tlegacy/",
                "") + "\n";
    }

    private static byte[] compileFixture(Path tmp) throws IOException {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new IllegalStateException("A JDK is required to run patcher self-tests");
        }
        Path source = tmp.resolve("Fixture.java");
        Files.writeString(source,
                "public class Fixture {\n"
                        + "    public static final String TITLE = \"Minecraft\";\n"
                        + "    public static final String TOKEN = \"hello-123\";\n"
                        + "}\n", StandardCharsets.UTF_8);
        Path classes = tmp.resolve("fixture-classes");
        Files.createDirectories(classes);
        int exit = compiler.run(null, null, null,
                "--release", "17", "-d", classes.toString(), source.toString());
        if (exit != 0) {
            throw new IOException("Fixture compilation failed with exit " + exit);
        }
        return Files.readAllBytes(classes.resolve("Fixture.class"));
    }

    private static void writePatchset(Path dir, String version, String clientSpec) throws IOException {
        Files.createDirectories(dir.resolve("patches"));
        Files.createDirectories(dir.resolve("overlay/client"));
        Files.writeString(dir.resolve("overlay/client/hello.txt"), "hello from Sails\n", StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("overlay/client/replace.txt"), "replaced by overlay\n",
                StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("patches/client.patch"), clientSpec, StandardCharsets.UTF_8);
    }

    private static void runPatcher(Path input, Path output, String side, String mcVersion,
                                   String patchsetVersion, Path patchsetDir) throws Exception {
        SailsPatcher.run(new String[]{
                "--input", input.toString(),
                "--output", output.toString(),
                "--side", side,
                "--mc-version", mcVersion,
                "--patchset-version", patchsetVersion,
                "--patchset-dir", patchsetDir.toString()
        });
    }

    private interface ThrowingRunnable {
        void run() throws Exception;
    }

    private static void expectFailure(ThrowingRunnable action, String expectedMessagePart) throws Exception {
        try {
            action.run();
        } catch (Exception e) {
            String message = String.valueOf(e.getMessage());
            if (!message.contains(expectedMessagePart)) {
                throw new AssertionError("Expected failure containing '" + expectedMessagePart
                        + "', got: " + message, e);
            }
            return;
        }
        throw new AssertionError("Expected failure containing '" + expectedMessagePart + "'");
    }

    private static void writeJar(Path jar, Map<String, byte[]> entries) throws IOException {
        try (ZipOutputStream zout = new ZipOutputStream(Files.newOutputStream(jar))) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                ZipEntry ze = new ZipEntry(entry.getKey());
                ze.setTimeLocal(LocalDateTime.of(1980, 1, 1, 0, 0, 0));
                zout.putNextEntry(ze);
                zout.write(entry.getValue());
                zout.closeEntry();
            }
        }
    }

    private static Map<String, byte[]> readJar(Path jar) throws IOException {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            var en = zip.entries();
            while (en.hasMoreElements()) {
                ZipEntry entry = en.nextElement();
                if (!entry.isDirectory()) {
                    entries.put(entry.getName(), zip.getInputStream(entry).readAllBytes());
                }
            }
        }
        return entries;
    }

    private static byte[] utf8(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static String text(Map<String, byte[]> entries, String path) {
        byte[] data = entries.get(path);
        check(data != null, "missing expected entry " + path);
        return new String(data, StandardCharsets.UTF_8);
    }

    private static boolean hasUtf8Constant(byte[] classBytes, String ascii) {
        byte[] value = ascii.getBytes(StandardCharsets.UTF_8);
        if (value.length > 0xFFFF) {
            return false;
        }
        byte[] needle = new byte[2 + value.length];
        needle[0] = (byte) ((value.length >>> 8) & 0xFF);
        needle[1] = (byte) (value.length & 0xFF);
        System.arraycopy(value, 0, needle, 2, value.length);
        outer:
        for (int i = 0; i <= classBytes.length - needle.length; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (classBytes[i + j] != needle[j]) {
                    continue outer;
                }
            }
            return true;
        }
        return false;
    }

    private static int countOccurrences(String text, String needle) {
        int count = 0;
        int pos = 0;
        while ((pos = text.indexOf(needle, pos)) >= 0) {
            count++;
            pos += needle.length();
        }
        return count;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void checkEquals(String expected, String actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected:\n" + expected + "\nActual:\n" + actual);
        }
    }

    private static void deleteTree(Path root) {
        if (!Files.exists(root)) {
            return;
        }
        try (var walk = Files.walk(root)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }
}