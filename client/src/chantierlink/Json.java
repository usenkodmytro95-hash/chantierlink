package chantierlink;

import java.util.*;

/** Small JSON reader, so the applications need no third-party library. Returns Map, List, String, Double, Boolean or null. */
public final class Json {
    private final String text;
    private int pos;

    private Json(String text) { this.text = text; }

    public static Object parse(String text) {
        Json json = new Json(text);
        Object value = json.value();
        json.skip();
        if (json.pos != text.length()) throw new IllegalArgumentException("Invalid JSON");
        return value;
    }

    private void skip() {
        while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) pos++;
    }

    private char next() {
        skip();
        if (pos >= text.length()) throw new IllegalArgumentException("Incomplete JSON");
        return text.charAt(pos++);
    }

    private boolean take(char c) {
        skip();
        if (pos < text.length() && text.charAt(pos) == c) { pos++; return true; }
        return false;
    }

    private void expect(char c) {
        if (next() != c) throw new IllegalArgumentException("Invalid JSON near " + pos);
    }

    private Object value() {
        char c = next();
        if (c == '{') {
            Map<String, Object> map = new LinkedHashMap<>();
            if (take('}')) return map;
            do {
                expect('"');
                String key = string();
                expect(':');
                map.put(key, value());
            } while (take(','));
            expect('}');
            return map;
        }
        if (c == '[') {
            List<Object> list = new ArrayList<>();
            if (take(']')) return list;
            do list.add(value()); while (take(','));
            expect(']');
            return list;
        }
        if (c == '"') return string();
        int start = pos - 1;
        while (pos < text.length() && ",]} \n\r\t".indexOf(text.charAt(pos)) < 0) pos++;
        String word = text.substring(start, pos);
        return switch (word) {
            case "true" -> Boolean.TRUE;
            case "false" -> Boolean.FALSE;
            case "null" -> null;
            default -> Double.valueOf(word);
        };
    }

    private String string() {
        StringBuilder out = new StringBuilder();
        while (true) {
            char c = text.charAt(pos++);
            if (c == '"') return out.toString();
            if (c != '\\') { out.append(c); continue; }
            char escaped = text.charAt(pos++);
            switch (escaped) {
                case 'n' -> out.append('\n');
                case 't' -> out.append('\t');
                case 'r' -> out.append('\r');
                case 'b' -> out.append('\b');
                case 'f' -> out.append('\f');
                case 'u' -> {
                    out.append((char) Integer.parseInt(text.substring(pos, pos + 4), 16));
                    pos += 4;
                }
                default -> out.append(escaped);
            }
        }
    }
}
