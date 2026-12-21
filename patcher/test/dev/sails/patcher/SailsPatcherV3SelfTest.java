package dev.sails.patcher;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Self-tests for Patch Spec v3: mappings, class-add, hook-inject, call-redirect
 * (including static forwarding) and json-patch. Fixtures are compiled at test
 * time and the patcher never loads them; the test itself verifies behaviour
 * through an isolated URLClassLoader after the output jar is written.
 */
final class SailsPatcherV3SelfTest {
    // Git Hub@ Starsails Clover
    private static final String MC = "26.4.1";
    private static final String PATCHSET = "26.4.1-sails.99";

    private SailsPatcherV3SelfTest() {
    }

    static void runAll(Path tmp) throws Exception {
        Path base = tmp.resolve("v3");
        Files.createDirectories(base);
        Path directClasses = compileDirectFixture(base);
        Path directJar = base.resolve("direct-input.jar");
        Map<String, byte[]> directEntries = new LinkedHashMap<>();
        directEntries.put("demo/HookTarget.class", readClass(directClasses, "demo/HookTarget.class"));
        directEntries.put("dev/sails/hooks/Hooks.class", readClass(directClasses, "dev/sails/hooks/Hooks.class"));
        directEntries.put("demo/RedirectTarget.class", readClass(directClasses, "demo/RedirectTarget.class"));
        directEntries.put("demo/RedirectHooks.class", readClass(directClasses, "demo/RedirectHooks.class"));
        directEntries.put("data/minecraft/worldgen/biome/the_end.json",
                utf8("{\"name\":\"the_end\",\"spawns\":[\"enderman\"],\"nested\":{\"keep\":true,"
                        + "\"remove\":\"gone\"},\"a/b\":1,\"tilde~key\":2}"));
        directEntries.put("META-INF/TEST.SF", utf8("sig\n"));
        writeJar(directJar, directEntries);

        Path directPatchset = base.resolve("direct-patchset");
        Files.createDirectories(directPatchset.resolve("patches/json"));
        Files.createDirectories(directPatchset.resolve("content/classes/demo"));
        Files.createDirectories(directPatchset.resolve("content/classes/dev/sails/hooks"));
        Files.createDirectories(directPatchset.resolve("content/classes/dev/sails/mapped"));
        copyClass(directClasses, "demo/Added.class", directPatchset.resolve("content/classes/demo/Added.class"));
        copyClass(directClasses, "demo/AddedHook.class", directPatchset.resolve("content/classes/demo/AddedHook.class"));
        Files.writeString(directPatchset.resolve("patches/json/end_spawns.json"), """
                [
                  {"op": "test", "path": "/name", "value": "the_end"},
                  {"op": "add", "path": "/spawns/-", "value": "sails_mob"},
                  {"op": "add", "path": "/nested/new", "value": {"x": 1}},
                  {"op": "replace", "path": "/nested/keep", "value": false},
                  {"op": "remove", "path": "/nested/remove"},
                  {"op": "replace", "path": "/a~1b", "value": 5},
                  {"op": "replace", "path": "/tilde~0key", "value": 3}
                ]
                """, StandardCharsets.UTF_8);
        Files.writeString(directPatchset.resolve("patches/json/end_flags.json"), """
                [
                  {"op": "test", "path": "/nested/new/x", "value": 1},
                  {"op": "add", "path": "/flag", "value": true}
                ]
                """, StandardCharsets.UTF_8);
        Files.writeString(directPatchset.resolve("patches/client.patch"), directSpec(), StandardCharsets.UTF_8);

        Path output = base.resolve("out/client.jar");
        runPatcher(directJar, output, "client", PATCHSET, directPatchset, null);
        Map<String, byte[]> out = readJar(output);
        check(out.containsKey("demo/Added.class"), "class-add did not add demo/Added.class");
        check(out.containsKey("demo/AddedHook.class"), "class-add did not add demo/AddedHook.class");
        check(!out.containsKey("META-INF/TEST.SF"), "v3 patch did not strip signature files");
        String expectedJson = """
                {
                  "name": "the_end",
                  "spawns": [
                    "enderman",
                    "sails_mob"
                  ],
                  "nested": {
                    "keep": false,
                    "new": {
                      "x": 1
                    }
                  },
                  "a/b": 5,
                  "tilde~key": 3,
                  "flag": true
                }
                """;
        checkEquals(expectedJson, text(out, "data/minecraft/worldgen/biome/the_end.json"));
        check(!startsWithBom(out.get("data/minecraft/worldgen/biome/the_end.json")),
                "json-patch output must not have a BOM");

        Path output2 = base.resolve("out/client2.jar");
        runPatcher(directJar, output2, "client", PATCHSET, directPatchset, null);
        check(Arrays.equals(Files.readAllBytes(output), Files.readAllBytes(output2)),
                "v3 patcher output is not deterministic");

        verifyDirectBehaviour(output);
        verifyMappingFixture(base);
        verifyJsonAndValidationFailures(base, directJar, directPatchset);
    }

    private static String directSpec() {
        return String.join("\n",
                "spec-version\t3",
                "mc-version\t" + MC,
                "patchset-version\t" + PATCHSET,
                "class-add\tcontent/classes/demo/Added.class\tdemo/Added.class",
                "class-add\tcontent/classes/demo/AddedHook.class\tdemo/AddedHook.class",
                "hook-inject\tdemo/HookTarget\tentryAdd\t(IJ)I\tentry\tdev/sails/hooks/Hooks\tonEntry\t(Ldemo/HookTarget;IJ)V",
                "hook-inject\tdemo/HookTarget\tentryAdd\t(IJ)I\tbefore-return\tdev/sails/hooks/Hooks\tonBeforeReturn\t(Ldemo/HookTarget;IJI)V",
                "hook-inject\tdemo/HookTarget\tvoidMethod\t(I)V\tbefore-return\tdev/sails/hooks/Hooks\tonVoidReturn\t(Ldemo/HookTarget;I)V",
                "hook-inject\tdemo/HookTarget\t<init>\t(I)V\tbefore-return\tdev/sails/hooks/Hooks\tonCtor\t(Ldemo/HookTarget;I)V",
                "hook-inject\tdemo/HookTarget\twideMethod\t(JD)J\tbefore-return\tdev/sails/hooks/Hooks\tonWideReturn\t(Ldemo/HookTarget;JDJ)V",
                "hook-inject\tdemo/HookTarget\tinvokeBefore\t(I)I\tbefore-invoke:demo/HookTarget#inner(I)I\tdev/sails/hooks/Hooks\tonBeforeInvoke\t(Ldemo/HookTarget;I)V",
                "hook-inject\tdemo/HookTarget\tinvokeAfter\t(I)I\tafter-invoke:demo/HookTarget#inner(I)I\tdev/sails/hooks/Hooks\tonAfterInvoke\t(Ldemo/HookTarget;II)V",
                "hook-inject\tdemo/HookTarget\tinvokeAfterWide\t(J)I\tafter-invoke:demo/HookTarget#wideInner(J)J\tdev/sails/hooks/Hooks\tonAfterInvokeWide\t(Ldemo/HookTarget;JJ)V",
                "hook-inject\tdemo/HookTarget\tindexed\t(I)I\tbefore-invoke:demo/HookTarget#inner(I)I#2\tdev/sails/hooks/Hooks\tonBeforeInvoke\t(Ldemo/HookTarget;I)V",
                "hook-inject\tdemo/HookTarget\tgetWide\t()J\tafter-get:demo/HookTarget#wide:J\tdev/sails/hooks/Hooks\tonAfterGet\t(Ldemo/HookTarget;J)V",
                "hook-inject\tdemo/HookTarget\tsetWide\t(J)V\tafter-put:demo/HookTarget#wide:J\tdev/sails/hooks/Hooks\tonAfterPut\t(Ldemo/HookTarget;JJ)V",
                "hook-inject\tdemo/HookTarget\tsetAndReturn\t(J)J\tafter-put:demo/HookTarget#wide:J\tdev/sails/hooks/Hooks\tonAfterPut\t(Ldemo/HookTarget;JJ)V",
                "hook-inject\tdemo/HookTarget\tstaticEntry\t(II)I\tentry\tdev/sails/hooks/Hooks\tonStaticEntry\t(II)V",
                "hook-inject\tdemo/HookTarget\tboom\t()V\tentry\tdev/sails/hooks/Hooks\tonBoom\t()V",
                "hook-inject\tdemo/HookTarget\taddedHookTarget\t(IJ)V\tentry\tdemo/AddedHook\tonAdded\t(Ldemo/HookTarget;IJ)V",
                "call-redirect\tdemo/RedirectTarget\tcallSame\t(I)I\tdemo/RedirectTarget\thelper\t(I)I\tdemo/RedirectTarget\thelperAlt\t(I)I",
                "call-redirect\tdemo/RedirectTarget\tcallForward\t(I)I\tdemo/RedirectTarget\thelper\t(I)I\tdemo/RedirectHooks\tforwardHook\t(Ldemo/RedirectTarget;I)I",
                "call-redirect\tdemo/RedirectTarget\tindexed\t(I)I\tdemo/RedirectTarget\thelper\t(I)I\tdemo/RedirectTarget\thelperAlt\t(I)I\t2",
                "call-redirect\tdemo/RedirectTarget\tcallAdded\t(I)I\tdemo/RedirectTarget\thelper\t(I)I\tdemo/Added\tforward\t(Ldemo/RedirectTarget;I)I",
                "json-patch\tdata/minecraft/worldgen/biome/the_end.json\tpatches/json/end_spawns.json",
                "json-patch\tdata/minecraft/worldgen/biome/the_end.json\tpatches/json/end_flags.json",
                "") + "\n";
    }

    private static Path compileDirectFixture(Path base) throws IOException {
        Path src = base.resolve("direct-src");
        Path classes = base.resolve("direct-classes");
        Files.createDirectories(src.resolve("demo"));
        Files.createDirectories(src.resolve("dev/sails/hooks"));
        Files.createDirectories(classes);
        Files.writeString(src.resolve("demo/HookTarget.java"), """
                package demo;
                public class HookTarget {
                    public static final StringBuilder LOG = new StringBuilder();
                    public int value;
                    public long wide;
                    public HookTarget() { this.value = 5; }
                    public HookTarget(int start) { this.value = start; }
                    public int entryAdd(int a, long b) { return value + a + (int) b; }
                    public void voidMethod(int x) { value += x; }
                    public long wideMethod(long x, double y) { wide = x; return wide + (long) y; }
                    public int invokeBefore(int x) { return inner(x) + value; }
                    public int invokeAfter(int x) { return inner(x) + 1; }
                    public int invokeAfterWide(long x) { return (int) (wideInner(x) + 1); }
                    public long wideInner(long x) { return x * 2; }
                    public int indexed(int x) { return inner(x) + inner(x + 1); }
                    public int inner(int x) { return x * 2; }
                    public long getWide() { return wide + 5; }
                    public void setWide(long v) { wide = v; }
                    public long setAndReturn(long v) { wide = v; return wide + 1; }
                    public static int staticEntry(int a, int b) { return a + b; }
                    public static void boom() { }
                    public void addedHookTarget(int a, long b) { }
                }
                """, StandardCharsets.UTF_8);
        Files.writeString(src.resolve("dev/sails/hooks/Hooks.java"), """
                package dev.sails.hooks;
                import demo.HookTarget;
                public class Hooks {
                    public static void onEntry(HookTarget self, int a, long b) {
                        HookTarget.LOG.append("entry:" + a + "," + b + ";");
                    }
                    public static void onBeforeReturn(HookTarget self, int a, long b, int ret) {
                        HookTarget.LOG.append("return:" + ret + ";");
                    }
                    public static void onVoidReturn(HookTarget self, int x) {
                        HookTarget.LOG.append("voidReturn:" + x + "," + self.value + ";");
                    }
                    public static void onCtor(HookTarget self, int start) {
                        HookTarget.LOG.append("ctor:" + start + "," + self.value + ";");
                    }
                    public static void onWideReturn(HookTarget self, long x, double y, long ret) {
                        HookTarget.LOG.append("wideReturn:" + ret + ";");
                    }
                    public static void onBeforeInvoke(HookTarget self, int x) {
                        HookTarget.LOG.append("beforeInvoke:" + x + ";");
                    }
                    public static void onAfterInvoke(HookTarget self, int x, int ret) {
                        HookTarget.LOG.append("afterInvoke:" + x + "," + ret + ";");
                    }
                    public static void onAfterInvokeWide(HookTarget self, long x, long ret) {
                        HookTarget.LOG.append("afterWide:" + x + "," + ret + ";");
                    }
                    public static void onAfterGet(HookTarget self, long v) {
                        HookTarget.LOG.append("afterGet:" + v + ";");
                    }
                    public static void onAfterPut(HookTarget self, long arg, long v) {
                        HookTarget.LOG.append("afterPut:" + arg + "," + v + ";");
                    }
                    public static void onStaticEntry(int a, int b) {
                        HookTarget.LOG.append("staticEntry:" + a + "," + b + ";");
                    }
                    public static void onBoom() {
                        throw new RuntimeException("hook-boom");
                    }
                }
                """, StandardCharsets.UTF_8);
        Files.writeString(src.resolve("demo/RedirectTarget.java"), """
                package demo;
                public class RedirectTarget {
                    public int helper(int x) { return x * 2; }
                    public int helperAlt(int x) { return x * 3; }
                    public int callSame(int x) { return helper(x) + 10; }
                    public int callForward(int x) { return helper(x) + 20; }
                    public int callAdded(int x) { return helper(x) + 40; }
                    public int indexed(int x) { return helper(x) + helper(x + 10); }
                    public static int staticHelper(int x) { return x * 2; }
                    public static int staticForwardProbe(int x) { return staticHelper(x) + 1; }
                }
                """, StandardCharsets.UTF_8);
        Files.writeString(src.resolve("demo/RedirectHooks.java"), """
                package demo;
                public class RedirectHooks {
                    public static int forwardHook(RedirectTarget self, int x) { return x * 5; }
                }
                """, StandardCharsets.UTF_8);
        Files.writeString(src.resolve("demo/Added.java"), """
                package demo;
                public class Added {
                    public static String ping() { return "added-ping"; }
                    public static int forward(RedirectTarget self, int x) { return x * 7; }
                }
                """, StandardCharsets.UTF_8);
        Files.writeString(src.resolve("demo/AddedHook.java"), """
                package demo;
                public class AddedHook {
                    public static void onAdded(HookTarget self, int a, long b) {
                        HookTarget.LOG.append("addedHook:" + a + "," + b + ";");
                    }
                }
                """, StandardCharsets.UTF_8);
        compile(src, classes, List.of(), classes);
        return classes;
    }

    private static void verifyDirectBehaviour(Path jar) throws Exception {
        try (URLClassLoader loader = new URLClassLoader(new URL[]{jar.toUri().toURL()}, null)) {
            Class<?> hookTargetClass = loader.loadClass("demo.HookTarget");
            Field logField = hookTargetClass.getField("LOG");
            StringBuilder log = (StringBuilder) logField.get(null);
            Object target = hookTargetClass.getConstructor(int.class).newInstance(9);
            checkEquals("ctor:9,9;", log.toString());
            log.setLength(0);
            Object result = hookTargetClass.getMethod("entryAdd", int.class, long.class)
                    .invoke(target, 3, 4L);
            checkEquals(16, result);
            checkEquals("entry:3,4;return:16;", log.toString());

            log.setLength(0);
            hookTargetClass.getMethod("voidMethod", int.class).invoke(target, 2);
            checkEquals("voidReturn:2,11;", log.toString());

            log.setLength(0);
            result = hookTargetClass.getMethod("wideMethod", long.class, double.class)
                    .invoke(target, 7L, 2.5);
            checkEquals(9L, result);
            checkEquals("wideReturn:9;", log.toString());

            log.setLength(0);
            result = hookTargetClass.getMethod("invokeBefore", int.class).invoke(target, 4);
            checkEquals(19, result);
            checkEquals("beforeInvoke:4;", log.toString());

            log.setLength(0);
            result = hookTargetClass.getMethod("invokeAfter", int.class).invoke(target, 4);
            checkEquals(9, result);
            checkEquals("afterInvoke:4,8;", log.toString());

            log.setLength(0);
            result = hookTargetClass.getMethod("invokeAfterWide", long.class).invoke(target, 6L);
            checkEquals(13, result);
            checkEquals("afterWide:6,12;", log.toString());

            log.setLength(0);
            result = hookTargetClass.getMethod("indexed", int.class).invoke(target, 10);
            checkEquals(42, result);
            checkEquals("beforeInvoke:10;", log.toString());

            log.setLength(0);
            hookTargetClass.getMethod("setWide", long.class).invoke(target, 7L);
            result = hookTargetClass.getMethod("getWide").invoke(target);
            checkEquals(12L, result);
            checkEquals("afterPut:7,7;afterGet:7;", log.toString());

            log.setLength(0);
            result = hookTargetClass.getMethod("setAndReturn", long.class).invoke(target, 13L);
            checkEquals(14L, result);
            checkEquals(13L, hookTargetClass.getField("wide").getLong(target));
            checkEquals("afterPut:13,13;", log.toString());

            log.setLength(0);
            result = hookTargetClass.getMethod("staticEntry", int.class, int.class)
                    .invoke(null, 2, 3);
            checkEquals(5, result);
            checkEquals("staticEntry:2,3;", log.toString());

            boolean boomThrew = false;
            try {
                hookTargetClass.getMethod("boom").invoke(null);
            } catch (InvocationTargetException e) {
                boomThrew = e.getCause() != null
                        && String.valueOf(e.getCause().getMessage()).contains("hook-boom");
            }
            check(boomThrew, "hook exception did not propagate");

            log.setLength(0);
            hookTargetClass.getMethod("addedHookTarget", int.class, long.class)
                    .invoke(target, 3, 4L);
            checkEquals("addedHook:3,4;", log.toString());

            Class<?> added = loader.loadClass("demo.Added");
            checkEquals("added-ping", added.getMethod("ping").invoke(null));

            Class<?> redirectClass = loader.loadClass("demo.RedirectTarget");
            Object redirect = redirectClass.getConstructor().newInstance();
            checkEquals(16, redirectClass.getMethod("callSame", int.class).invoke(redirect, 2));
            checkEquals(35, redirectClass.getMethod("callForward", int.class).invoke(redirect, 3));
            checkEquals(40, redirectClass.getMethod("indexed", int.class).invoke(redirect, 2));
            checkEquals(54, redirectClass.getMethod("callAdded", int.class).invoke(redirect, 2));
            checkEquals(7, redirectClass.getMethod("staticForwardProbe", int.class)
                    .invoke(null, 3));
        }
    }

    private static void verifyMappingFixture(Path base) throws Exception {
        Path mapDir = base.resolve("mapped");
        Path src = mapDir.resolve("src");
        Path targetClasses = mapDir.resolve("target-classes");
        Path officialSrc = mapDir.resolve("official-src");
        Path officialClasses = mapDir.resolve("official-classes");
        Path addClasses = mapDir.resolve("add-classes");
        Files.createDirectories(src.resolve("obf"));
        Files.createDirectories(targetClasses);
        Files.createDirectories(officialSrc.resolve("demo"));
        Files.createDirectories(officialClasses);
        Files.createDirectories(addClasses);
        Files.writeString(src.resolve("obf/Target.java"), """
                package obf;
                public class Target {
                    public int b;
                    public Target() { this.b = 4; }
                    public int a() { return b + 1; }
                    public int t(int x) { return x + b; }
                }
                """, StandardCharsets.UTF_8);
        compile(src, targetClasses, List.of(), targetClasses);
        Files.writeString(officialSrc.resolve("demo/OfficialTarget.java"), """
                package demo;
                public class OfficialTarget {
                    public int value;
                    public OfficialTarget() { this.value = 4; }
                    public int value() { return value + 1; }
                    public int add(int x) { return x + value; }
                }
                """, StandardCharsets.UTF_8);
        compile(officialSrc, officialClasses, List.of(), officialClasses);

        Path addSrc = mapDir.resolve("add-src");
        Files.createDirectories(addSrc.resolve("demo"));
        Files.createDirectories(addSrc.resolve("dev/sails/mapped"));
        Files.writeString(addSrc.resolve("demo/MappedHelper.java"), """
                package demo;
                public class MappedHelper {
                    public static OfficialTarget make() { return new OfficialTarget(); }
                    public static int read(OfficialTarget t) { return t.value() + t.value; }
                    public static int callAdd(OfficialTarget t, int x) { return t.add(x); }
                }
                """, StandardCharsets.UTF_8);
        Files.writeString(addSrc.resolve("dev/sails/mapped/MappedHooks.java"), """
                package dev.sails.mapped;
                import demo.OfficialTarget;
                public class MappedHooks {
                    public static final StringBuilder LOG = new StringBuilder();
                    public static void onAdd(OfficialTarget self, int x) {
                        LOG.append("mappedAdd:" + x + "," + self.value + ";");
                    }
                }
                """, StandardCharsets.UTF_8);
        compile(addSrc, addClasses, List.of(officialClasses), addClasses);

        Path inputJar = mapDir.resolve("obf-input.jar");
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("obf/Target.class", Files.readAllBytes(targetClasses.resolve("obf/Target.class")));
        entries.put("assets/keep.txt", utf8("keep\n"));
        writeJar(inputJar, entries);

        Path mappingsFile = mapDir.resolve("client_mappings.txt");
        Files.writeString(mappingsFile, """
                demo.OfficialTarget -> obf.Target:
                    int value -> b
                    int value() -> a
                    1:1:int add(int) -> t
                """, StandardCharsets.UTF_8);

        Path patchset = mapDir.resolve("patchset");
        Files.createDirectories(patchset.resolve("patches"));
        Files.createDirectories(patchset.resolve("content/classes/demo"));
        Files.createDirectories(patchset.resolve("content/classes/dev/sails/mapped"));
        Files.copy(addClasses.resolve("demo/MappedHelper.class"),
                patchset.resolve("content/classes/demo/MappedHelper.class"));
        Files.copy(addClasses.resolve("dev/sails/mapped/MappedHooks.class"),
                patchset.resolve("content/classes/dev/sails/mapped/MappedHooks.class"));
        Files.writeString(patchset.resolve("patches/client.patch"), String.join("\n",
                "spec-version\t3",
                "mc-version\t" + MC,
                "patchset-version\t" + PATCHSET,
                "class-add\tcontent/classes/demo/MappedHelper.class\tdemo/MappedHelper.class",
                "class-add\tcontent/classes/dev/sails/mapped/MappedHooks.class\tdev/sails/mapped/MappedHooks.class",
                "hook-inject\tdemo/OfficialTarget\tadd\t(I)I\tentry\tdev/sails/mapped/MappedHooks\tonAdd\t(Ldemo/OfficialTarget;I)V",
                "") + "\n", StandardCharsets.UTF_8);

        Path out = mapDir.resolve("out.jar");
        runPatcher(inputJar, out, "client", PATCHSET, patchset, mappingsFile);
        Map<String, byte[]> outEntries = readJar(out);
        check(outEntries.containsKey("obf/Target.class"), "mapped target missing");
        check(outEntries.containsKey("demo/MappedHelper.class"), "remapped class-add missing");
        check(outEntries.containsKey("dev/sails/mapped/MappedHooks.class"),
                "sails-owned class-add missing");

        try (URLClassLoader loader = new URLClassLoader(new URL[]{out.toUri().toURL()}, null)) {
            Class<?> targetClass = loader.loadClass("obf.Target");
            Object target = targetClass.getConstructor().newInstance();
            checkEquals(5, targetClass.getMethod("a").invoke(target));
            checkEquals(4, targetClass.getField("b").getInt(target));
            checkEquals(7, targetClass.getMethod("t", int.class).invoke(target, 3));
            Class<?> hooksClass = loader.loadClass("dev.sails.mapped.MappedHooks");
            StringBuilder log = (StringBuilder) hooksClass.getField("LOG").get(null);
            checkEquals("mappedAdd:3,4;", log.toString());

            Class<?> helperClass = loader.loadClass("demo.MappedHelper");
            Object made = helperClass.getMethod("make").invoke(null);
            checkEquals("obf.Target", made.getClass().getName());
            checkEquals(9, helperClass.getMethod("read", targetClass).invoke(null, made));
            checkEquals(7, helperClass.getMethod("callAdd", targetClass, int.class)
                    .invoke(null, made, 3));
        }

        Path missingMappingsOut = mapDir.resolve("no-mappings.jar");
        expectFailure(() -> runPatcher(inputJar, missingMappingsOut, "client", PATCHSET, patchset, null),
                "--mappings");
        check(!Files.exists(missingMappingsOut), "failed mapping patch must not produce output");

        Path badMappings = mapDir.resolve("bad_mappings.txt");
        Files.writeString(badMappings, """
                demo.OfficialTarget -> obf.Target:
                    int value -> b
                    int value() -> a
                    int add(int) -> z
                """, StandardCharsets.UTF_8);
        expectFailure(() -> runPatcher(inputJar, missingMappingsOut, "client", PATCHSET, patchset,
                badMappings), "missing method");
        check(!Files.exists(missingMappingsOut), "failed mapped member patch must not produce output");

        Path directPatchset = mapDir.resolve("missing-class-patchset");
        Files.createDirectories(directPatchset.resolve("patches"));
        Files.createDirectories(directPatchset.resolve("content/classes"));
        Files.writeString(directPatchset.resolve("patches/client.patch"), String.join("\n",
                "spec-version\t3",
                "mc-version\t" + MC,
                "patchset-version\t" + PATCHSET,
                "hook-inject\tdemo/Missing\tm\t()V\tentry\tdev/sails/mapped/MappedHooks\tonNothing\t()V",
                "") + "\n", StandardCharsets.UTF_8);
        Path missingClassMap = mapDir.resolve("missing_class_mappings.txt");
        Files.writeString(missingClassMap, "demo.Missing -> obf.DoesNotExist:\n", StandardCharsets.UTF_8);
        expectFailure(() -> runPatcher(inputJar, missingMappingsOut, "client", PATCHSET,
                directPatchset, missingClassMap), "does not exist");
        check(!Files.exists(missingMappingsOut), "failed missing-class mapping must not produce output");
    }

    private static void verifyJsonAndValidationFailures(Path base, Path directJar,
                                                        Path directPatchset) throws Exception {
        Path errorDir = base.resolve("errors");
        Files.createDirectories(errorDir);
        Path sentinel = errorDir.resolve("sentinel.jar");
        Files.writeString(sentinel, "SENTINEL", StandardCharsets.UTF_8);
        Map<String, byte[]> inputEntries = readJar(directJar);

        expectFailure(() -> runPatcherWithSpec(errorDir, "j1", directJar, sentinel, String.join("\n",
                "spec-version\t3",
                "mc-version\t" + MC,
                "patchset-version\t" + PATCHSET,
                "json-patch\tdata/minecraft/worldgen/biome/the_end.json\tfail-test.json",
                "") + "\n", fileMap("fail-test.json",
                "[{\"op\":\"test\",\"path\":\"/name\",\"value\":\"wrong\"}]")),
                "test operation failed");
        checkEquals("SENTINEL", Files.readString(sentinel, StandardCharsets.UTF_8));

        expectFailure(() -> runPatcherWithSpec(errorDir, "j2", directJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "json-patch\tdata/minecraft/worldgen/biome/the_end.json\tp.json", "") + "\n",
                fileMap("p.json", "[{\"op\":\"remove\",\"path\":\"/missing\"}]")), "does not exist");
        expectFailure(() -> runPatcherWithSpec(errorDir, "j3", directJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "json-patch\tdata/minecraft/worldgen/biome/the_end.json\tp.json", "") + "\n",
                fileMap("p.json", "[{\"op\":\"move\",\"path\":\"/name\",\"from\":\"/x\"}]")),
                "unsupported operation");
        expectFailure(() -> runPatcherWithSpec(errorDir, "j4", directJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "json-patch\tdata/minecraft/worldgen/biome/the_end.json\tp.json", "") + "\n",
                fileMap("p.json", "[{\"op\":\"add\",\"path\":\"/x\",\"value\":1,"
                        + "\"op\":\"add\"}]")), "duplicate JSON object key");
        expectFailure(() -> runPatcherWithSpec(errorDir, "j5", directJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "json-patch\tdata/minecraft/worldgen/biome/the_end.json\tp.json", "") + "\n",
                fileMap("p.json", "[{\"op\":\"remove\",\"path\":\"\"}]")), "cannot remove");
        expectFailure(() -> runPatcherWithSpec(errorDir, "j6", directJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "json-patch\tdata/minecraft/worldgen/biome/the_end.json\tp.json",
                "resource-append-line\tdata/minecraft/worldgen/biome/the_end.json\tX", "") + "\n",
                fileMap("p.json", "[{\"op\":\"add\",\"path\":\"/x\",\"value\":1}]")),
                "conflict");

        // JSON schema/duplicate existing key and root replace.
        Map<String, byte[]> dupEntries = new LinkedHashMap<>(inputEntries);
        dupEntries.put("data/dup.json", utf8("{\"a\":1,\"a\":2}"));
        Path dupJar = errorDir.resolve("dup.jar");
        writeJar(dupJar, dupEntries);
        expectFailure(() -> runPatcherWithSpec(errorDir, "j7", dupJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "json-patch\tdata/dup.json\tp.json", "") + "\n",
                fileMap("p.json", "[{\"op\":\"add\",\"path\":\"/x\",\"value\":1}]")),
                "duplicate JSON object key");
        Path rootOut = errorDir.resolve("root-out.jar");
        runPatcherWithSpec(errorDir, "j8", directJar, rootOut, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "json-patch\tdata/minecraft/worldgen/biome/the_end.json\tp.json", "") + "\n",
                fileMap("p.json", "[{\"op\":\"replace\",\"path\":\"\",\"value\":{\"ok\":true}}]"));
        checkEquals("{\n  \"ok\": true\n}\n",
                text(readJar(rootOut), "data/minecraft/worldgen/biome/the_end.json"));

        // v3 operations must be rejected in a spec-version 2 file.
        expectFailure(() -> runPatcherWithSpec(errorDir, "v2reject", directJar, sentinel,
                String.join("\n", "spec-version\t2", "mc-version\t" + MC,
                        "patchset-version\t" + PATCHSET,
                        "resource-copy\t../escape.txt\tassets/x.txt", "") + "\n",
                Map.of()), "source path");
        expectFailure(() -> runPatcherWithSpec(errorDir, "v2op", directJar, sentinel,
                String.join("\n", "spec-version\t2", "mc-version\t" + MC,
                        "patchset-version\t" + PATCHSET,
                        "json-patch\tdata/keep.json\tp.json", "") + "\n",
                fileMap("p.json", "[]")), "requires spec-version 3");

        // Hook-inject failure cases.
        expectFailure(() -> runPatcherWithSpec(errorDir, "h1", directJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "hook-inject\tdemo/HookTarget\t<init>\t(I)V\tentry\tdev/sails/hooks/Hooks\tonCtor\t(Ldemo/HookTarget;I)V",
                "") + "\n", Map.of()), "forbidden on constructor");
        expectFailure(() -> runPatcherWithSpec(errorDir, "h2", directJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "hook-inject\tdemo/HookTarget\tvoidMethod\t(I)V\tbefore-invoke:demo/HookTarget#inner(I)I\tdev/sails/hooks/Hooks\tonBeforeInvoke\t(Ldemo/HookTarget;I)V",
                "") + "\n", Map.of()), "matched no instruction");
        expectFailure(() -> runPatcherWithSpec(errorDir, "h3", directJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "hook-inject\tdemo/HookTarget\tindexed\t(I)I\tbefore-invoke:demo/HookTarget#inner(I)I#3\tdev/sails/hooks/Hooks\tonBeforeInvoke\t(Ldemo/HookTarget;I)V",
                "") + "\n", Map.of()), "requested #3");
        expectFailure(() -> runPatcherWithSpec(errorDir, "h4", directJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "hook-inject\tdemo/HookTarget\tentryAdd\t(IJ)I\tentry\tdev/sails/hooks/Hooks\tonBeforeInvoke\t(Ldemo/HookTarget;I)V",
                "") + "\n", Map.of()), "does not match automatic context");

        // call-redirect failure cases.
        expectFailure(() -> runPatcherWithSpec(errorDir, "c1", directJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "call-redirect\tdemo/RedirectTarget\tcallSame\t(I)I\tdemo/RedirectTarget\thelper\t(I)I\tdemo/HookTarget\tstaticEntry\t(II)I",
                "") + "\n", Map.of()), "static-forwarding descriptor");
        expectFailure(() -> runPatcherWithSpec(errorDir, "c2", directJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "call-redirect\tdemo/RedirectTarget\tstaticForwardProbe\t(I)I\tdemo/RedirectTarget\tstaticHelper\t(I)I\tdemo/RedirectHooks\tforwardHook\t(Ldemo/RedirectTarget;I)I",
                "") + "\n", Map.of()), "only allowed for invokevirtual or invokeinterface");
        expectFailure(() -> runPatcherWithSpec(errorDir, "c3", directJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "call-redirect\tdemo/RedirectTarget\tcallSame\t(I)I\tdemo/RedirectTarget\thelper\t(I)I\tdemo/RedirectTarget\thelperAlt\t(I)I\t2",
                "") + "\n", Map.of()), "requested #2");
        expectFailure(() -> runPatcherWithSpec(errorDir, "c4", directJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "call-redirect\tdemo/RedirectTarget\tcallSame\t(I)I\tdemo/RedirectTarget\thelper\t(I)I\tdemo/HookTarget\tstaticEntry\t(II)I",
                "") + "\n", Map.of()), "static-forwarding descriptor");

        // Added class is frozen; destination must not exist; class-add path must match this_class.
        expectFailure(() -> runPatcherWithSpec(errorDir, "a1", directJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "class-add\tclass/Added.class\tdemo/Added.class",
                "class-string-replace\tdemo/Added.class\tadded-ping\tchanged",
                "") + "\n", copyClassMap(directPatchset.resolve("content/classes/demo/Added.class"),
                "class/Added.class")), "conflict");
        expectFailure(() -> runPatcherWithSpec(errorDir, "a2", directJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "class-add\tclass/Added.class\tdemo/Added.class",
                "hook-inject\tdemo/Added\tping\t()Ljava/lang/String;\tentry\tdev/sails/hooks/Hooks\tonBoom\t()V",
                "") + "\n", copyClassMap(directPatchset.resolve("content/classes/demo/Added.class"),
                "class/Added.class")), "conflict");
        expectFailure(() -> runPatcherWithSpec(errorDir, "a3", directJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "class-add\tclass/Added.class\tdemo/Wrong.class",
                "") + "\n", copyClassMap(directPatchset.resolve("content/classes/demo/Added.class"),
                "class/Added.class")), "must equal");
        expectFailure(() -> runPatcherWithSpec(errorDir, "a4", directJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "class-add\tclass/Added.class\tdemo/Added.class",
                "class-add\tclass/Added.class\tdemo/Added.class",
                "") + "\n", copyClassMap(directPatchset.resolve("content/classes/demo/Added.class"),
                "class/Added.class")), "conflict");
        expectFailure(() -> runPatcherWithSpec(errorDir, "a5", directJar, sentinel, String.join("\n",
                "spec-version\t3", "mc-version\t" + MC, "patchset-version\t" + PATCHSET,
                "class-add\t../outside.class\tdemo/Added.class",
                "") + "\n", Map.of()), "source path");
    }

    private static Map<String, byte[]> fileMap(String name, String content) {
        return Map.of(name, utf8(content));
    }

    private static Map<String, byte[]> copyClassMap(Path classFile, String path) throws IOException {
        Map<String, byte[]> map = new LinkedHashMap<>();
        map.put(path, Files.readAllBytes(classFile));
        return map;
    }

    private static void runPatcherWithSpec(Path base, String name, Path input, Path output,
                                           String spec, Map<String, byte[]> files) throws Exception {
        Path dir = base.resolve("patchset-" + name);
        Files.createDirectories(dir.resolve("patches"));
        for (Map.Entry<String, byte[]> file : files.entrySet()) {
            Path target = dir.resolve(file.getKey());
            if (target.getParent() != null) {
                Files.createDirectories(target.getParent());
            }
            Files.write(target, file.getValue());
        }
        Files.writeString(dir.resolve("patches/client.patch"), spec, StandardCharsets.UTF_8);
        runPatcher(input, output, "client", PATCHSET, dir, null);
    }

    private static Path compile(Path srcDir, Path outDir, List<Path> classpathDirs,
                                Path classOutput) throws IOException {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new IllegalStateException("A JDK is required to run patcher self-tests");
        }
        List<String> sources = new ArrayList<>();
        try (var walk = Files.walk(srcDir)) {
            for (Path p : (Iterable<Path>) walk.filter(p -> p.toString().endsWith(".java"))::iterator) {
                sources.add(p.toString());
            }
        }
        StringBuilder cp = new StringBuilder();
        for (Path dir : classpathDirs) {
            if (cp.length() > 0) {
                cp.append(java.io.File.pathSeparator);
            }
            cp.append(dir);
        }
        List<String> args = new ArrayList<>();
        args.add("--release");
        args.add("17");
        args.add("-d");
        args.add(classOutput.toString());
        if (cp.length() > 0) {
            args.add("-cp");
            args.add(cp.toString());
        }
        args.addAll(sources);
        int exit = compiler.run(null, null, null, args.toArray(String[]::new));
        if (exit != 0) {
            throw new IOException("Fixture compilation failed with exit " + exit);
        }
        return outDir;
    }

    private static Path compile(Path srcDir, Path outDir, List<Path> classpathDirs) throws IOException {
        return compile(srcDir, outDir, classpathDirs, outDir);
    }

    private static void runPatcher(Path input, Path output, String side, String patchsetVersion,
                                   Path patchsetDir, Path mappings) throws Exception {
        List<String> args = new ArrayList<>(List.of(
                "--input", input.toString(),
                "--output", output.toString(),
                "--side", side,
                "--mc-version", MC,
                "--patchset-version", patchsetVersion,
                "--patchset-dir", patchsetDir.toString()));
        if (mappings != null) {
            args.add("--mappings");
            args.add(mappings.toString());
        }
        SailsPatcher.run(args.toArray(String[]::new));
    }

    private static byte[] readClass(Path classes, String relative) throws IOException {
        return Files.readAllBytes(classes.resolve(relative));
    }

    private static void copyClass(Path classes, String relative, Path target) throws IOException {
        Files.createDirectories(target.getParent());
        Files.copy(classes.resolve(relative), target);
    }

    private static void writeJar(Path jar, Map<String, byte[]> entries) throws IOException {
        if (jar.getParent() != null) {
            Files.createDirectories(jar.getParent());
        }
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

    private static boolean startsWithBom(byte[] data) {
        return data != null && data.length >= 3 && data[0] == (byte) 0xEF
                && data[1] == (byte) 0xBB && data[2] == (byte) 0xBF;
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

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void checkEquals(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("Expected: " + expected + " Actual: " + actual);
        }
    }
}