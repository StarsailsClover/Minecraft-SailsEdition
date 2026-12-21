package dev.sails.patcher;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Class-file transformations for class-add, hook-inject and call-redirect.
 * Transformations operate purely on bytecode and never load target classes.
 */
final class ClassTransformer {
    // Git Hub@ Star sailsClover
    private ClassTransformer() {
    }

    enum PointKind {
        ENTRY, BEFORE_RETURN, BEFORE_INVOKE, AFTER_INVOKE, AFTER_GET, AFTER_PUT
    }

    record HookPoint(PointKind kind, String owner, String name, String desc, Integer index) {
        String describe() {
            String base = switch (kind) {
                case ENTRY -> "entry";
                case BEFORE_RETURN -> "before-return";
                case BEFORE_INVOKE -> "before-invoke";
                case AFTER_INVOKE -> "after-invoke";
                case AFTER_GET -> "after-get";
                case AFTER_PUT -> "after-put";
            };
            if (owner == null) {
                return base;
            }
            return base + ':' + owner + '#' + name + (kind == PointKind.AFTER_GET || kind == PointKind.AFTER_PUT
                    ? ':' : "") + desc + (index == null ? "" : "#" + index);
        }
    }

    record HookRequest(String owner, String name, String desc, HookPoint point,
                       String hookOwner, String hookName, String hookDesc) {
    }

    record RedirectRequest(String owner, String name, String desc,
                           String oldOwner, String oldName, String oldDesc,
                           String newOwner, String newName, String newDesc, Integer index) {
    }

    record ClassAddResult(String internalName, byte[] bytes) {
    }

    static HookPoint parsePoint(String raw) throws IOException {
        if (raw == null || raw.isEmpty() || hasWhitespace(raw)) {
            throw new IOException("invalid hook point '" + raw + "'");
        }
        if (raw.equals("entry")) {
            return new HookPoint(PointKind.ENTRY, null, null, null, null);
        }
        if (raw.equals("before-return")) {
            return new HookPoint(PointKind.BEFORE_RETURN, null, null, null, null);
        }
        int colon = raw.indexOf(':');
        if (colon <= 0) {
            throw new IOException("unsupported hook point '" + raw + "'");
        }
        String prefix = raw.substring(0, colon);
        String rest = raw.substring(colon + 1);
        PointKind kind = switch (prefix) {
            case "before-invoke" -> PointKind.BEFORE_INVOKE;
            case "after-invoke" -> PointKind.AFTER_INVOKE;
            case "after-get" -> PointKind.AFTER_GET;
            case "after-put" -> PointKind.AFTER_PUT;
            default -> throw new IOException("unsupported hook point '" + raw + "'");
        };
        if (rest.isEmpty()) {
            throw new IOException("hook point '" + raw + "' is missing its target symbol");
        }
        Integer index = null;
        int firstHash = rest.indexOf('#');
        if (firstHash <= 0 || firstHash == rest.length() - 1) {
            if (kind == PointKind.BEFORE_INVOKE || kind == PointKind.AFTER_INVOKE) {
                throw new IOException("hook point '" + raw + "' must use <owner>#<name><desc>");
            }
            throw new IOException("hook point '" + raw + "' must use <owner>#<name>:<desc>");
        }
        String afterFirst = rest.substring(firstHash + 1);
        int secondHash = afterFirst.indexOf('#');
        if (secondHash >= 0) {
            String indexText = afterFirst.substring(secondHash + 1);
            if (!indexText.matches("[0-9]+")) {
                throw new IOException("invalid hook point index in '" + raw + "'");
            }
            if (!indexText.matches("[1-9][0-9]*")) {
                throw new IOException("hook point index must be a positive 1-based integer: '" + raw + "'");
            }
            try {
                index = Integer.parseInt(indexText);
            } catch (NumberFormatException e) {
                throw new IOException("hook point index out of range in '" + raw + "'", e);
            }
            afterFirst = afterFirst.substring(0, secondHash);
            if (afterFirst.indexOf('#') >= 0) {
                throw new IOException("malformed hook point '" + raw + "'");
            }
            rest = rest.substring(0, firstHash + 1) + afterFirst;
        }
        if (kind == PointKind.BEFORE_INVOKE || kind == PointKind.AFTER_INVOKE) {
            int hash = rest.indexOf('#');
            if (hash <= 0) {
                throw new IOException("hook point '" + raw + "' must use <owner>#<name><desc>");
            }
            String owner = rest.substring(0, hash);
            String member = rest.substring(hash + 1);
            int paren = member.indexOf('(');
            if (paren <= 0) {
                throw new IOException("hook point '" + raw + "' is missing a method descriptor");
            }
            String name = member.substring(0, paren);
            String desc = member.substring(paren);
            requireInternalName(owner, "hook point owner", raw);
            if (!Descriptors.isMemberName(name, true)) {
                throw new IOException("invalid hook point method name '" + name + "' in '" + raw + "'");
            }
            requireMethodDescriptor(desc, "hook point descriptor", raw);
            return new HookPoint(kind, owner, name, desc, index);
        }
        int hash = rest.indexOf('#');
        if (hash <= 0) {
            throw new IOException("hook point '" + raw + "' must use <owner>#<name>:<desc>");
        }
        String owner = rest.substring(0, hash);
        String member = rest.substring(hash + 1);
        int fieldColon = member.indexOf(':');
        if (fieldColon <= 0 || fieldColon == member.length() - 1) {
            throw new IOException("hook point '" + raw + "' must use <owner>#<name>:<desc>");
        }
        String name = member.substring(0, fieldColon);
        String desc = member.substring(fieldColon + 1);
        requireInternalName(owner, "hook point owner", raw);
        if (!Descriptors.isFieldName(name)) {
            throw new IOException("invalid hook point field name '" + name + "' in '" + raw + "'");
        }
        requireFieldDescriptor(desc, "hook point field descriptor", raw);
        return new HookPoint(kind, owner, name, desc, index);
    }

    private static void requireInternalName(String value, String label, String context) throws IOException {
        if (!Descriptors.isInternalName(value)) {
            throw new IOException("invalid " + label + " '" + value + "' in '" + context + "'");
        }
    }

    private static void requireMethodDescriptor(String desc, String label, String context) throws IOException {
        try {
            Descriptors.validateMethodDescriptor(desc, label);
        } catch (IOException e) {
            throw new IOException(e.getMessage() + " in '" + context + "'", e);
        }
    }

    private static void requireFieldDescriptor(String desc, String label, String context) throws IOException {
        if (!Descriptors.isValidFieldDescriptor(desc)) {
            throw new IOException("invalid " + label + " '" + desc + "' in '" + context + "'");
        }
    }

    private static boolean hasWhitespace(String value) {
        for (int i = 0; i < value.length(); i++) {
            if (Character.isWhitespace(value.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    static ClassAddResult remapClassAdd(byte[] sourceBytes, String sourceLabel,
                                        ClassSymbols symbols, Mappings mappings) throws IOException {
        try {
            ClassReader reader = new ClassReader(sourceBytes);
            String originalName = reader.getClassName();
            String mappedName = symbols.mapClassReference(originalName);
            if (!Descriptors.isInternalName(mappedName)) {
                throw new IOException("Mapped class name '" + mappedName + "' is not a valid internal name");
            }
            ClassWriter writer = new ClassWriter(0);
            Remapper remapper = new Remapper(Opcodes.ASM9) {
                @Override
                public String map(String internalName) {
                    return symbols.mapClassReference(internalName);
                }

                @Override
                public String mapMethodName(String owner, String name, String descriptor) {
                    if (name.equals("<init>") || name.equals("<clinit>")
                            || symbols.isSailsOwned(owner) || mappings == null) {
                        return name;
                    }
                    String mapped = mappings.mapMethod(owner, name, descriptor);
                    return mapped == null ? name : mapped;
                }

                @Override
                public String mapFieldName(String owner, String name, String descriptor) {
                    if (symbols.isSailsOwned(owner) || mappings == null) {
                        return name;
                    }
                    String mapped = mappings.mapField(owner, name);
                    return mapped == null ? name : mapped;
                }

                @Override
                public String mapRecordComponentName(String owner, String name, String descriptor) {
                    return mapFieldName(owner, name, descriptor);
                }
            };
            reader.accept(new ClassRemapper(writer, remapper), 0);
            byte[] bytes = writer.toByteArray();
            String actualName = new ClassReader(bytes).getClassName();
            if (!actualName.equals(mappedName)) {
                throw new IOException("Remapped class name mismatch: expected " + mappedName
                        + ", got " + actualName);
            }
            return new ClassAddResult(actualName, bytes);
        } catch (IOException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IOException("Failed to remap class-add source " + sourceLabel + ": "
                    + e.getMessage(), e);
        }
    }

    static byte[] hookInject(byte[] classBytes, HookRequest request,
                             ClassSymbols.MethodSymbol target, ClassSymbols symbols,
                             ClassPool pool) throws IOException {
        try {
            ClassNode node = readClassNode(classBytes, target.owner);
            MethodNode method = findDeclaredMethod(node, target.name, target.desc);
            if (method == null) {
                throw new IOException("Hook target method not found: " + target.owner + "."
                        + target.name + target.desc);
            }
            if ((method.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0
                    || method.instructions == null || method.instructions.size() == 0) {
                throw new IOException("Hook target method has no Code attribute: " + target.owner
                        + "." + target.name + target.desc);
            }

            ClassSymbols.MethodSymbol hook = symbols.resolveMethod(request.hookOwner(),
                    request.hookName(), request.hookDesc(), false, true,
                    "hook-inject hook method");
            ClassPool.MethodInfo hookInfo = pool.findMethod(hook.owner, hook.name, hook.desc);
            if (hookInfo == null) {
                throw new IOException("Hook method does not exist: " + hook.owner + "."
                        + hook.name + hook.desc);
            }
            if (!hookInfo.isStatic()) {
                throw new IOException("Hook method must be static: " + hook.owner + "."
                        + hook.name + hook.desc);
            }
            if (!hook.desc.endsWith(")V")) {
                throw new IOException("Hook method must return void (descriptor must end with ')V'): "
                        + request.hookOwner() + "." + request.hookName() + request.hookDesc());
            }

            boolean targetIsStatic = (method.access & Opcodes.ACC_STATIC) != 0;
            List<String> context = new ArrayList<>();
            if (!targetIsStatic) {
                context.add("L" + node.name + ";");
            }
            context.addAll(Descriptors.argumentTypes(method.desc));

            HookPoint point = request.point();
            ClassSymbols.MethodSymbol pointMethod = null;
            ClassSymbols.FieldSymbol pointField = null;
            switch (point.kind()) {
                case ENTRY -> {
                    if (method.name.equals("<init>")) {
                        throw new IOException("hook-inject point 'entry' is forbidden on constructor "
                                + target.owner + "." + target.name + target.desc);
                    }
                }
                case BEFORE_RETURN -> {
                    String returnDesc = Descriptors.returnType(method.desc);
                    if (!returnDesc.equals("V")) {
                        context.add(returnDesc);
                    }
                }
                case BEFORE_INVOKE, AFTER_INVOKE -> {
                    pointMethod = symbols.resolveMethodForMatch(point.owner(), point.name(),
                            point.desc(), "hook-inject point " + point.describe());
                    if (point.kind() == PointKind.AFTER_INVOKE) {
                        String returnDesc = Descriptors.returnType(pointMethod.desc);
                        if (!returnDesc.equals("V")) {
                            context.add(returnDesc);
                        }
                    }
                }
                case AFTER_GET, AFTER_PUT -> {
                    pointField = symbols.resolveFieldForMatch(point.owner(), point.name(),
                            point.desc(), "hook-inject point " + point.describe());
                    context.add(pointField.desc);
                }
            }

            String expectedHookDesc = "(" + String.join("", context) + ")V";
            if (!hook.desc.equals(expectedHookDesc)) {
                throw new IOException("Hook descriptor " + hook.desc
                        + " does not match automatic context descriptor " + expectedHookDesc
                        + " for point " + point.describe());
            }
            boolean hookOwnerIsInterface = pool.isInterface(hook.owner);
            MethodInsnNode hookCall = new MethodInsnNode(Opcodes.INVOKESTATIC,
                    hook.owner, hook.name, hook.desc, hookOwnerIsInterface);

            switch (point.kind()) {
                case ENTRY -> {
                    InsnList list = new InsnList();
                    appendMethodContext(list, method, targetIsStatic);
                    list.add(hookCall);
                    method.instructions.insert(list);
                }
                case BEFORE_RETURN -> {
                    List<AbstractInsnNode> returns = findReturnInstructions(method);
                    if (returns.isEmpty()) {
                        throw new IOException("hook-inject point 'before-return' matched no return "
                                + "instruction in " + target.owner + "." + target.name + target.desc);
                    }
                    String returnDesc = Descriptors.returnType(method.desc);
                    for (AbstractInsnNode ret : returns) {
                        InsnList list = new InsnList();
                        if (returnDesc.equals("V")) {
                            appendMethodContext(list, method, targetIsStatic);
                            list.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hook.owner,
                                    hook.name, hook.desc, hookOwnerIsInterface));
                        } else {
                            Type type = Type.getType(returnDesc);
                            int temp = allocateTemp(method, targetIsStatic, type.getSize());
                            list.add(new VarInsnNode(type.getOpcode(Opcodes.ISTORE), temp));
                            appendMethodContext(list, method, targetIsStatic);
                            list.add(new VarInsnNode(type.getOpcode(Opcodes.ILOAD), temp));
                            list.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hook.owner,
                                    hook.name, hook.desc, hookOwnerIsInterface));
                            list.add(new VarInsnNode(type.getOpcode(Opcodes.ILOAD), temp));
                        }
                        method.instructions.insertBefore(ret, list);
                    }
                }
                case BEFORE_INVOKE, AFTER_INVOKE -> {
                    List<MethodInsnNode> matches = findInvokeInstructions(method, pointMethod);
                    List<MethodInsnNode> selected = selectMatches(matches, point.index(),
                            "hook-inject point " + point.describe() + " in " + target.owner + "."
                                    + target.name + target.desc);
                    for (MethodInsnNode invoke : selected) {
                        if (point.kind() == PointKind.BEFORE_INVOKE) {
                            InsnList list = new InsnList();
                            appendMethodContext(list, method, targetIsStatic);
                            list.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hook.owner,
                                    hook.name, hook.desc, hookOwnerIsInterface));
                            method.instructions.insertBefore(invoke, list);
                        } else {
                            InsnList list = new InsnList();
                            String returnDesc = Descriptors.returnType(pointMethod.desc);
                            if (returnDesc.equals("V")) {
                                appendMethodContext(list, method, targetIsStatic);
                                list.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hook.owner,
                                        hook.name, hook.desc, hookOwnerIsInterface));
                            } else {
                                Type type = Type.getType(returnDesc);
                                int temp = allocateTemp(method, targetIsStatic, type.getSize());
                                list.add(new VarInsnNode(type.getOpcode(Opcodes.ISTORE), temp));
                                appendMethodContext(list, method, targetIsStatic);
                                list.add(new VarInsnNode(type.getOpcode(Opcodes.ILOAD), temp));
                                list.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hook.owner,
                                        hook.name, hook.desc, hookOwnerIsInterface));
                                list.add(new VarInsnNode(type.getOpcode(Opcodes.ILOAD), temp));
                            }
                            insertAfter(method.instructions, invoke, list);
                        }
                    }
                }
                case AFTER_GET -> {
                    List<FieldInsnNode> matches = findFieldInstructions(method, pointField, true);
                    List<FieldInsnNode> selected = selectMatches(matches, point.index(),
                            "hook-inject point " + point.describe() + " in " + target.owner + "."
                                    + target.name + target.desc);
                    for (FieldInsnNode fieldInsn : selected) {
                        Type type = Type.getType(pointField.desc);
                        int temp = allocateTemp(method, targetIsStatic, type.getSize());
                        InsnList list = new InsnList();
                        list.add(new VarInsnNode(type.getOpcode(Opcodes.ISTORE), temp));
                        appendMethodContext(list, method, targetIsStatic);
                        list.add(new VarInsnNode(type.getOpcode(Opcodes.ILOAD), temp));
                        list.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hook.owner,
                                hook.name, hook.desc, hookOwnerIsInterface));
                        list.add(new VarInsnNode(type.getOpcode(Opcodes.ILOAD), temp));
                        insertAfter(method.instructions, fieldInsn, list);
                    }
                }
                case AFTER_PUT -> {
                    List<FieldInsnNode> matches = findFieldInstructions(method, pointField, false);
                    List<FieldInsnNode> selected = selectMatches(matches, point.index(),
                            "hook-inject point " + point.describe() + " in " + target.owner + "."
                                    + target.name + target.desc);
                    for (FieldInsnNode fieldInsn : selected) {
                        Type type = Type.getType(pointField.desc);
                        int temp = allocateTemp(method, targetIsStatic, type.getSize());
                        InsnList pre = new InsnList();
                        pre.add(new InsnNode(type.getSize() == 2 ? Opcodes.DUP2 : Opcodes.DUP));
                        pre.add(new VarInsnNode(type.getOpcode(Opcodes.ISTORE), temp));
                        method.instructions.insertBefore(fieldInsn, pre);
                        // G itH ub@ Starsails Clover
                        InsnList post = new InsnList();
                        appendMethodContext(post, method, targetIsStatic);
                        post.add(new VarInsnNode(type.getOpcode(Opcodes.ILOAD), temp));
                        post.add(new MethodInsnNode(Opcodes.INVOKESTATIC, hook.owner,
                                hook.name, hook.desc, hookOwnerIsInterface));
                        insertAfter(method.instructions, fieldInsn, post);
                    }
                }
                default -> throw new IOException("Unsupported hook point " + point.kind());
            }
            return writeClassNode(node, target.owner);
        } catch (IOException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IOException("hook-inject failed for " + target.owner + "." + target.name
                    + target.desc + ": " + e.getMessage(), e);
        }
    }

    static byte[] callRedirect(byte[] classBytes, RedirectRequest request,
                               ClassSymbols.MethodSymbol target,
                               ClassSymbols.MethodSymbol oldSymbol,
                               ClassSymbols.MethodSymbol newSymbol,
                               ClassPool pool) throws IOException {
        try {
            if (!oldSymbol.desc.equals(newSymbol.desc)
                    && !newSymbol.desc.equals(forwardingDescriptor(oldSymbol.owner, oldSymbol.desc))) {
                throw new IOException("call-redirect descriptor must be identical to old descriptor "
                        + oldSymbol.desc + " or the static-forwarding descriptor "
                        + forwardingDescriptor(oldSymbol.owner, oldSymbol.desc) + " for "
                        + oldSymbol.owner + "." + oldSymbol.name + "; got " + newSymbol.desc);
            }
            ClassNode node = readClassNode(classBytes, target.owner);
            MethodNode method = findDeclaredMethod(node, target.name, target.desc);
            if (method == null) {
                throw new IOException("call-redirect target method not found: " + target.owner
                        + "." + target.name + target.desc);
            }
            if ((method.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0
                    || method.instructions == null || method.instructions.size() == 0) {
                throw new IOException("call-redirect target method has no Code attribute: "
                        + target.owner + "." + target.name + target.desc);
            }
            List<MethodInsnNode> matches = findInvokeInstructions(method, oldSymbol);
            List<MethodInsnNode> selected = selectMatches(matches, request.index(),
                    "call-redirect " + oldSymbol.owner + "." + oldSymbol.name + oldSymbol.desc
                            + " in " + target.owner + "." + target.name + target.desc);
            ClassPool.MethodInfo newInfo = pool.findMethod(newSymbol.owner, newSymbol.name,
                    newSymbol.desc);
            if (newInfo == null) {
                throw new IOException("call-redirect replacement target does not exist: "
                        + newSymbol.owner + "." + newSymbol.name + newSymbol.desc);
            }
            boolean newOwnerIsInterface = pool.isInterface(newSymbol.owner);
            String forwardingDesc = forwardingDescriptor(oldSymbol.owner, oldSymbol.desc);
            boolean sameDescriptor = newSymbol.desc.equals(oldSymbol.desc);
            boolean staticForwarding = !sameDescriptor && newSymbol.desc.equals(forwardingDesc);
            for (MethodInsnNode invoke : selected) {
                int opcode = invoke.getOpcode();
                if (sameDescriptor) {
                    if (opcode == Opcodes.INVOKESTATIC) {
                        if (!newInfo.isStatic()) {
                            throw new IOException("call-redirect replacement target must be static for "
                                    + "invokestatic: " + newSymbol.owner + "." + newSymbol.name
                                    + newSymbol.desc);
                        }
                    } else {
                        if (newInfo.isStatic()) {
                            throw new IOException("call-redirect replacement target must be non-static for "
                                    + "an instance invoke instruction: " + newSymbol.owner + "."
                                    + newSymbol.name + newSymbol.desc);
                        }
                    }
                    if (opcode == Opcodes.INVOKEINTERFACE) {
                        if (!newOwnerIsInterface) {
                            throw new IOException("call-redirect invokeinterface target owner must be an "
                                    + "interface: " + newSymbol.owner);
                        }
                    } else if (opcode == Opcodes.INVOKEVIRTUAL && newOwnerIsInterface) {
                        throw new IOException("call-redirect invokevirtual target owner cannot be an "
                                + "interface: " + newSymbol.owner);
                    }
                    if (newSymbol.name.equals("<init>") && opcode != Opcodes.INVOKESPECIAL) {
                        throw new IOException("call-redirect constructor target requires invokespecial");
                    }
                    if (newSymbol.name.equals("<clinit>")) {
                        throw new IOException("call-redirect cannot target <clinit>");
                    }
                    invoke.owner = newSymbol.owner;
                    invoke.name = newSymbol.name;
                    invoke.desc = oldSymbol.desc;
                    invoke.itf = newOwnerIsInterface && opcode != Opcodes.INVOKEVIRTUAL;
                } else if (staticForwarding) {
                    if (opcode != Opcodes.INVOKEVIRTUAL && opcode != Opcodes.INVOKEINTERFACE) {
                        throw new IOException("call-redirect static forwarding is only allowed for "
                                + "invokevirtual or invokeinterface, not opcode " + opcode);
                    }
                    if (!newInfo.isStatic()) {
                        throw new IOException("call-redirect static forwarding target must be static: "
                                + newSymbol.owner + "." + newSymbol.name + newSymbol.desc);
                    }
                    if (newSymbol.name.equals("<clinit>")) {
                        throw new IOException("call-redirect cannot target <clinit>");
                    }
                    invoke.setOpcode(Opcodes.INVOKESTATIC);
                    invoke.owner = newSymbol.owner;
                    invoke.name = newSymbol.name;
                    invoke.desc = newSymbol.desc;
                    invoke.itf = newOwnerIsInterface;
                } else {
                    throw new IOException("call-redirect descriptor change is not a valid static "
                            + "forwarding descriptor: expected " + forwardingDesc + ", got "
                            + newSymbol.desc);
                }
            }
            return writeClassNode(node, target.owner);
        } catch (IOException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IOException("call-redirect failed for " + target.owner + "." + target.name
                    + target.desc + ": " + e.getMessage(), e);
        }
    }

    private static String forwardingDescriptor(String oldOwner, String oldDesc) {
        return "(" + Type.getObjectType(oldOwner).getDescriptor() + oldDesc.substring(1);
    }

    private static ClassNode readClassNode(byte[] bytes, String expectedName) throws IOException {
        try {
            ClassNode node = new ClassNode(Opcodes.ASM9);
            new ClassReader(bytes).accept(node, 0);
            if (!node.name.equals(expectedName)) {
                throw new IOException("Class entry name mismatch: expected " + expectedName
                        + ", got " + node.name);
            }
            return node;
        } catch (RuntimeException e) {
            throw new IOException("Failed to parse class " + expectedName + ": " + e.getMessage(), e);
        }
    }

    private static byte[] writeClassNode(ClassNode node, String label) throws IOException {
        try {
            ClassWriter writer = new ClassWriter(0);
            node.accept(writer);
            return writer.toByteArray();
        } catch (RuntimeException e) {
            throw new IOException("Failed to write transformed class " + label + ": "
                    + e.getMessage(), e);
        }
    }

    private static MethodNode findDeclaredMethod(ClassNode node, String name, String desc) {
        for (MethodNode method : node.methods) {
            if (method.name.equals(name) && method.desc.equals(desc)) {
                return method;
            }
        }
        return null;
    }

    private static List<AbstractInsnNode> findReturnInstructions(MethodNode method) {
        List<AbstractInsnNode> returns = new ArrayList<>();
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            int opcode = insn.getOpcode();
            if (opcode == Opcodes.IRETURN || opcode == Opcodes.LRETURN || opcode == Opcodes.FRETURN
                    || opcode == Opcodes.DRETURN || opcode == Opcodes.ARETURN || opcode == Opcodes.RETURN) {
                returns.add(insn);
            }
        }
        return returns;
    }

    private static List<MethodInsnNode> findInvokeInstructions(MethodNode method,
                                                               ClassSymbols.MethodSymbol symbol) {
        List<MethodInsnNode> matches = new ArrayList<>();
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (!(insn instanceof MethodInsnNode call)) {
                continue;
            }
            int opcode = call.getOpcode();
            if (opcode != Opcodes.INVOKEVIRTUAL && opcode != Opcodes.INVOKESPECIAL
                    && opcode != Opcodes.INVOKESTATIC && opcode != Opcodes.INVOKEINTERFACE) {
                continue;
            }
            if (call.owner.equals(symbol.owner) && call.name.equals(symbol.name)
                    && call.desc.equals(symbol.desc)) {
                matches.add(call);
            }
        }
        return matches;
    }

    private static List<FieldInsnNode> findFieldInstructions(MethodNode method,
                                                             ClassSymbols.FieldSymbol symbol,
                                                             boolean getters) {
        List<FieldInsnNode> matches = new ArrayList<>();
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (!(insn instanceof FieldInsnNode field)) {
                continue;
            }
            int opcode = field.getOpcode();
            boolean matchesKind = getters
                    ? (opcode == Opcodes.GETSTATIC || opcode == Opcodes.GETFIELD)
                    : (opcode == Opcodes.PUTSTATIC || opcode == Opcodes.PUTFIELD);
            if (matchesKind && field.owner.equals(symbol.owner) && field.name.equals(symbol.name)
                    && field.desc.equals(symbol.desc)) {
                matches.add(field);
            }
        }
        return matches;
    }

    private static <T extends AbstractInsnNode> List<T> selectMatches(List<T> matches, Integer index,
                                                                      String description) throws IOException {
        if (matches.isEmpty()) {
            throw new IOException(description + " matched no instruction");
        }
        if (index == null) {
            return matches;
        }
        if (index < 1 || index > matches.size()) {
            throw new IOException(description + " requested #" + index + " but matched "
                    + matches.size() + " instruction(s)");
        }
        List<T> selected = new ArrayList<>(1);
        selected.add(matches.get(index - 1));
        return selected;
    }

    private static void appendMethodContext(InsnList list, MethodNode method, boolean isStatic) {
        int slot = 0;
        if (!isStatic) {
            list.add(new VarInsnNode(Opcodes.ALOAD, 0));
            slot = 1;
        }
        for (Type type : Type.getArgumentTypes(method.desc)) {
            list.add(new VarInsnNode(type.getOpcode(Opcodes.ILOAD), slot));
            slot += type.getSize();
        }
    }

    private static int allocateTemp(MethodNode method, boolean isStatic, int size) {
        int params = isStatic ? 0 : 1;
        for (Type type : Type.getArgumentTypes(method.desc)) {
            params += type.getSize();
        }
        int base = Math.max(method.maxLocals, params);
        method.maxLocals = base + size;
        return base;
    }

    private static void insertAfter(InsnList instructions, AbstractInsnNode location, InsnList list) {
        AbstractInsnNode next = location.getNext();
        if (next == null) {
            instructions.add(list);
        } else {
            instructions.insertBefore(next, list);
        }
    }
}