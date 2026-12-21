package dev.sails.patcher;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Strict UTF-8 JSON parser, deterministic serializer and RFC 6902 subset
 * (add/remove/replace/test) used by the {@code json-patch} operation.
 */
final class JsonPatch {
    // Git Hub@ Starsails Clover
    private JsonPatch() {
    }

    enum Kind {
        ADD("add"), REMOVE("remove"), REPLACE("replace"), TEST("test");

        final String wireName;

        Kind(String wireName) {
            this.wireName = wireName;
        }

        static Kind fromWire(String value) {
            for (Kind kind : values()) {
                if (kind.wireName.equals(value)) {
                    return kind;
                }
            }
            return null;
        }
    }

    record Operation(Kind kind, String path, JsonValue value) {
    }

    interface JsonValue {
    }

    static final class JsonObject extends LinkedHashMap<String, JsonValue> implements JsonValue {
        // G itH ub@ StarsailsC lover
    }

    static final class JsonArray extends ArrayList<JsonValue> implements JsonValue {
    }

    record JsonString(String value) implements JsonValue {
    }

    record JsonNumber(String raw, BigDecimal value) implements JsonValue {
    }

    record JsonBoolean(boolean value) implements JsonValue {
    }

    enum JsonNull implements JsonValue {
        INSTANCE
    }

    static List<Operation> parseDocument(byte[] bytes, String label) throws IOException {
        JsonValue document = parseUtf8(bytes, label);
        if (!(document instanceof JsonArray array)) {
            throw new IOException(label + ": JSON Patch document must be a JSON array");
        }
        List<Operation> operations = new ArrayList<>();
        int index = 0;
        for (JsonValue element : array) {
            String where = label + " operation #" + (index + 1);
            if (!(element instanceof JsonObject object)) {
                throw new IOException(where + ": operation must be a JSON object");
            }
            JsonValue opValue = object.get("op");
            if (!(opValue instanceof JsonString opString)) {
                throw new IOException(where + ": missing or non-string 'op' member");
            }
            Kind kind = Kind.fromWire(opString.value());
            if (kind == null) {
                throw new IOException(where + ": unsupported operation '" + opString.value()
                        + "' (only add/remove/replace/test are supported)");
            }
            JsonValue pathValue = object.get("path");
            if (!(pathValue instanceof JsonString pathString)) {
                throw new IOException(where + ": missing or non-string 'path' member");
            }
            try {
                parsePointer(pathString.value());
            } catch (IOException e) {
                throw new IOException(where + ": " + e.getMessage(), e);
            }
            JsonValue value = null;
            if (kind != Kind.REMOVE) {
                if (!object.containsKey("value")) {
                    throw new IOException(where + ": missing required 'value' member");
                }
                value = object.get("value");
            }
            operations.add(new Operation(kind, pathString.value(), value));
            index++;
        }
        return List.copyOf(operations);
    }

    static byte[] apply(byte[] existing, List<Operation> operations, String jarPath) throws IOException {
        JsonValue root = parseUtf8(existing, jarPath);
        for (Operation operation : operations) {
            root = applyOperation(root, operation, jarPath);
        }
        if (root == null) {
            throw new IOException(jarPath + ": JSON Patch removed the document root");
        }
        String serialized = serialize(root) + "\n";
        return serialized.getBytes(StandardCharsets.UTF_8);
    }

    private static JsonValue applyOperation(JsonValue root, Operation operation, String jarPath)
            throws IOException {
        List<String> tokens;
        try {
            tokens = parsePointer(operation.path());
        } catch (IOException e) {
            throw new IOException(jarPath + ": " + e.getMessage(), e);
        }
        try {
            return switch (operation.kind()) {
                case TEST -> {
                    JsonValue actual = resolve(root, tokens);
                    if (!jsonEquals(actual, operation.value())) {
                        throw new IOException("test operation failed at JSON pointer '"
                                + operation.path() + "'");
                    }
                    yield root;
                }
                case ADD -> add(root, tokens, operation.value());
                case REMOVE -> remove(root, tokens);
                case REPLACE -> replace(root, tokens, operation.value());
            };
        } catch (IOException e) {
            throw new IOException(jarPath + ": " + e.getMessage(), e);
        }
    }

    private static JsonValue resolve(JsonValue root, List<String> tokens) throws IOException {
        JsonValue current = root;
        for (String token : tokens) {
            if (current instanceof JsonObject object) {
                if (!object.containsKey(token)) {
                    throw new IOException("JSON pointer target does not exist: '" + token + "'");
                }
                current = object.get(token);
            } else if (current instanceof JsonArray array) {
                int index = parseArrayIndex(token, array.size(), false);
                current = array.get(index);
            } else {
                throw new IOException("JSON pointer traverses a non-container value");
            }
        }
        return current;
    }

    private static JsonValue parentOf(JsonValue root, List<String> tokens) throws IOException {
        JsonValue current = root;
        for (int i = 0; i < tokens.size() - 1; i++) {
            String token = tokens.get(i);
            if (current instanceof JsonObject object) {
                if (!object.containsKey(token)) {
                    throw new IOException("JSON pointer parent does not exist: '" + token + "'");
                }
                current = object.get(token);
            } else if (current instanceof JsonArray array) {
                int index = parseArrayIndex(token, array.size(), false);
                current = array.get(index);
            } else {
                throw new IOException("JSON pointer parent is not a container");
            }
        }
        return current;
    }

    private static JsonValue add(JsonValue root, List<String> tokens, JsonValue value)
            throws IOException {
        if (tokens.isEmpty()) {
            return value;
        }
        JsonValue parent = parentOf(root, tokens);
        String token = tokens.get(tokens.size() - 1);
        if (parent instanceof JsonObject object) {
            object.put(token, value);
            return root;
        }
        if (parent instanceof JsonArray array) {
            if (token.equals("-")) {
                array.add(value);
                return root;
            }
            int index = parseArrayIndex(token, array.size(), true);
            array.add(index, value);
            return root;
        }
        throw new IOException("JSON pointer add target parent is not a container");
    }

    private static JsonValue remove(JsonValue root, List<String> tokens) throws IOException {
        if (tokens.isEmpty()) {
            throw new IOException("cannot remove the JSON document root");
        }
        JsonValue parent = parentOf(root, tokens);
        String token = tokens.get(tokens.size() - 1);
        if (parent instanceof JsonObject object) {
            if (!object.containsKey(token)) {
                throw new IOException("remove target does not exist: '" + token + "'");
            }
            object.remove(token);
            return root;
        }
        if (parent instanceof JsonArray array) {
            int index = parseArrayIndex(token, array.size(), false);
            array.remove(index);
            return root;
        }
        throw new IOException("JSON pointer remove target parent is not a container");
    }

    private static JsonValue replace(JsonValue root, List<String> tokens, JsonValue value)
            throws IOException {
        if (tokens.isEmpty()) {
            return value;
        }
        JsonValue parent = parentOf(root, tokens);
        String token = tokens.get(tokens.size() - 1);
        if (parent instanceof JsonObject object) {
            if (!object.containsKey(token)) {
                throw new IOException("replace target does not exist: '" + token + "'");
            }
            object.put(token, value);
            return root;
        }
        if (parent instanceof JsonArray array) {
            int index = parseArrayIndex(token, array.size(), false);
            array.set(index, value);
            return root;
        }
        throw new IOException("JSON pointer replace target parent is not a container");
    }

    private static List<String> parsePointer(String pointer) throws IOException {
        List<String> tokens = new ArrayList<>();
        if (pointer.isEmpty()) {
            return tokens;
        }
        if (pointer.charAt(0) != '/') {
            throw new IOException("invalid JSON pointer '" + pointer + "' (must be empty or start with '/')");
        }
        int start = 1;
        while (true) {
            int slash = pointer.indexOf('/', start);
            String raw = slash < 0 ? pointer.substring(start) : pointer.substring(start, slash);
            tokens.add(unescapePointerToken(raw, pointer));
            if (slash < 0) {
                break;
            }
            start = slash + 1;
        }
        return tokens;
    }

    private static String unescapePointerToken(String raw, String pointer) throws IOException {
        if (raw.indexOf('~') < 0) {
            return raw;
        }
        StringBuilder out = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c != '~') {
                out.append(c);
                continue;
            }
            if (i + 1 >= raw.length()) {
                throw new IOException("invalid JSON pointer '" + pointer + "' (trailing '~')");
            }
            char next = raw.charAt(++i);
            if (next == '0') {
                out.append('~');
            } else if (next == '1') {
                out.append('/');
            } else {
                throw new IOException("invalid JSON pointer '" + pointer + "' (bad escape '~" + next + "')");
            }
        }
        return out.toString();
    }

    private static int parseArrayIndex(String token, int size, boolean allowAppendEnd)
            throws IOException {
        if (!token.matches("0|[1-9][0-9]*")) {
            throw new IOException("invalid JSON array index '" + token + "'");
        }
        int index;
        try {
            index = Integer.parseInt(token);
        } catch (NumberFormatException e) {
            throw new IOException("JSON array index out of range: '" + token + "'", e);
        }
        if (allowAppendEnd) {
            if (index > size) {
                throw new IOException("JSON array index " + index + " exceeds size " + size);
            }
        } else if (index >= size) {
            throw new IOException("JSON array index " + index + " is out of range for size " + size);
        }
        return index;
    }

    private static boolean jsonEquals(JsonValue left, JsonValue right) {
        if (left == right) {
            return true;
        }
        if (left == null || right == null) {
            return false;
        }
        if (left instanceof JsonObject l && right instanceof JsonObject r) {
            if (l.size() != r.size()) {
                return false;
            }
            for (Map.Entry<String, JsonValue> entry : l.entrySet()) {
                if (!r.containsKey(entry.getKey())
                        || !jsonEquals(entry.getValue(), r.get(entry.getKey()))) {
                    return false;
                }
            }
            return true;
        }
        if (left instanceof JsonArray l && right instanceof JsonArray r) {
            if (l.size() != r.size()) {
                return false;
            }
            for (int i = 0; i < l.size(); i++) {
                if (!jsonEquals(l.get(i), r.get(i))) {
                    return false;
                }
            }
            return true;
        }
        if (left instanceof JsonString l && right instanceof JsonString r) {
            return l.value().equals(r.value());
        }
        if (left instanceof JsonNumber l && right instanceof JsonNumber r) {
            return l.value().compareTo(r.value()) == 0;
        }
        if (left instanceof JsonBoolean l && right instanceof JsonBoolean r) {
            return l.value() == r.value();
        }
        return left instanceof JsonNull && right instanceof JsonNull;
    }

    private static JsonValue parseUtf8(byte[] bytes, String label) throws IOException {
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException e) {
            throw new IOException("Invalid UTF-8 JSON in " + label, e);
        }
        return new Parser(text, label).parse();
    }

    private static final class Parser {
        private static final int MAX_DEPTH = 512;

        private final String text;
        private final String label;
        private int pos;

        Parser(String text, String label) {
            this.text = text;
            this.label = label;
        }

        JsonValue parse() throws IOException {
            skipWhitespace();
            JsonValue value = parseValue(0);
            skipWhitespace();
            if (pos != text.length()) {
                throw error("unexpected trailing JSON content");
            }
            return value;
        }

        private JsonValue parseValue(int depth) throws IOException {
            if (depth > MAX_DEPTH) {
                throw error("JSON nesting too deep");
            }
            skipWhitespace();
            if (pos >= text.length()) {
                throw error("unexpected end of JSON input");
            }
            char c = text.charAt(pos);
            return switch (c) {
                case '{' -> parseObject(depth + 1);
                case '[' -> parseArray(depth + 1);
                case '"' -> new JsonString(parseString());
                case 't' -> parseLiteral("true", new JsonBoolean(true));
                case 'f' -> parseLiteral("false", new JsonBoolean(false));
                case 'n' -> parseLiteral("null", JsonNull.INSTANCE);
                default -> {
                    if (c == '-' || (c >= '0' && c <= '9')) {
                        yield parseNumber();
                    }
                    throw error("unexpected character '" + c + "'");
                }
            };
        }

        private JsonValue parseLiteral(String literal, JsonValue value) throws IOException {
            if (!text.startsWith(literal, pos)) {
                throw error("invalid JSON literal");
            }
            pos += literal.length();
            return value;
        }

        private JsonValue parseObject(int depth) throws IOException {
            pos++;
            JsonObject object = new JsonObject();
            skipWhitespace();
            if (pos < text.length() && text.charAt(pos) == '}') {
                pos++;
                return object;
            }
            while (true) {
                skipWhitespace();
                if (pos >= text.length() || text.charAt(pos) != '"') {
                    throw error("expected string object key");
                }
                String key = parseString();
                skipWhitespace();
                if (pos >= text.length() || text.charAt(pos) != ':') {
                    throw error("expected ':' after object key");
                }
                pos++;
                JsonValue value = parseValue(depth);
                if (object.containsKey(key)) {
                    throw error("duplicate JSON object key '" + key + "'");
                }
                object.put(key, value);
                skipWhitespace();
                if (pos >= text.length()) {
                    throw error("unterminated JSON object");
                }
                char c = text.charAt(pos++);
                if (c == '}') {
                    return object;
                }
                if (c != ',') {
                    throw error("expected ',' or '}' in object");
                }
            }
        }

        private JsonValue parseArray(int depth) throws IOException {
            pos++;
            JsonArray array = new JsonArray();
            skipWhitespace();
            if (pos < text.length() && text.charAt(pos) == ']') {
                pos++;
                return array;
            }
            while (true) {
                array.add(parseValue(depth));
                skipWhitespace();
                if (pos >= text.length()) {
                    throw error("unterminated JSON array");
                }
                char c = text.charAt(pos++);
                if (c == ']') {
                    return array;
                }
                if (c != ',') {
                    throw error("expected ',' or ']' in array");
                }
            }
        }

        private String parseString() throws IOException {
            pos++;
            StringBuilder out = new StringBuilder();
            while (pos < text.length()) {
                char c = text.charAt(pos++);
                if (c == '"') {
                    return out.toString();
                }
                if (c == '\\') {
                    if (pos >= text.length()) {
                        throw error("unterminated escape sequence");
                    }
                    char esc = text.charAt(pos++);
                    switch (esc) {
                        case '"' -> out.append('"');
                        case '\\' -> out.append('\\');
                        case '/' -> out.append('/');
                        case 'b' -> out.append('\b');
                        case 'f' -> out.append('\f');
                        case 'n' -> out.append('\n');
                        case 'r' -> out.append('\r');
                        case 't' -> out.append('\t');
                        case 'u' -> {
                            if (pos + 4 > text.length()) {
                                throw error("incomplete \\uXXXX escape");
                            }
                            int code = 0;
                            for (int i = 0; i < 4; i++) {
                                int digit = Character.digit(text.charAt(pos++), 16);
                                if (digit < 0) {
                                    throw error("invalid \\uXXXX escape");
                                }
                                code = (code << 4) | digit;
                            }
                            out.append((char) code);
                        }
                        default -> throw error("invalid escape '\\" + esc + "'");
                    }
                } else if (c < 0x20) {
                    throw error("unescaped control character in string");
                } else {
                    out.append(c);
                }
            }
            throw error("unterminated JSON string");
        }

        private JsonValue parseNumber() throws IOException {
            int start = pos;
            if (text.charAt(pos) == '-') {
                pos++;
                if (pos >= text.length()) {
                    throw error("incomplete number");
                }
            }
            char first = text.charAt(pos);
            if (first == '0') {
                pos++;
            } else if (first >= '1' && first <= '9') {
                pos++;
                while (pos < text.length() && isDigit(text.charAt(pos))) {
                    pos++;
                }
            } else {
                throw error("invalid number");
            }
            if (pos < text.length() && text.charAt(pos) == '.') {
                pos++;
                if (pos >= text.length() || !isDigit(text.charAt(pos))) {
                    throw error("number fraction requires digits");
                }
                while (pos < text.length() && isDigit(text.charAt(pos))) {
                    pos++;
                }
            }
            if (pos < text.length() && (text.charAt(pos) == 'e' || text.charAt(pos) == 'E')) {
                pos++;
                if (pos < text.length() && (text.charAt(pos) == '+' || text.charAt(pos) == '-')) {
                    pos++;
                }
                if (pos >= text.length() || !isDigit(text.charAt(pos))) {
                    throw error("number exponent requires digits");
                }
                while (pos < text.length() && isDigit(text.charAt(pos))) {
                    pos++;
                }
            }
            String raw = text.substring(start, pos);
            try {
                return new JsonNumber(raw, new BigDecimal(raw));
            } catch (NumberFormatException | ArithmeticException e) {
                throw error("invalid JSON number '" + raw + "'");
            }
        }

        private static boolean isDigit(char c) {
            return c >= '0' && c <= '9';
        }

        private void skipWhitespace() {
            while (pos < text.length()) {
                char c = text.charAt(pos);
                if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                    pos++;
                } else {
                    break;
                }
            }
        }

        private IOException error(String message) {
            return new IOException(label + " (offset " + pos + "): " + message);
        }
    }

    static String serialize(JsonValue value) {
        StringBuilder out = new StringBuilder();
        writeValue(value, out, 0);
        return out.toString();
    }

    private static void writeValue(JsonValue value, StringBuilder out, int indent) {
        if (value instanceof JsonObject object) {
            if (object.isEmpty()) {
                out.append("{}");
                return;
            }
            out.append("{\n");
            int i = 0;
            int size = object.size();
            for (Map.Entry<String, JsonValue> entry : object.entrySet()) {
                out.append("  ".repeat(indent + 1));
                writeString(entry.getKey(), out);
                out.append(": ");
                writeValue(entry.getValue(), out, indent + 1);
                if (++i < size) {
                    out.append(',');
                }
                out.append('\n');
            }
            out.append("  ".repeat(indent)).append('}');
            return;
        }
        if (value instanceof JsonArray array) {
            if (array.isEmpty()) {
                out.append("[]");
                return;
            }
            out.append("[\n");
            for (int i = 0; i < array.size(); i++) {
                out.append("  ".repeat(indent + 1));
                writeValue(array.get(i), out, indent + 1);
                if (i + 1 < array.size()) {
                    out.append(',');
                }
                out.append('\n');
            }
            out.append("  ".repeat(indent)).append(']');
            return;
        }
        if (value instanceof JsonString string) {
            writeString(string.value(), out);
            return;
        }
        if (value instanceof JsonNumber number) {
            out.append(number.raw());
            return;
        }
        if (value instanceof JsonBoolean bool) {
            out.append(bool.value() ? "true" : "false");
            return;
        }
        if (value instanceof JsonNull) {
            out.append("null");
            return;
        }
        throw new IllegalArgumentException("Unknown JSON value type");
    }

    private static void writeString(String value, StringBuilder out) {
        out.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20 || Character.isSurrogate(c)) {
                        if (Character.isHighSurrogate(c) && i + 1 < value.length()
                                && Character.isLowSurrogate(value.charAt(i + 1))) {
                            out.append(c).append(value.charAt(++i));
                        } else {
                            out.append("\\u").append(hex4(c));
                        }
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        out.append('"');
    }

    private static String hex4(char c) {
        char[] digits = "0123456789abcdef".toCharArray();
        return new String(new char[]{
                digits[(c >>> 12) & 0xF],
                digits[(c >>> 8) & 0xF],
                digits[(c >>> 4) & 0xF],
                digits[c & 0xF]
        });
    }
}