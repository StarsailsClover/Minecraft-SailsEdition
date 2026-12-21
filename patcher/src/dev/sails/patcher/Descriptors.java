package dev.sails.patcher;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Strict validation helpers for JVM internal names and descriptors used by
 * Patch Spec v3 class-layer operations.
 */
final class Descriptors {
    // Git Hub@ Star sailsClover
    private Descriptors() {
    }

    static boolean isInternalName(String value) {
        if (value == null || value.isEmpty() || value.length() > 65535) {
            return false;
        }
        if (value.indexOf('.') >= 0 || value.indexOf(';') >= 0 || value.indexOf('[') >= 0
                || value.indexOf('(') >= 0 || value.indexOf(')') >= 0 || value.indexOf(':') >= 0
                || value.indexOf('#') >= 0 || value.indexOf('\\') >= 0 || value.indexOf('<') >= 0
                || value.indexOf('>') >= 0) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (Character.isWhitespace(c) || Character.isISOControl(c)) {
                return false;
            }
        }
        String[] segments = value.split("/", -1);
        for (String segment : segments) {
            if (segment.isEmpty() || segment.equals(".") || segment.equals("..")) {
                return false;
            }
        }
        return true;
    }

    static boolean isMemberName(String value, boolean allowSpecial) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        if (value.equals("<init>") || value.equals("<clinit>")) {
            return allowSpecial;
        }
        if (value.indexOf('<') >= 0 || value.indexOf('>') >= 0) {
            return false;
        }
        return isSimpleName(value);
    }

    private static boolean isSimpleName(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (Character.isWhitespace(c) || Character.isISOControl(c)) {
                return false;
            }
            if (c == '.' || c == ';' || c == '[' || c == '/' || c == '(' || c == ')'
                    || c == ':' || c == '#' || c == '\\' || c == '<' || c == '>' || c == ',') {
                return false;
            }
        }
        return true;
    }

    static boolean isFieldName(String value) {
        return value != null && !value.isEmpty() && isMemberName(value, false);
    }

    static List<String> argumentTypes(String methodDesc) {
        List<String> args = new ArrayList<>();
        int end = methodDesc.indexOf(')');
        int pos = 1;
        while (pos < end) {
            int next = parseFieldType(methodDesc, pos, false);
            args.add(methodDesc.substring(pos, next));
            pos = next;
        }
        return args;
    }

    static String returnType(String methodDesc) {
        int end = methodDesc.indexOf(')');
        return methodDesc.substring(end + 1);
    }

    static int slotSize(String fieldDesc) {
        return fieldDesc.equals("J") || fieldDesc.equals("D") ? 2 : 1;
    }

    static boolean isCategory2(String fieldDesc) {
        return slotSize(fieldDesc) == 2;
    }

    static boolean isValidFieldDescriptor(String desc) {
        if (desc == null || desc.isEmpty()) {
            return false;
        }
        try {
            return parseFieldType(desc, 0, false) == desc.length();
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    static void validateMethodDescriptor(String desc, String label) throws IOException {
        if (desc == null || desc.isEmpty() || desc.charAt(0) != '(') {
            throw new IOException(label + " is not a JVM method descriptor: '" + desc + "'");
        }
        try {
            int pos = 1;
            while (pos < desc.length() && desc.charAt(pos) != ')') {
                pos = parseFieldType(desc, pos, false);
            }
            if (pos >= desc.length() || desc.charAt(pos) != ')') {
                throw new IllegalArgumentException("missing ')'");
            }
            pos++;
            pos = parseFieldType(desc, pos, true);
            if (pos != desc.length()) {
                throw new IllegalArgumentException("trailing characters");
            }
        } catch (IllegalArgumentException e) {
            throw new IOException(label + " is not a valid JVM method descriptor: '" + desc
                    + "' (" + e.getMessage() + ")");
        }
    }

    static void validateFieldDescriptor(String desc, String label) throws IOException {
        if (!isValidFieldDescriptor(desc)) {
            throw new IOException(label + " is not a valid JVM field descriptor: '" + desc + "'");
        }
    }

    private static int parseFieldType(String desc, int pos, boolean allowVoid) {
        if (pos >= desc.length()) {
            throw new IllegalArgumentException("unexpected end");
        }
        int dimensions = 0;
        while (pos < desc.length() && desc.charAt(pos) == '[') {
            dimensions++;
            if (dimensions > 255) {
                throw new IllegalArgumentException("too many array dimensions");
            }
            pos++;
        }
        if (pos >= desc.length()) {
            throw new IllegalArgumentException("missing type");
        }
        char c = desc.charAt(pos);
        switch (c) {
            case 'B', 'C', 'D', 'F', 'I', 'J', 'S', 'Z' -> {
                return pos + 1;
            }
            case 'V' -> {
                if (!allowVoid || dimensions != 0) {
                    throw new IllegalArgumentException("void type not allowed here");
                }
                return pos + 1;
            }
            case 'L' -> {
                int semi = desc.indexOf(';', pos + 1);
                if (semi < 0) {
                    throw new IllegalArgumentException("unterminated object type");
                }
                String name = desc.substring(pos + 1, semi);
                String arrayPrefix = "[".repeat(dimensions);
                if (!isInternalName(name)) {
                    throw new IllegalArgumentException("invalid class name '" + name + "'");
                }
                if (!arrayPrefix.isEmpty() && name.isEmpty()) {
                    throw new IllegalArgumentException("empty class name");
                }
                return semi + 1;
            }
            default -> throw new IllegalArgumentException("unexpected type character '" + c + "'");
        }
    }
}