package dev.sails.patcher;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Strict parser for Mojang ProGuard mapping files and deterministic descriptor
 * remapping helpers. Members are keyed by their official owner, name and
 * descriptor so duplicate or malformed entries fail closed.
 */
final class Mappings {
    // G it H ub@ StarsailsClover
    private static final Pattern CLASS_LINE = Pattern.compile("^(\\S+)\\s+->\\s+(\\S+):$");
    private static final Pattern LINE_PREFIX = Pattern.compile("^\\d+:\\d+:");
    private static final Pattern METHOD_SUFFIX = Pattern.compile("^(:\\d+(?::\\d+)?)?$");

    private final Map<String, String> classes;
    private final Map<String, String> methods;
    private final Map<String, String> fields;

    private Mappings(Map<String, String> classes, Map<String, String> methods,
                     Map<String, String> fields) {
        this.classes = classes;
        this.methods = methods;
        this.fields = fields;
    }

    boolean isEmpty() {
        return classes.isEmpty() && methods.isEmpty() && fields.isEmpty();
    }

    boolean hasClass(String officialInternal) {
        return classes.containsKey(officialInternal);
    }

    String mapClass(String officialInternal) {
        return classes.get(officialInternal);
    }

    String mapMethod(String officialOwner, String officialName, String officialDesc) {
        if (officialName.equals("<init>") || officialName.equals("<clinit>")) {
            return null;
        }
        return methods.get(methodKey(officialOwner, officialName, officialDesc));
    }

    String mapField(String officialOwner, String officialName) {
        return fields.get(ownerNameKey(officialOwner, officialName));
    }

    String mapMethodDesc(String officialDesc) {
        return remapDescriptor(officialDesc, this::mapClassOrSelf);
    }

    String mapFieldDesc(String officialDesc) {
        return remapDescriptor(officialDesc, this::mapClassOrSelf);
    }

    String mapClassOrSelf(String officialInternal) {
        String mapped = classes.get(officialInternal);
        return mapped == null ? officialInternal : mapped;
    }

    private static String methodKey(String owner, String name, String desc) {
        return owner + '\0' + name + '\0' + desc;
    }

    private static String ownerNameKey(String owner, String name) {
        return owner + '\0' + name;
    }

    static Mappings parse(byte[] bytes, String label) throws IOException {
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException e) {
            throw new IOException("Mappings file is not valid UTF-8: " + label, e);
        }
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }

        Map<String, String> classes = new HashMap<>();
        Map<String, String> methods = new HashMap<>();
        Map<String, String> fields = new HashMap<>();
        Set<String> seenSpecial = new HashSet<>();
        String currentOwner = null;
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            int lineNo = i + 1;
            String line = lines[i];
            if (line.endsWith("\r")) {
                line = line.substring(0, line.length() - 1);
            }
            if (line.isBlank() || line.trim().startsWith("#")) {
                continue;
            }
            if (!Character.isWhitespace(line.charAt(0))) {
                Matcher m = CLASS_LINE.matcher(line);
                if (!m.matches()) {
                    throw mappingError(label, lineNo, "malformed class mapping line");
                }
                String official = dottedToInternal(m.group(1), label, lineNo, "class");
                String target = dottedToInternal(m.group(2), label, lineNo, "target class");
                if (classes.containsKey(official)) {
                    throw mappingError(label, lineNo,
                            "duplicate class mapping for " + m.group(1));
                }
                classes.put(official, target);
                currentOwner = official;
                continue;
            }
            if (currentOwner == null) {
                throw mappingError(label, lineNo, "member mapping before any class mapping");
            }
            parseMemberLine(line, label, lineNo, currentOwner, methods, fields, seenSpecial);
        }
        // Git Hub @StarsailsClover
        return new Mappings(classes, methods, fields);
    }

    private static void parseMemberLine(String line, String label, int lineNo, String owner,
                                        Map<String, String> methods, Map<String, String> fields,
                                        Set<String> seenSpecial) throws IOException {
        String body = line.trim();
        int arrow = body.indexOf(" -> ");
        if (arrow < 0 || body.indexOf(" -> ", arrow + 4) >= 0) {
            throw mappingError(label, lineNo, "member mapping must contain ' -> '");
        }
        String left = body.substring(0, arrow).trim();
        String targetName = body.substring(arrow + 4).trim();
        if (targetName.isEmpty() || !Descriptors.isMemberName(targetName, true)) {
            throw mappingError(label, lineNo, "invalid target member name '" + targetName + "'");
        }
        Matcher prefix = LINE_PREFIX.matcher(left);
        if (prefix.find()) {
            left = left.substring(prefix.end()).trim();
        }
        if (left.isEmpty()) {
            throw mappingError(label, lineNo, "missing member declaration");
        }

        int paren = left.indexOf('(');
        if (paren >= 0) {
            int close = left.indexOf(')', paren + 1);
            if (close < 0) {
                throw mappingError(label, lineNo, "unterminated method parameter list");
            }
            String suffix = left.substring(close + 1).trim();
            if (!METHOD_SUFFIX.matcher(suffix).matches()) {
                throw mappingError(label, lineNo, "malformed method line suffix '" + suffix + "'");
            }
            String before = left.substring(0, paren).trim();
            int split = before.lastIndexOf(' ');
            if (split <= 0 || split == before.length() - 1) {
                throw mappingError(label, lineNo, "method line needs return type and name");
            }
            String returnType = before.substring(0, split).trim();
            String methodName = before.substring(split + 1).trim();
            if (!Descriptors.isMemberName(methodName, true)) {
                throw mappingError(label, lineNo, "invalid method name '" + methodName + "'");
            }
            String paramsText = left.substring(paren + 1, close).trim();
            StringBuilder desc = new StringBuilder("(");
            if (!paramsText.isEmpty()) {
                for (String param : paramsText.split(",", -1)) {
                    String p = param.trim();
                    if (p.isEmpty()) {
                        throw mappingError(label, lineNo, "empty method parameter type");
                    }
                    desc.append(typeToDescriptor(p, label, lineNo));
                }
            }
            desc.append(')').append(typeToDescriptor(returnType, label, lineNo));
            String methodDesc = desc.toString();
            if (methodName.equals("<init>") || methodName.equals("<clinit>")) {
                String key = methodKey(owner, methodName, methodDesc);
                if (!seenSpecial.add(key)) {
                    throw mappingError(label, lineNo, "duplicate member mapping for " + owner
                            + '.' + methodName + methodDesc);
                }
                return;
            }
            String key = methodKey(owner, methodName, methodDesc);
            if (methods.containsKey(key) || !seenSpecial.add(key)) {
                throw mappingError(label, lineNo, "duplicate member mapping for " + owner
                        + '.' + methodName + methodDesc);
            }
            methods.put(key, targetName);
            return;
        }

        int split = left.lastIndexOf(' ');
        if (split <= 0 || split == left.length() - 1) {
            throw mappingError(label, lineNo, "field line needs type and name");
        }
        String fieldType = left.substring(0, split).trim();
        String fieldName = left.substring(split + 1).trim();
        if (!Descriptors.isFieldName(fieldName)) {
            throw mappingError(label, lineNo, "invalid field name '" + fieldName + "'");
        }
        typeToDescriptor(fieldType, label, lineNo);
        String key = ownerNameKey(owner, fieldName);
        if (fields.containsKey(key) || !seenSpecial.add(key)) {
            throw mappingError(label, lineNo, "duplicate member mapping for " + owner + '.'
                    + fieldName);
        }
        fields.put(key, targetName);
    }

    private static String dottedToInternal(String value, String label, int lineNo,
                                           String what) throws IOException {
        if (value.isEmpty() || value.indexOf('/') >= 0 || value.indexOf(';') >= 0
                || value.indexOf('[') >= 0) {
            throw mappingError(label, lineNo, "invalid " + what + " name '" + value + "'");
        }
        String internal = value.replace('.', '/');
        if (!Descriptors.isInternalName(internal)) {
            throw mappingError(label, lineNo, "invalid " + what + " name '" + value + "'");
        }
        return internal;
    }

    private static String typeToDescriptor(String type, String label, int lineNo) throws IOException {
        if (type == null) {
            throw mappingError(label, lineNo, "missing type");
        }
        String value = type.trim();
        if (value.isEmpty() || value.indexOf(' ') >= 0 || value.indexOf('\t') >= 0) {
            throw mappingError(label, lineNo, "malformed type '" + type + "'");
        }
        int dims = 0;
        while (value.endsWith("[]")) {
            dims++;
            value = value.substring(0, value.length() - 2).trim();
        }
        if (value.isEmpty()) {
            throw mappingError(label, lineNo, "malformed type '" + type + "'");
        }
        String base = switch (value) {
            case "void" -> "V";
            case "boolean" -> "Z";
            case "byte" -> "B";
            case "short" -> "S";
            case "char" -> "C";
            case "int" -> "I";
            case "long" -> "J";
            case "float" -> "F";
            case "double" -> "D";
            default -> null;
        };
        if (base == null) {
            String internal = dottedToInternal(value, label, lineNo, "type");
            base = "L" + internal + ";";
        } else if (base.equals("V") && dims > 0) {
            throw mappingError(label, lineNo, "void array type '" + type + "'");
        }
        return "[".repeat(dims) + base;
    }

    private static IOException mappingError(String label, int lineNo, String message) {
        return new IOException(label + ":" + lineNo + ": " + message);
    }

    static String remapDescriptor(String desc, UnaryOperator<String> classMapper) {
        StringBuilder out = new StringBuilder(desc.length() + 16);
        int i = 0;
        while (i < desc.length()) {
            char c = desc.charAt(i);
            if (c == '[') {
                out.append(c);
                i++;
                continue;
            }
            if (c == 'L') {
                int semi = desc.indexOf(';', i + 1);
                if (semi < 0) {
                    throw new IllegalArgumentException("unterminated descriptor class name");
                }
                String name = desc.substring(i + 1, semi);
                out.append('L').append(classMapper.apply(name)).append(';');
                i = semi + 1;
                continue;
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }
}