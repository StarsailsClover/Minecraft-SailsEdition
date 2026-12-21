package dev.sails.patcher;

import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Sails Edition offline patcher.
 *
 * <p>Applies the declarative patch specification in {@code <patchset>/patches/<side>.patch}
 * to an official Minecraft jar supplied by MDL ({@code {input}}) and writes a patched
 * copy to {@code {output}}. The tool only contains original code and never embeds
 * Minecraft classes or Mojang binaries.</p>
 */
public final class SailsPatcher {
    // G itH ub@ Starsa ilsClover
    private static final int CLASS_MAGIC = 0xCAFEBABE;
    private static final List<String> SIGNATURE_SUFFIXES = List.of(".SF", ".RSA", ".DSA", ".EC");

    private SailsPatcher() {
    }

    public static void main(String[] args) {
        try {
            run(args);
        } catch (Exception e) {
            System.err.println("[sails-patcher] error: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void run(String[] args) throws Exception {
        Map<String, String> options = parseArgs(args);
        Path input = Paths.get(require(options, "--input"));
        Path output = Paths.get(require(options, "--output"));
        String side = options.getOrDefault("--side", "client");
        String mcVersion = require(options, "--mc-version");
        Path patchsetDir = Paths.get(require(options, "--patchset-dir"));

        Path specPath = patchsetDir.resolve("patches").resolve(side + ".patch");
        if (!Files.isRegularFile(specPath)) {
            throw new IOException("No patch spec for side '" + side + "': " + specPath);
        }
        List<Op> ops = readSpec(specPath, mcVersion);

        if (!Files.isRegularFile(input)) {
            throw new IOException("Input jar not found: " + input);
        }
        if (input.toAbsolutePath().normalize().equals(output.toAbsolutePath().normalize())) {
            throw new IOException("--input and --output must be different files");
        }
        if (output.getParent() != null) {
            Files.createDirectories(output.getParent());
        }

        if (ops.isEmpty()) {
            Files.copy(input, output, StandardCopyOption.REPLACE_EXISTING);
            System.out.println("[sails-patcher] " + side + " " + mcVersion
                    + ": no patch operations; copied vanilla jar unchanged");
            return;
        }

        boolean[] used = new boolean[ops.size()];
        int patchedEntries = 0;
        int strippedSignatures = 0;

        try (ZipFile zin = new ZipFile(input.toFile());
             ZipOutputStream zout = new ZipOutputStream(
                     new BufferedOutputStream(Files.newOutputStream(output)))) {
            Enumeration<? extends ZipEntry> entries = zin.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (isSignatureFile(name)) {
                    strippedSignatures++;
                    continue;
                }
                ZipEntry outEntry = new ZipEntry(name);
                if (entry.getTime() >= 0) {
                    outEntry.setTime(entry.getTime());
                }
                zout.putNextEntry(outEntry);
                if (!entry.isDirectory()) {
                    byte[] data = zin.getInputStream(entry).readAllBytes();
                    boolean changed = false;
                    for (int i = 0; i < ops.size(); i++) {
                        Op op = ops.get(i);
                        if (op.matches(name)) {
                            data = op.apply(data);
                            used[i] = true;
                            changed = true;
                        }
                    }
                    if (changed) {
                        patchedEntries++;
                    }
                    zout.write(data);
                }
                zout.closeEntry();
            }
        }

        for (int i = 0; i < ops.size(); i++) {
            if (!used[i]) {
                throw new IOException("Patch target not found in jar: " + ops.get(i).describe());
            }
        }

        System.out.println("[sails-patcher] " + side + " " + mcVersion + ": "
                + ops.size() + " operation(s), " + patchedEntries + " patched entr"
                + (patchedEntries == 1 ? "y" : "ies") + ", " + strippedSignatures
                + " signature file(s) stripped -> " + output);
    }

    private static boolean isSignatureFile(String name) {
        if (!name.startsWith("META-INF/")) {
            return false;
        }
        String upper = name.toUpperCase(Locale.ROOT);
        for (String suffix : SIGNATURE_SUFFIXES) {
            if (upper.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }

    private static Map<String, String> parseArgs(String[] args) throws IOException {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < args.length; i++) {
            String key = args[i];
            if (!key.startsWith("--")) {
                throw new IOException("Unexpected argument: " + key);
            }
            if (i + 1 >= args.length) {
                throw new IOException("Missing value for " + key);
            }
            map.put(key, args[++i]);
        }
        return map;
    }

    private static String require(Map<String, String> options, String key) throws IOException {
        String value = options.get(key);
        if (value == null || value.isBlank()) {
            throw new IOException("Missing required argument " + key);
        }
        return value;
    }

    private static List<Op> readSpec(Path specPath, String expectedMcVersion) throws IOException {
        List<String> lines = Files.readAllLines(specPath, StandardCharsets.UTF_8);
        List<Op> ops = new ArrayList<>();
        String declaredVersion = null;
        for (int i = 0; i < lines.size(); i++) {
            int lineNo = i + 1;
            String line = lines.get(i).strip();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.split("\t", -1);
            switch (parts[0]) {
                case "mc-version" -> {
                    if (parts.length != 2) {
                        throw new IOException(specPath + ":" + lineNo
                                + ": mc-version expects exactly one tab-separated value");
                    }
                    declaredVersion = parts[1].strip();
                }
                case "class-string-replace" -> {
                    if (parts.length != 4 || parts[1].isBlank() || parts[2].isEmpty()) {
                        throw new IOException(specPath + ":" + lineNo
                                + ": class-string-replace expects <class><TAB><from><TAB><to>");
                    }
                    ops.add(new ClassStringReplace(parts[1], parts[2], parts[3]));
                }
                case "resource-append-line" -> {
                    if (parts.length != 3 || parts[1].isBlank()) {
                        throw new IOException(specPath + ":" + lineNo
                                + ": resource-append-line expects <path><TAB><line>");
                    }
                    ops.add(new ResourceAppendLine(parts[1], parts[2]));
                }
                default -> throw new IOException(specPath + ":" + lineNo
                        + ": unknown operation '" + parts[0] + "'");
            }
        }
        if (declaredVersion == null) {
            throw new IOException("Missing mc-version header in " + specPath);
        }
        if (!declaredVersion.equals(expectedMcVersion)) {
            throw new IOException("Patch spec targets Minecraft " + declaredVersion
                    + " but --mc-version is " + expectedMcVersion);
        }
        return ops;
    }

    private interface Op {
        boolean matches(String entryName);

        byte[] apply(byte[] data) throws IOException;

        String describe();
    }

    private record ClassStringReplace(String classPath, String from, String to) implements Op {
        // Git Hub@S tarsai lsClover
        @Override
        public boolean matches(String entryName) {
            return entryName.equals(classPath);
        }

        @Override
        public byte[] apply(byte[] data) throws IOException {
            byte[] patched = replaceUtf8Constants(data, from, to);
            if (patched == null) {
                throw new IOException("String constant \"" + from + "\" not found in " + classPath);
            }
            return patched;
        }

        @Override
        public String describe() {
            return "class " + classPath + " string constant \"" + from + "\"";
        }
    }

    private record ResourceAppendLine(String path, String line) implements Op {
        @Override
        public boolean matches(String entryName) {
            return entryName.equals(path);
        }

        @Override
        public byte[] apply(byte[] data) {
            String text = new String(data, StandardCharsets.UTF_8);
            StringBuilder sb = new StringBuilder(text.length() + line.length() + 2);
            sb.append(text);
            if (!text.isEmpty() && !text.endsWith("\n")) {
                sb.append('\n');
            }
            sb.append(line).append('\n');
            return sb.toString().getBytes(StandardCharsets.UTF_8);
        }

        @Override
        public String describe() {
            return "resource " + path;
        }
    }

    /**
     * Replace every CONSTANT_Utf8 entry whose value equals {@code from} with {@code to}.
     * Constant pool entries are variable-length, so the pool is rebuilt sequentially;
     * all references inside the class file are index-based and remain valid.
     *
     * @return rebuilt class bytes, or {@code null} when no constant matched
     */
    private static byte[] replaceUtf8Constants(byte[] bytes, String from, String to) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
        if (in.readInt() != CLASS_MAGIC) {
            throw new IOException("Not a Java class file (bad magic)");
        }
        int minor = in.readUnsignedShort();
        int major = in.readUnsignedShort();
        int constantPoolCount = in.readUnsignedShort();

        ByteArrayOutputStream poolBytes = new ByteArrayOutputStream();
        DataOutputStream pool = new DataOutputStream(poolBytes);
        int replaced = 0;

        for (int i = 1; i < constantPoolCount; i++) {
            int tag = in.readUnsignedByte();
            pool.writeByte(tag);
            switch (tag) {
                case 1 -> {
                    int length = in.readUnsignedShort();
                    byte[] raw = in.readNBytes(length);
                    if (raw.length != length) {
                        throw new EOFException("Truncated CONSTANT_Utf8 entry");
                    }
                    String value = decodeModifiedUtf8(length, raw);
                    if (value.equals(from)) {
                        pool.writeUTF(to);
                        replaced++;
                    } else {
                        pool.writeShort(length);
                        pool.write(raw);
                    }
                }
                case 3, 4, 9, 10, 11, 12, 17, 18 -> copy(in, pool, 4);
                case 5, 6 -> {
                    copy(in, pool, 8);
                    i++;
                }
                case 7, 8, 16, 19, 20 -> copy(in, pool, 2);
                case 15 -> copy(in, pool, 3);
                default -> throw new IOException("Unsupported constant pool tag " + tag);
            }
        }
        if (replaced == 0) {
            return null;
        }

        byte[] tail = in.readAllBytes();
        ByteArrayOutputStream out = new ByteArrayOutputStream(bytes.length + 64);
        DataOutputStream writer = new DataOutputStream(out);
        writer.writeInt(CLASS_MAGIC);
        writer.writeShort(minor);
        writer.writeShort(major);
        writer.writeShort(constantPoolCount);
        writer.write(poolBytes.toByteArray());
        writer.write(tail);
        writer.flush();
        return out.toByteArray();
    }

    private static void copy(DataInputStream in, DataOutputStream out, int count) throws IOException {
        byte[] buf = new byte[count];
        in.readFully(buf);
        out.write(buf);
    }

    private static String decodeModifiedUtf8(int length, byte[] raw) throws IOException {
        byte[] framed = new byte[2 + length];
        framed[0] = (byte) ((length >>> 8) & 0xFF);
        framed[1] = (byte) (length & 0xFF);
        System.arraycopy(raw, 0, framed, 2, length);
        return new DataInputStream(new ByteArrayInputStream(framed)).readUTF();
    }
}