package dev.sails.patcher;

import java.io.IOException;
import java.util.function.UnaryOperator;

/**
 * Deterministic mapping-aware symbol resolution for class-layer operations.
 * Resolution follows Patch Spec v3: mapping hit first (mapped target must
 * exist), then exact direct symbol, otherwise fail closed.
 */
final class ClassSymbols {
    // G it Hub @ Starsails Clover
    private final Mappings mappings;
    private final ClassPool pool;

    ClassSymbols(Mappings mappings, ClassPool pool) {
        this.mappings = mappings;
        this.pool = pool;
    }

    boolean isSailsOwned(String internalName) {
        return internalName.startsWith("dev/sails/") || pool.isAddedClass(internalName);
    }

    ClassSymbol resolveClass(String officialName, boolean requireExisting, String diagnostic)
            throws IOException {
        String resolved;
        boolean mapped = false;
        if (mappings != null && !isSailsOwned(officialName) && mappings.hasClass(officialName)) {
            resolved = mappings.mapClass(officialName);
            mapped = true;
        } else {
            resolved = officialName;
        }
        if (!Descriptors.isInternalName(resolved)) {
            throw new IOException("Invalid class name '" + officialName + "' while resolving "
                    + diagnostic);
        }
        if (requireExisting && !pool.hasJarOrAddedClass(resolved)) {
            if (mapped) {
                throw new IOException("Mapped class '" + resolved + "' for official name '"
                        + officialName + "' does not exist in the input jar or earlier class-add entries ("
                        + diagnostic + ")");
            }
            throw unresolved("class " + officialName, diagnostic);
        }
        return new ClassSymbol(resolved);
    }

    String mapClassReference(String officialName) {
        if (isSailsOwned(officialName)) {
            return officialName;
        }
        if (mappings == null) {
            return officialName;
        }
        return mappings.mapClassOrSelf(officialName);
    }

    String mapDescriptor(String officialDescriptor) {
        UnaryOperator<String> mapper = this::mapClassReference;
        return Mappings.remapDescriptor(officialDescriptor, mapper);
    }

    MethodSymbol resolveMethod(String officialOwner, String officialName, String officialDesc,
                               boolean requireDeclared, boolean requireExisting, String diagnostic)
            throws IOException {
        ClassSymbol owner = resolveClass(officialOwner, requireExisting, diagnostic);
        String targetDesc = mapDescriptor(officialDesc);
        boolean special = officialName.equals("<init>") || officialName.equals("<clinit>");
        boolean ownerMapped = mappings != null && !isSailsOwned(officialOwner)
                && mappings.hasClass(officialOwner);

        if (ownerMapped) {
            String mappedName = special ? officialName
                    : mappings.mapMethod(officialOwner, officialName, officialDesc);
            String targetName = mappedName == null ? officialName : mappedName;
            MethodSymbol symbol = new MethodSymbol(owner.internalName, targetName, targetDesc);
            if (requireExisting) {
                ClassPool.MethodInfo info = findMethod(owner.internalName, targetName, targetDesc,
                        requireDeclared);
                if (info == null) {
                    if (mappedName != null) {
                        throw new IOException("Mapping for " + officialOwner + "." + officialName
                                + officialDesc + " points to missing method " + targetName
                                + targetDesc + " in " + owner.internalName + " (" + diagnostic + ")");
                    }
                    throw new IOException("Unresolved method " + officialOwner + "." + officialName
                            + officialDesc + " in mapped class " + owner.internalName
                            + " (no mapping for this member; " + diagnostic + ")");
                }
            }
            return symbol;
        }

        String targetName = special ? officialName
                : (mappings == null ? officialName
                : mappings.mapMethod(officialOwner, officialName, officialDesc));
        if (targetName == null) {
            targetName = officialName;
        }
        MethodSymbol symbol = new MethodSymbol(owner.internalName, targetName, targetDesc);
        if (requireExisting) {
            ClassPool.MethodInfo info = findMethod(owner.internalName, targetName, targetDesc,
                    requireDeclared);
            if (info != null) {
                return symbol;
            }
            if (!targetDesc.equals(officialDesc)) {
                ClassPool.MethodInfo exact = findMethod(owner.internalName, officialName,
                        officialDesc, requireDeclared);
                if (exact != null) {
                    return new MethodSymbol(owner.internalName, officialName, officialDesc);
                }
            }
            throw unresolved("method " + officialOwner + "." + officialName + officialDesc
                    + " (resolved to " + symbol.owner + "." + symbol.name + symbol.desc + ")",
                    diagnostic);
        }
        return symbol;
    }

    MethodSymbol resolveMethodForMatch(String officialOwner, String officialName,
                                       String officialDesc, String diagnostic) throws IOException {
        ClassSymbol owner = resolveClass(officialOwner, false, diagnostic);
        String targetName = officialName;
        if (!officialName.equals("<init>") && !officialName.equals("<clinit>")
                && mappings != null && !isSailsOwned(officialOwner)) {
            String mapped = mappings.mapMethod(officialOwner, officialName, officialDesc);
            if (mapped != null) {
                targetName = mapped;
            }
        }
        return new MethodSymbol(owner.internalName, targetName, mapDescriptor(officialDesc));
    }

    FieldSymbol resolveFieldForMatch(String officialOwner, String officialName, String officialDesc,
                                     String diagnostic) throws IOException {
        ClassSymbol owner = resolveClass(officialOwner, false, diagnostic);
        String targetName = officialName;
        if (mappings != null && !isSailsOwned(officialOwner)) {
            String mapped = mappings.mapField(officialOwner, officialName);
            if (mapped != null) {
                targetName = mapped;
            }
        }
        return new FieldSymbol(owner.internalName, targetName, mapDescriptor(officialDesc));
    }

    private ClassPool.MethodInfo findMethod(String owner, String name, String desc,
                                            boolean requireDeclared) throws IOException {
        return requireDeclared ? pool.findDeclaredMethod(owner, name, desc)
                : pool.findMethod(owner, name, desc);
    }

    private IOException unresolved(String symbol, String diagnostic) {
        String hint = mappings == null
                ? "; note: no --mappings file was supplied, so mappings may be required"
                : "";
        return new IOException("Unresolved " + symbol + " in the input jar or earlier class-add entries ("
                + diagnostic + ")" + hint);
    }

    record ClassSymbol(String internalName) {
    }

    static final class MethodSymbol {
        final String owner;
        final String name;
        final String desc;

        MethodSymbol(String owner, String name, String desc) {
            this.owner = owner;
            this.name = name;
            this.desc = desc;
        }

        String owner() {
            return owner;
        }

        String name() {
            return name;
        }

        String desc() {
            return desc;
        }
    }

    static final class FieldSymbol {
        final String owner;
        final String name;
        final String desc;

        FieldSymbol(String owner, String name, String desc) {
            this.owner = owner;
            this.name = name;
            this.desc = desc;
        }

        String owner() {
            return owner;
        }

        String name() {
            return name;
        }

        String desc() {
            return desc;
        }
    }
}