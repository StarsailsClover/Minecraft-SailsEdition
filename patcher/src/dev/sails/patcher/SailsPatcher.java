package dev.sails.patcher;

import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Sails Edition offline patcher (Sails Patch Spec v2).
 *
 * <p>Applies the declarative patch specification in {@code <patchset>/patches/<side>.patch}
 * to an official Minecraft jar supplied by MDL ({@code {input}}) and writes a patched
 * copy to {@code {output}}. The tool only contains original code and never embeds
 * Minecraft classes or Mojang binaries.</p>
 */
public final class SailsPatcher {
    // Git Hub@ Sta rsa ilsClover
    static final String SPEC_VERSION = "2";
    private static final int CLASS_MAGIC = 0xCAFEBABE;
    private static final List<String> SIGNATURE_SUFFIXES = List.of(".SF", ".RSA", ".DSA", ".EC");
    private static final List<String> ALLOWED_OPTIONS = List.of(
            "--input", "--output", "--side", "--mc-version", "--patchset-version", "--patchset-dir");
    private static final LocalDateTime DETERMINISTIC_TIME = LocalDateTime.of(1980, 1, 1, 0, 0, 0);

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

    static void run(String[] args) throws Exception {
        Map<String, String> options = parseArgs(args);
        Path input = Paths.get(require(options, "--input"));
        Path output = Paths.get(require(options, "--output"));
        String side = options.getOrDefault("--side", "client");
        if (!side.equals("client") && !side.equals("server")) {
            throw new IOException("Unsupported side '" + side + "' (expected client or server)");
        }
        String mcVersion = require(options, "--mc-version");
        String patchsetVersion = require(options, "--patchset-version");
        Path patchsetDir = Paths.get(require(options, "--patchset-dir"));
        validatePatchsetVersion(patchsetVersion, mcVersion);

        Path specPath = patchsetDir.resolve("patches").resolve(side + ".patch");
        if (!Files.isRegularFile(specPath)) {
            throw new IOException("No patch spec for side '" + side + "': " + specPath);
        }
        List<Op> ops = readSpec(specPath, patchsetDir, mcVersion, patchsetVersion);

        if (!Files.isRegularFile(input)) {
            throw new IOException("Input jar not found: " + input);
        }
        Path inputAbs = input.toAbsolutePath().normalize();
        Path outputAbs = output.toAbsolutePath().normalize();
        if (inputAbs.equals(outputAbs)) {
            throw new IOException("--input and --output must be different files");
        }
        if (outputAbs.getParent() != null) {
            Files.createDirectories(outputAbs.getParent());
        }

        Path temp = Files.createTempFile(outputAbs.getParent(), ".sails-patcher-", ".tmp");
        boolean moved = false;
        try {
            Summary summary;
            if (ops.isEmpty()) {
                Files.copy(inputAbs, temp, StandardCopyOption.REPLACE_EXISTING);
                summary = new Summary(0, 0, 0, 0, 0);
            } else {
                summary = applyOps(inputAbs, temp, ops);
            }
            moveIntoPlace(temp, outputAbs);
            moved = true;

            if (ops.isEmpty()) {
                System.out.println("[sails-patcher] " + side + " " + mcVersion
                        + " (" + patchsetVersion + "): no patch operations; copied vanilla jar unchanged");
            } else {
                System.out.println("[sails-patcher] " + side + " " + mcVersion
                        + " (" + patchsetVersion + "): " + summary.operations() + " operation(s), "
                        + summary.patchedEntries() + " patched entr"
                        + (summary.patchedEntries() == 1 ? "y" : "ies") + " ("
                        + summary.addedEntries() + " added, " + summary.deletedEntries()
                        + " deleted), " + summary.strippedSignatures()
                        + " signature file(s) stripped -> " + output);
            }
        } finally {
            if (!moved) {
                Files.deleteIfExists(temp);
            }
        }
    }

    private static Summary applyOps(Path input, Path temp, List<Op> ops) throws IOException {
        boolean[] used = new boolean[ops.size()];
        int patchedEntries = 0;
        int addedEntries = 0;
        int deletedEntries = 0;
        int strippedSignatures = 0;

        try (ZipFile zin = new ZipFile(input.toFile());
             ZipOutputStream zout = new ZipOutputStream(
                     new BufferedOutputStream(Files.newOutputStream(temp)))) {
            Enumeration<? extends ZipEntry> entries = zin.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = entry.getName();
                if (isSignatureFile(name)) {
                    strippedSignatures++;
                    continue;
                }

                List<Integer> matching = new ArrayList<>();
                List<Integer> deleteIndexes = new ArrayList<>();
                int copyIndex = -1;
                for (int i = 0; i < ops.size(); i++) {
                    Op op = ops.get(i);
                    if (!op.matches(name)) {
                        continue;
                    }
                    matching.add(i);
                    if (op instanceof EntryDelete || op instanceof EntryDeletePrefix) {
                        deleteIndexes.add(i);
                    } else if (op instanceof ResourceCopy) {
                        copyIndex = i;
                    }
                }

                if (!deleteIndexes.isEmpty()) {
                    for (int idx : matching) {
                        Op op = ops.get(idx);
                        if (!(op instanceof EntryDelete) && !(op instanceof EntryDeletePrefix)) {
                            throw new IOException("Patch conflict on jar entry '" + name + "': "
                                    + op.describe() + " cannot target an entry removed by "
                                    + ops.get(deleteIndexes.get(0)).describe());
                        }
                    }
                    for (int idx : matching) {
                        used[idx] = true;
                    }
                    deletedEntries++;
                    continue;
                }

                if (copyIndex >= 0) {
                    if (matching.size() != 1) {
                        throw new IOException("Patch conflict on jar entry '" + name + "'");
                    }
                    ResourceCopy copy = (ResourceCopy) ops.get(copyIndex);
                    used[copyIndex] = true;
                    writeEntry(zout, entry, copy.content());
                    patchedEntries++;
                    continue;
                }

                byte[] data = entry.isDirectory() ? new byte[0] : zin.getInputStream(entry).readAllBytes();
                boolean changed = false;
                for (int idx : matching) {
                    Op op = ops.get(idx);
                    if (!(op instanceof DataOp dataOp)) {
                        throw new IOException("Internal error: unexpected operation " + op.describe());
                    }
                    data = dataOp.apply(data);
                    used[idx] = true;
                    changed = true;
                }
                writeEntry(zout, entry, data);
                if (changed) {
                    patchedEntries++;
                }
            }

            for (int i = 0; i < ops.size(); i++) {
                if (used[i] || !(ops.get(i) instanceof ResourceCopy copy)) {
                    continue;
                }
                ZipEntry entry = new ZipEntry(copy.jarPath());
                entry.setTimeLocal(DETERMINISTIC_TIME);
                zout.putNextEntry(entry);
                zout.write(copy.content());
                zout.closeEntry();
                used[i] = true;
                addedEntries++;
                patchedEntries++;
            }

            for (int i = 0; i < ops.size(); i++) {
                if (!used[i]) {
                    throw new IOException("Patch target not found in jar: " + ops.get(i).describe());
                }
            }
        }
        return new Summary(ops.size(), patchedEntries, addedEntries, deletedEntries, strippedSignatures);
    }

    private static void writeEntry(ZipOutputStream zout, ZipEntry source, byte[] data) throws IOException {
        ZipEntry outEntry = new ZipEntry(source.getName());
        if (source.getTime() >= 0) {
            outEntry.setTime(source.getTime());
        }
        zout.putNextEntry(outEntry);
        if (!source.isDirectory()) {
            zout.write(data);
        }
        zout.closeEntry();
    }

    private static void moveIntoPlace(Path temp, Path output) throws IOException {
        try {
            Files.move(temp, output, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, output, StandardCopyOption.REPLACE_EXISTING);
        }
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
            if (!ALLOWED_OPTIONS.contains(key)) {
                throw new IOException("Unknown option: " + key);
            }
            if (i + 1 >= args.length) {
                throw new IOException("Missing value for " + key);
            }
            if (map.containsKey(key)) {
                throw new IOException("Duplicate option: " + key);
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

    private static void validatePatchsetVersion(String version, String mcVersion) throws IOException {
        String prefix = mcVersion + "-sails.";
        if (!version.startsWith(prefix)) {
            throw new IOException("Invalid patchset version '" + version + "': expected '"
                    + prefix + "<N>' with N a positive integer");
        }
        String revision = version.substring(prefix.length());
        if (!revision.matches("[1-9][0-9]*")) {
            throw new IOException("Invalid patchset version '" + version + "': revision must be a "
                    + "positive integer without leading zeros");
        }
    }

    private static List<Op> readSpec(Path specPath, Path patchsetDir,
                                     String expectedMcVersion, String expectedPatchsetVersion) throws IOException {
        List<String> lines = Files.readAllLines(specPath, StandardCharsets.UTF_8);
        List<Op> ops = new ArrayList<>();
        String specVersion = null;
        String mcVersion = null;
        String patchsetVersion = null;
        boolean seenOperation = false;

        for (int i = 0; i < lines.size(); i++) {
            int lineNo = i + 1;
            String line = lines.get(i);
            if (i == 0 && line.startsWith("\uFEFF")) {
                line = line.substring(1);
            }
            if (line.isEmpty() || line.isBlank() || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.split("\t", -1);
            String command = parts[0];
            switch (command) {
                case "spec-version", "mc-version", "patchset-version" -> {
                    if (seenOperation) {
                        throw specError(specPath, lineNo, command + " must appear before operations");
                    }
                    expectArgs(specPath, lineNo, parts, 2, command + "<TAB><value>");
                    switch (command) {
                        case "spec-version" -> {
                            if (specVersion != null) {
                                throw specError(specPath, lineNo, "duplicate spec-version header");
                            }
                            specVersion = parts[1];
                        }
                        case "mc-version" -> {
                            if (mcVersion != null) {
                                throw specError(specPath, lineNo, "duplicate mc-version header");
                            }
                            mcVersion = parts[1];
                        }
                        default -> {
                            if (patchsetVersion != null) {
                                throw specError(specPath, lineNo, "duplicate patchset-version header");
                            }
                            patchsetVersion = parts[1];
                        }
                    }
                }
                case "class-string-replace" -> {
                    seenOperation = true;
                    expectArgs(specPath, lineNo, parts, 4, "class-string-replace<TAB><class><TAB><from><TAB><to>");
                    String classPath = requireJarPath(specPath, lineNo, parts[1], "class");
                    String from = unescape(specPath, lineNo, "from", parts[2]);
                    String to = unescape(specPath, lineNo, "to", parts[3]);
                    if (from.isEmpty()) {
                        throw specError(specPath, lineNo, "class-string-replace requires a non-empty <from>");
                    }
                    ops.add(new ClassStringReplace(classPath, from, to));
                }
                case "class-string-replace-regex" -> {
                    seenOperation = true;
                    expectArgs(specPath, lineNo, parts, 4,
                            "class-string-replace-regex<TAB><class><TAB><regex><TAB><replacement>");
                    String classPath = requireJarPath(specPath, lineNo, parts[1], "class");
                    String regex = unescape(specPath, lineNo, "regex", parts[2]);
                    if (regex.isEmpty()) {
                        throw specError(specPath, lineNo, "class-string-replace-regex requires a non-empty <regex>");
                    }
                    String replacement = unescape(specPath, lineNo, "replacement", parts[3]);
                    Pattern pattern;
                    try {
                        pattern = Pattern.compile(regex);
                    } catch (PatternSyntaxException e) {
                        throw specError(specPath, lineNo, "invalid regex: " + e.getDescription());
                    }
                    ops.add(new ClassStringReplaceRegex(classPath, regex, replacement, pattern));
                }
                case "resource-append-line" -> {
                    seenOperation = true;
                    expectArgs(specPath, lineNo, parts, 3, "resource-append-line<TAB><path><TAB><line>");
                    ops.add(new ResourceAppendLine(
                            requireJarPath(specPath, lineNo, parts[1], "resource path"),
                            requireSingleLine(specPath, lineNo, "line", parts[2], true)));
                }
                case "resource-prepend-line" -> {
                    seenOperation = true;
                    expectArgs(specPath, lineNo, parts, 3, "resource-prepend-line<TAB><path><TAB><line>");
                    ops.add(new ResourcePrependLine(
                            requireJarPath(specPath, lineNo, parts[1], "resource path"),
                            requireSingleLine(specPath, lineNo, "line", parts[2], true)));
                }
                case "resource-insert-line-after" -> {
                    seenOperation = true;
                    expectArgs(specPath, lineNo, parts, 4,
                            "resource-insert-line-after<TAB><path><TAB><anchor><TAB><line>");
                    ops.add(new ResourceInsertLineAfter(
                            requireJarPath(specPath, lineNo, parts[1], "resource path"),
                            requireSingleLine(specPath, lineNo, "anchor", parts[2], true),
                            requireSingleLine(specPath, lineNo, "line", parts[3], true)));
                }
                case "resource-delete-line" -> {
                    seenOperation = true;
                    expectArgs(specPath, lineNo, parts, 3, "resource-delete-line<TAB><path><TAB><line>");
                    ops.add(new ResourceDeleteLine(
                            requireJarPath(specPath, lineNo, parts[1], "resource path"),
                            requireSingleLine(specPath, lineNo, "line", parts[2], true)));
                }
                case "resource-replace" -> {
                    seenOperation = true;
                    expectArgs(specPath, lineNo, parts, 4,
                            "resource-replace<TAB><path><TAB><from><TAB><to>");
                    String from = unescape(specPath, lineNo, "from", parts[2]);
                    if (from.isEmpty()) {
                        throw specError(specPath, lineNo, "resource-replace requires a non-empty <from>");
                    }
                    ops.add(new ResourceReplace(
                            requireJarPath(specPath, lineNo, parts[1], "resource path"),
                            from, unescape(specPath, lineNo, "to", parts[3])));
                }
                case "resource-ensure-line" -> {
                    seenOperation = true;
                    expectArgs(specPath, lineNo, parts, 3, "resource-ensure-line<TAB><path><TAB><line>");
                    ops.add(new ResourceEnsureLine(
                            requireJarPath(specPath, lineNo, parts[1], "resource path"),
                            requireSingleLine(specPath, lineNo, "line", parts[2], true)));
                }
                case "resource-copy" -> {
                    seenOperation = true;
                    expectArgs(specPath, lineNo, parts, 3, "resource-copy<TAB><source-path><TAB><jar-path>");
                    String sourceRel = requirePatchsetRelPath(specPath, lineNo, parts[1]);
                    String jarPath = requireJarPath(specPath, lineNo, parts[2], "jar path");
                    Path source = patchsetDir.toAbsolutePath().normalize()
                            .resolve(sourceRel.replace('/', java.io.File.separatorChar)).normalize();
                    Path root = patchsetDir.toAbsolutePath().normalize();
                    if (!source.startsWith(root) || !Files.isRegularFile(source)) {
                        throw specError(specPath, lineNo,
                                "resource-copy source not found inside patchset: " + parts[1]);
                    }
                    ops.add(new ResourceCopy(parts[1], jarPath, Files.readAllBytes(source)));
                }
                case "entry-delete" -> {
                    seenOperation = true;
                    expectArgs(specPath, lineNo, parts, 2, "entry-delete<TAB><path>");
                    ops.add(new EntryDelete(requireJarPath(specPath, lineNo, parts[1], "entry path")));
                }
                case "entry-delete-prefix" -> {
                    seenOperation = true;
                    expectArgs(specPath, lineNo, parts, 2, "entry-delete-prefix<TAB><prefix>");
                    ops.add(new EntryDeletePrefix(requireJarPrefix(specPath, lineNo, parts[1])));
                }
                default -> throw specError(specPath, lineNo, "unknown operation '" + command + "'");
            }
        }

        if (specVersion == null) {
            throw new IOException("Missing spec-version header in " + specPath);
        }
        if (!SPEC_VERSION.equals(specVersion)) {
            throw new IOException("Unsupported spec-version '" + specVersion + "' in " + specPath
                    + " (expected " + SPEC_VERSION + ")");
        }
        if (mcVersion == null) {
            throw new IOException("Missing mc-version header in " + specPath);
        }
        if (!mcVersion.equals(expectedMcVersion)) {
            throw new IOException("Patch spec targets Minecraft " + mcVersion
                    + " but --mc-version is " + expectedMcVersion);
        }
        if (patchsetVersion == null) {
            throw new IOException("Missing patchset-version header in " + specPath);
        }
        if (!patchsetVersion.equals(expectedPatchsetVersion)) {
            throw new IOException("Patch spec targets patchset version " + patchsetVersion
                    + " but --patchset-version is " + expectedPatchsetVersion);
        }
        validatePatchsetVersion(patchsetVersion, mcVersion);
        validateConflicts(ops);
        return ops;
    }

    private static void validateConflicts(List<Op> ops) throws IOException {
        for (int i = 0; i < ops.size(); i++) {
            if (!(ops.get(i) instanceof ResourceCopy copy)) {
                continue;
            }
            for (int j = 0; j < ops.size(); j++) {
                if (i == j) {
                    continue;
                }
                Op other = ops.get(j);
                if (other.matches(copy.jarPath())) {
                    throw new IOException("Patch conflict: " + copy.describe()
                            + " conflicts with " + other.describe()
                            + " on jar entry '" + copy.jarPath() + "'");
                }
            }
        }
    }

    private static void expectArgs(Path specPath, int lineNo, String[] parts,
                                   int expected, String usage) throws IOException {
        if (parts.length != expected) {
            throw specError(specPath, lineNo, "expected " + usage);
        }
    }

    private static IOException specError(Path specPath, int lineNo, String message) {
        return new IOException(specPath + ":" + lineNo + ": " + message);
    }

    private static String requireJarPath(Path specPath, int lineNo, String value, String label) throws IOException {
        if (value.isEmpty() || value.startsWith("/") || value.endsWith("/") || value.contains("\\")
                || hasControlChar(value)) {
            throw specError(specPath, lineNo, label + " must be a relative jar path: '" + value + "'");
        }
        for (String segment : value.split("/", -1)) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) {
                throw specError(specPath, lineNo, label + " contains an invalid segment: '" + value + "'");
            }
        }
        return value;
    }

    private static String requireJarPrefix(Path specPath, int lineNo, String value) throws IOException {
        if (value.isEmpty() || value.startsWith("/") || value.contains("\\") || hasControlChar(value)) {
            throw specError(specPath, lineNo, "prefix must be a relative jar path prefix: '" + value + "'");
        }
        String trimmed = value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
        if (trimmed.isEmpty()) {
            throw specError(specPath, lineNo, "prefix is empty");
        }
        for (String segment : trimmed.split("/", -1)) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) {
                throw specError(specPath, lineNo, "prefix contains an invalid segment: '" + value + "'");
            }
        }
        return value;
    }

    private static String requirePatchsetRelPath(Path specPath, int lineNo, String value) throws IOException {
        if (value.isEmpty() || value.startsWith("/") || value.contains("\\") || value.contains(":")
                || hasControlChar(value)) {
            throw specError(specPath, lineNo,
                    "source path must be relative to the patchset directory: '" + value + "'");
        }
        for (String segment : value.split("/", -1)) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) {
                throw specError(specPath, lineNo, "source path contains an invalid segment: '" + value + "'");
            }
        }
        return value;
    }

    private static boolean hasControlChar(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < 0x20 || c == 0x7f) {
                return true;
            }
        }
        return false;
    }

    private static String requireSingleLine(Path specPath, int lineNo, String label,
                                            String raw, boolean requireNonEmpty) throws IOException {
        String value = unescape(specPath, lineNo, label, raw);
        if (value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            throw specError(specPath, lineNo, label + " must not contain line breaks");
        }
        if (requireNonEmpty && value.isEmpty()) {
            throw specError(specPath, lineNo, label + " must not be empty");
        }
        return value;
    }

    private static String unescape(Path specPath, int lineNo, String label, String raw) throws IOException {
        StringBuilder out = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c != '\\') {
                out.append(c);
                continue;
            }
            if (++i >= raw.length()) {
                throw specError(specPath, lineNo, label + ": trailing backslash");
            }
            char esc = raw.charAt(i);
            switch (esc) {
                case '\\' -> out.append('\\');
                case 't' -> out.append('\t');
                case 'n' -> out.append('\n');
                case 'r' -> out.append('\r');
                case 'u' -> {
                    if (i + 4 >= raw.length()) {
                        throw specError(specPath, lineNo, label + ": incomplete \\uXXXX escape");
                    }
                    String hex = raw.substring(i + 1, i + 5);
                    try {
                        out.append((char) Integer.parseInt(hex, 16));
                    } catch (NumberFormatException e) {
                        throw specError(specPath, lineNo, label + ": invalid \\u escape '" + hex + "'");
                    }
                    i += 4;
                }
                default -> throw specError(specPath, lineNo,
                        label + ": unknown escape '\\" + esc + "' (use \\\\ for a literal backslash)");
            }
        }
        return out.toString();
    }

    private record Summary(int operations, int patchedEntries, int addedEntries,
                           int deletedEntries, int strippedSignatures) {
    }

    private interface Op {
        boolean matches(String entryName);

        String describe();
    }

    private interface DataOp extends Op {
        byte[] apply(byte[] data) throws IOException;
    }

    private record EntryDelete(String path) implements Op {
        @Override
        public boolean matches(String entryName) {
            return entryName.equals(path);
        }

        @Override
        public String describe() {
            return "entry-delete " + path;
        }
    }

    private record EntryDeletePrefix(String prefix) implements Op {
        @Override
        public boolean matches(String entryName) {
            return entryName.startsWith(prefix);
        }

        @Override
        public String describe() {
            return "entry-delete-prefix " + prefix;
        }
    }

    private record ResourceCopy(String sourcePath, String jarPath, byte[] content) implements Op {
        // G it Hub@ StarsailsC lover
        @Override
        public boolean matches(String entryName) {
            return entryName.equals(jarPath);
        }

        @Override
        public String describe() {
            return "resource-copy " + sourcePath + " -> " + jarPath;
        }
    }

    private record ClassStringReplace(String classPath, String from, String to) implements DataOp {
        @Override
        public boolean matches(String entryName) {
            return entryName.equals(classPath);
        }

        @Override
        public byte[] apply(byte[] data) throws IOException {
            byte[] patched = transformUtf8Constants(data,
                    value -> value.equals(from) ? to : null, classPath);
            if (patched == null) {
                throw new IOException("String constant \"" + from + "\" not found in " + classPath);
            }
            return patched;
        }

        @Override
        public String describe() {
            return "class-string-replace " + classPath + " \"" + from + "\"";
        }
    }

    private record ClassStringReplaceRegex(String classPath, String regex,
                                           String replacement, Pattern pattern) implements DataOp {
        @Override
        public boolean matches(String entryName) {
            return entryName.equals(classPath);
        }

        @Override
        public byte[] apply(byte[] data) throws IOException {
            byte[] patched;
            try {
                patched = transformUtf8Constants(data, value -> {
                    Matcher matcher = pattern.matcher(value);
                    return matcher.find() ? matcher.replaceAll(replacement) : null;
                }, classPath);
            } catch (RuntimeException e) {
                throw new IOException("Regex replacement failed for " + classPath + ": " + e.getMessage(), e);
            }
            if (patched == null) {
                throw new IOException("Pattern \"" + regex + "\" matched no UTF-8 constants in " + classPath);
            }
            return patched;
        }

        @Override
        public String describe() {
            return "class-string-replace-regex " + classPath + " /" + regex + "/";
        }
    }

    private record ResourceAppendLine(String path, String line) implements DataOp {
        @Override
        public boolean matches(String entryName) {
            return entryName.equals(path);
        }

        @Override
        public byte[] apply(byte[] data) throws IOException {
            String text = decodeText(data, path);
            return toBytes(appendLine(text, line));
        }

        @Override
        public String describe() {
            return "resource-append-line " + path;
        }
    }

    private record ResourcePrependLine(String path, String line) implements DataOp {
        @Override
        public boolean matches(String entryName) {
            return entryName.equals(path);
        }

        @Override
        public byte[] apply(byte[] data) throws IOException {
            String text = decodeText(data, path);
            String eol = detectEol(text);
            return toBytes(line + eol + text);
        }

        @Override
        public String describe() {
            return "resource-prepend-line " + path;
        }
    }

    private record ResourceInsertLineAfter(String path, String anchor, String line) implements DataOp {
        @Override
        public boolean matches(String entryName) {
            return entryName.equals(path);
        }

        @Override
        public byte[] apply(byte[] data) throws IOException {
            String text = decodeText(data, path);
            String eol = detectEol(text);
            int pos = 0;
            while (pos < text.length()) {
                int nl = text.indexOf('\n', pos);
                int end = nl < 0 ? text.length() : nl;
                int contentEnd = (end > pos && text.charAt(end - 1) == '\r') ? end - 1 : end;
                if (text.substring(pos, contentEnd).equals(anchor)) {
                    int insertPos = nl < 0 ? text.length() : nl + 1;
                    String prefix = text.substring(0, insertPos);
                    String suffix = text.substring(insertPos);
                    StringBuilder out = new StringBuilder(text.length() + line.length() + 2);
                    out.append(prefix);
                    if (!prefix.endsWith("\n")) {
                        out.append(eol);
                    }
                    out.append(line).append(eol).append(suffix);
                    return toBytes(out.toString());
                }
                if (nl < 0) {
                    break;
                }
                pos = nl + 1;
            }
            throw new IOException("Anchor line \"" + anchor + "\" not found in " + path);
        }

        @Override
        public String describe() {
            return "resource-insert-line-after " + path + " \"" + anchor + "\"";
        }
    }

    private record ResourceDeleteLine(String path, String line) implements DataOp {
        @Override
        public boolean matches(String entryName) {
            return entryName.equals(path);
        }

        @Override
        public byte[] apply(byte[] data) throws IOException {
            String text = decodeText(data, path);
            StringBuilder out = new StringBuilder(text.length());
            int pos = 0;
            int removed = 0;
            while (pos < text.length()) {
                int nl = text.indexOf('\n', pos);
                int end = nl < 0 ? text.length() : nl;
                int contentEnd = (end > pos && text.charAt(end - 1) == '\r') ? end - 1 : end;
                String content = text.substring(pos, contentEnd);
                String eol = nl < 0 ? "" : (contentEnd < end ? "\r\n" : "\n");
                if (content.equals(line)) {
                    removed++;
                } else {
                    out.append(content).append(eol);
                }
                if (nl < 0) {
                    break;
                }
                pos = nl + 1;
            }
            if (removed == 0) {
                throw new IOException("Line \"" + line + "\" not found in " + path);
            }
            return toBytes(out.toString());
        }

        @Override
        public String describe() {
            return "resource-delete-line " + path;
        }
    }

    private record ResourceReplace(String path, String from, String to) implements DataOp {
        @Override
        public boolean matches(String entryName) {
            return entryName.equals(path);
        }

        @Override
        public byte[] apply(byte[] data) throws IOException {
            String text = decodeText(data, path);
            if (!text.contains(from)) {
                throw new IOException("Text \"" + from + "\" not found in " + path);
            }
            return toBytes(text.replace(from, to));
        }

        @Override
        public String describe() {
            return "resource-replace " + path;
        }
    }

    private record ResourceEnsureLine(String path, String line) implements DataOp {
        @Override
        public boolean matches(String entryName) {
            return entryName.equals(path);
        }

        @Override
        public byte[] apply(byte[] data) throws IOException {
            String text = decodeText(data, path);
            if (containsLine(text, line)) {
                return data;
            }
            return toBytes(appendLine(text, line));
        }

        @Override
        public String describe() {
            return "resource-ensure-line " + path + " \"" + line + "\"";
        }
    }

    private static String decodeText(byte[] data, String path) throws IOException {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(data))
                    .toString();
        } catch (CharacterCodingException e) {
            throw new IOException("Resource " + path + " is not valid UTF-8", e);
        }
    }

    private static byte[] toBytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static String detectEol(String text) {
        int nl = text.indexOf('\n');
        if (nl > 0 && text.charAt(nl - 1) == '\r') {
            return "\r\n";
        }
        return "\n";
    }

    private static String appendLine(String text, String line) {
        String eol = detectEol(text);
        StringBuilder out = new StringBuilder(text.length() + line.length() + 4);
        out.append(text);
        if (!text.isEmpty() && !text.endsWith("\n")) {
            out.append(eol);
        }
        out.append(line).append(eol);
        return out.toString();
    }

    private static boolean containsLine(String text, String wanted) {
        int pos = 0;
        while (pos < text.length()) {
            int nl = text.indexOf('\n', pos);
            int end = nl < 0 ? text.length() : nl;
            int contentEnd = (end > pos && text.charAt(end - 1) == '\r') ? end - 1 : end;
            if (text.substring(pos, contentEnd).equals(wanted)) {
                return true;
            }
            if (nl < 0) {
                break;
            }
            pos = nl + 1;
        }
        return false;
    }

    private interface Utf8Transform {
        String apply(String value);
    }

    /**
     * Transform matching CONSTANT_Utf8 entries. Constant pool entries are
     * variable-length, so the pool is rebuilt sequentially; all references inside
     * the class file are index-based and remain valid.
     *
     * @return rebuilt class bytes, or {@code null} when no constant changed
     */
    private static byte[] transformUtf8Constants(byte[] bytes, Utf8Transform transform,
                                                 String classPath) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
        if (in.readInt() != CLASS_MAGIC) {
            throw new IOException("Not a Java class file (bad magic): " + classPath);
        }
        int minor = in.readUnsignedShort();
        int major = in.readUnsignedShort();
        int constantPoolCount = in.readUnsignedShort();

        ByteArrayOutputStream poolBytes = new ByteArrayOutputStream();
        DataOutputStream pool = new DataOutputStream(poolBytes);
        int changed = 0;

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
                    String replaced = transform.apply(value);
                    if (replaced != null) {
                        pool.writeUTF(replaced);
                        changed++;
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
                default -> throw new IOException("Unsupported constant pool tag " + tag + " in " + classPath);
            }
        }
        if (changed == 0) {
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