package dev.sails.patcher;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.AnalyzerException;
import org.objectweb.asm.tree.analysis.BasicValue;
import org.objectweb.asm.tree.analysis.BasicVerifier;
import org.objectweb.asm.util.CheckClassAdapter;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Read-only class lookup and hierarchy model for the class layer. Classes are
 * inspected from bytes (input jar, earlier class-add entries, or JDK module
 * resources) and are never loaded or initialized.
 */
final class ClassPool {
    // Git Hub@ Star sailsClover
    private final Function<String, byte[]> entries;
    private final Map<String, byte[]> addedClasses;
    private final Map<String, ClassSummary> summaries = new HashMap<>();

    ClassPool(Function<String, byte[]> entries, Map<String, byte[]> addedClasses) {
        this.entries = entries;
        this.addedClasses = addedClasses;
    }

    byte[] classBytes(String internalName) {
        byte[] added = addedClasses.get(internalName);
        if (added != null) {
            return added;
        }
        byte[] entry = entries.apply(internalName + ".class");
        if (entry != null) {
            return entry;
        }
        return jdkClassBytes(internalName);
    }

    byte[] jarOrAddedBytes(String internalName) {
        byte[] added = addedClasses.get(internalName);
        if (added != null) {
            return added;
        }
        return entries.apply(internalName + ".class");
    }

    boolean hasJarOrAddedClass(String internalName) {
        return addedClasses.containsKey(internalName)
                || entries.apply(internalName + ".class") != null;
    }

    boolean isAddedClass(String internalName) {
        return addedClasses.containsKey(internalName);
    }

    ClassSummary summary(String internalName) throws IOException {
        if (summaries.containsKey(internalName)) {
            return summaries.get(internalName);
        }
        byte[] bytes = classBytes(internalName);
        if (bytes == null) {
            return null;
        }
        ClassSummary parsed = parseSummary(bytes, internalName);
        summaries.put(internalName, parsed);
        return parsed;
    }

    ClassSummary requireSummary(String internalName) throws IOException {
        ClassSummary summary = summary(internalName);
        if (summary == null) {
            throw new IOException("Unable to resolve class hierarchy type '" + internalName
                    + "' in the input jar or JDK runtime");
        }
        return summary;
    }

    void invalidateSummary(String internalName) {
        summaries.remove(internalName);
    }

    private static ClassSummary parseSummary(byte[] bytes, String label) throws IOException {
        try {
            ClassReader reader = new ClassReader(bytes);
            SummaryVisitor visitor = new SummaryVisitor();
            reader.accept(visitor, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return visitor.summary;
        } catch (RuntimeException e) {
            throw new IOException("Failed to parse class file " + label + ": " + e.getMessage(), e);
        }
    }

    MethodInfo findDeclaredMethod(String owner, String name, String desc) throws IOException {
        ClassSummary summary = summary(owner);
        if (summary == null) {
            return null;
        }
        Integer access = summary.methods.get(name + desc);
        return access == null ? null : new MethodInfo(owner, name, desc, access);
    }

    MethodInfo findMethod(String owner, String name, String desc) throws IOException {
        Set<String> visited = new HashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        queue.add(owner);
        while (!queue.isEmpty()) {
            String current = queue.removeFirst();
            if (!visited.add(current)) {
                continue;
            }
            ClassSummary summary = summary(current);
            if (summary == null) {
                continue;
            }
            Integer access = summary.methods.get(name + desc);
            if (access != null) {
                return new MethodInfo(current, name, desc, access);
            }
            if (summary.superName != null) {
                queue.add(summary.superName);
            }
            for (String iface : summary.interfaces) {
                queue.add(iface);
            }
        }
        return null;
    }

    boolean isInterface(String internalName) throws IOException {
        ClassSummary summary = requireSummary(internalName);
        return summary.isInterface();
    }

    private String commonSuperClass(String type1, String type2) throws IOException {
        if (type1.equals(type2)) {
            return type1;
        }
        if (isArray(type1) || isArray(type2)) {
            if (isAssignable(type1, type2)) {
                return type1;
            }
            if (isAssignable(type2, type1)) {
                return type2;
            }
            return "java/lang/Object";
        }
        if (isAssignable(type1, type2)) {
            return type1;
        }
        if (isAssignable(type2, type1)) {
            return type2;
        }
        ClassSummary summary1 = requireSummary(type1);
        if (summary1.isInterface()) {
            return "java/lang/Object";
        }
        String current = type1;
        while (true) {
            ClassSummary summary = requireSummary(current);
            if (summary.superName == null) {
                return "java/lang/Object";
            }
            current = summary.superName;
            if (isAssignable(current, type2)) {
                return current;
            }
        }
    }

    private boolean isAssignable(String target, String source) throws IOException {
        if (target.equals(source)) {
            return true;
        }
        if (target.equals("java/lang/Object") && !isPrimitiveDescriptor(source)) {
            return true;
        }
        if (isArray(source)) {
            if (target.equals("java/lang/Cloneable") || target.equals("java/io/Serializable")) {
                return true;
            }
            if (!isArray(target)) {
                return false;
            }
            return arrayAssignable(target, source);
        }
        if (isArray(target)) {
            return false;
        }
        // Git H ub @ Star sailsClover
        Set<String> visited = new HashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        queue.add(source);
        while (!queue.isEmpty()) {
            String current = queue.removeFirst();
            if (!visited.add(current)) {
                continue;
            }
            if (current.equals(target)) {
                return true;
            }
            ClassSummary summary = summary(current);
            if (summary == null) {
                continue;
            }
            if (summary.superName != null) {
                queue.add(summary.superName);
            }
            for (String iface : summary.interfaces) {
                queue.add(iface);
            }
        }
        return false;
    }

    private boolean arrayAssignable(String target, String source) throws IOException {
        String targetComponent = target.substring(1);
        String sourceComponent = source.substring(1);
        if (targetComponent.equals(sourceComponent)) {
            return true;
        }
        if (targetComponent.startsWith("L") && sourceComponent.startsWith("L")) {
            return isAssignable(objectInternalName(targetComponent), objectInternalName(sourceComponent));
        }
        if (targetComponent.startsWith("L") && sourceComponent.startsWith("[")) {
            return isAssignable(objectInternalName(targetComponent), sourceComponent);
        }
        if (targetComponent.startsWith("[") && sourceComponent.startsWith("[")) {
            return arrayAssignable(targetComponent, sourceComponent);
        }
        return false;
    }

    private static String objectInternalName(String objectDescriptor) {
        return objectDescriptor.substring(1, objectDescriptor.length() - 1);
    }

    private static boolean isArray(String value) {
        return value != null && value.startsWith("[");
    }

    private static boolean isPrimitiveDescriptor(String value) {
        return value != null && value.length() == 1 && "BCDFIJSZ".indexOf(value.charAt(0)) >= 0;
    }

    private static byte[] jdkClassBytes(String internalName) {
        String resource = internalName + ".class";
        try (InputStream in = ClassLoader.getSystemResourceAsStream(resource)) {
            if (in != null) {
                return in.readAllBytes();
            }
        } catch (IOException ignored) {
            // Fall through to the bootstrap resource lookup.
        }
        try (InputStream in = Object.class.getResourceAsStream("/" + resource)) {
            return in == null ? null : in.readAllBytes();
        } catch (IOException ignored) {
            return null;
        }
    }

    byte[] recomputeFramesAndVerify(byte[] bytes, String className) throws IOException {
        byte[] recomputed;
        try {
            ClassNode node = new ClassNode(Opcodes.ASM9);
            new ClassReader(bytes).accept(node, ClassReader.SKIP_FRAMES);
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS) {
                @Override
                protected String getCommonSuperClass(String type1, String type2) {
                    try {
                        return commonSuperClass(type1, type2);
                    } catch (IOException e) {
                        throw new HierarchyException(e);
                    }
                }
            };
            node.accept(writer);
            recomputed = writer.toByteArray();
        } catch (HierarchyException e) {
            throw new IOException("Failed to resolve class hierarchy for " + className + ": "
                    + e.getCause().getMessage(), e.getCause());
        } catch (RuntimeException e) {
            throw new IOException("Failed to recompute frames for " + className + ": "
                    + e.getMessage(), e);
        }
        verify(recomputed, className);
        return recomputed;
    }

    void verify(byte[] bytes, String className) throws IOException {
        try {
            ClassReader reader = new ClassReader(bytes);
            reader.accept(new CheckClassAdapter(new ClassWriter(0)), 0);
        } catch (RuntimeException e) {
            throw new IOException("Class structural verification failed for " + className + ": "
                    + e.getMessage(), e);
        }
        try {
            ClassNode node = new ClassNode(Opcodes.ASM9);
            new ClassReader(bytes).accept(node, 0);
            for (MethodNode method : node.methods) {
                if ((method.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) {
                    continue;
                }
                Analyzer<BasicValue> analyzer = new Analyzer<>(new BasicVerifier());
                try {
                    analyzer.analyze(node.name, method);
                } catch (AnalyzerException e) {
                    throw new IOException("Bytecode verification failed for " + className + "."
                            + method.name + method.desc + ": " + e.getMessage(), e);
                }
            }
        } catch (RuntimeException e) {
            throw new IOException("Bytecode verification failed for " + className + ": "
                    + e.getMessage(), e);
        }
    }

    private static final class HierarchyException extends RuntimeException {
        HierarchyException(IOException cause) {
            super(cause);
        }
    }

    static final class MethodInfo {
        final String owner;
        final String name;
        final String desc;
        final int access;

        MethodInfo(String owner, String name, String desc, int access) {
            this.owner = owner;
            this.name = name;
            this.desc = desc;
            this.access = access;
        }

        boolean isStatic() {
            return (access & Opcodes.ACC_STATIC) != 0;
        }
    }

    static final class ClassSummary {
        int access;
        String name;
        String superName;
        final List<String> interfaces = new ArrayList<>();
        final Map<String, Integer> methods = new HashMap<>();
        final Map<String, Integer> fields = new HashMap<>();

        boolean isInterface() {
            return (access & Opcodes.ACC_INTERFACE) != 0;
        }
    }

    private static final class SummaryVisitor extends ClassVisitor {
        final ClassSummary summary = new ClassSummary();

        SummaryVisitor() {
            super(Opcodes.ASM9);
        }

        @Override
        public void visit(int version, int access, String name, String signature,
                          String superName, String[] interfaces) {
            summary.access = access;
            summary.name = name;
            summary.superName = superName;
            if (interfaces != null) {
                for (String iface : interfaces) {
                    summary.interfaces.add(iface);
                }
            }
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor,
                                         String signature, String[] exceptions) {
            summary.methods.put(name + descriptor, access);
            return null;
        }

        @Override
        public org.objectweb.asm.FieldVisitor visitField(int access, String name, String descriptor,
                                                         String signature, Object value) {
            summary.fields.put(name + ':' + descriptor, access);
            return null;
        }
    }
}