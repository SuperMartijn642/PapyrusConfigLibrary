package com.supermartijn642.papyrus.core.format;

import com.supermartijn642.papyrus.api.element.ConfigArray;
import com.supermartijn642.papyrus.api.element.ConfigElement;
import com.supermartijn642.papyrus.api.element.ConfigTable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class TomlParser {

    private static final int MAX_DEPTH = 128;
    private static final Pattern DECIMAL_INTEGER = Pattern.compile("[+-]?(0|[1-9](_?[0-9])*)");
    private static final Pattern HEX_INTEGER = Pattern.compile("0x[0-9A-Fa-f](_?[0-9A-Fa-f])*");
    private static final Pattern OCTAL_INTEGER = Pattern.compile("0o[0-7](_?[0-7])*");
    private static final Pattern BINARY_INTEGER = Pattern.compile("0b[01](_?[01])*");
    private static final Pattern FLOAT = Pattern.compile("[+-]?(0|[1-9](_?[0-9])*)(\\.[0-9](_?[0-9])*([eE][+-]?[0-9](_?[0-9])*)?|[eE][+-]?[0-9](_?[0-9])*)");
    private static final Pattern SPECIAL_FLOAT = Pattern.compile("[+-]?(inf|nan)|[+-]?Infinity|NaN");
    private static final Pattern DATE = Pattern.compile("(\\d{4})-(\\d{2})-(\\d{2})");
    private static final Pattern DATE_TIME = Pattern.compile("(\\d{4})-(\\d{2})-(\\d{2})(?:[Tt ](\\d{2}):(\\d{2}):(\\d{2})(?:\\.\\d+)?(?:[Zz]|[+-]\\d{2}:\\d{2})?)?");
    private static final Pattern TIME = Pattern.compile("(\\d{2}):(\\d{2}):(\\d{2})(?:\\.\\d+)?");

    private enum Kind {
        IMPLICIT, DEFINED, DOTTED, INLINE
    }

    private final String text;
    private final boolean lenientEscapes;
    private final ConfigTable root = ConfigTable.section();
    private final Map<ConfigTable,Kind> kinds = new IdentityHashMap<>();
    private final Set<ConfigArray> tableArrays = Collections.newSetFromMap(new IdentityHashMap<>());
    private final List<String> pendingComments = new ArrayList<>();
    private ConfigTable current = this.root;
    private int pos;
    private boolean escapeProblem;

    TomlParser(String text, boolean lenientEscapes){
        this.text = text;
        this.lenientEscapes = lenientEscapes;
        this.kinds.put(this.root, Kind.DEFINED);
    }

    boolean hadEscapeProblem(){
        return this.escapeProblem;
    }

    ConfigTable parse() throws ConfigParseException{
        if(!this.text.isEmpty() && this.text.charAt(0) == 0xFEFF)
            this.pos = 1;
        while(true){
            this.skipSpaces();
            if(this.pos >= this.text.length())
                break;
            char c = this.text.charAt(this.pos);
            if(c == '\n' || c == '\r'){
                this.consumeNewline();
                this.pendingComments.clear();
            }else if(c == '#'){
                this.pendingComments.add(this.readComment());
                this.consumeNewline();
            }else{
                if(c == '[')
                    this.parseTableHeader();
                else
                    this.parseKeyValue(this.current, true, 0);
                this.pendingComments.clear();
                this.finishLine();
            }
        }
        return this.root;
    }

    private ConfigParseException error(int position, String message){
        int line = 1, column = 1;
        int end = Math.min(position, this.text.length());
        for(int i = 0; i < end; i++){
            if(this.text.charAt(i) == '\n'){
                line++;
                column = 1;
            }else
                column++;
        }
        return new ConfigParseException(message, line, column);
    }

    private String describe(char c){
        if(c == '\n' || c == '\r')
            return "the end of the line";
        return "'" + c + "'";
    }

    private boolean atEnd(){
        return this.pos >= this.text.length();
    }

    private char peek(){
        return this.text.charAt(this.pos);
    }

    private void skipSpaces(){
        while(this.pos < this.text.length() && (this.text.charAt(this.pos) == ' ' || this.text.charAt(this.pos) == '\t'))
            this.pos++;
    }

    private boolean consumeNewline() throws ConfigParseException{
        if(this.atEnd())
            return false;
        char c = this.peek();
        if(c == '\n'){
            this.pos++;
            return true;
        }
        if(c == '\r'){
            if(this.pos + 1 < this.text.length() && this.text.charAt(this.pos + 1) == '\n'){
                this.pos += 2;
                return true;
            }
            throw this.error(this.pos, "A carriage return must be followed by a line feed");
        }
        return false;
    }

    private String readComment() throws ConfigParseException{
        this.pos++;
        int start = this.pos;
        while(this.pos < this.text.length() && this.text.charAt(this.pos) != '\n' && this.text.charAt(this.pos) != '\r')
            this.pos++;
        if(this.pos < this.text.length() && this.text.charAt(this.pos) == '\r' && (this.pos + 1 >= this.text.length() || this.text.charAt(this.pos + 1) != '\n'))
            throw this.error(this.pos, "A carriage return must be followed by a line feed");
        String comment = this.text.substring(start, this.pos);
        if(comment.startsWith(" "))
            comment = comment.substring(1);
        return comment;
    }

    private void finishLine() throws ConfigParseException{
        this.skipSpaces();
        if(this.atEnd())
            return;
        if(this.peek() == '#')
            this.readComment();
        if(this.atEnd())
            return;
        if(!this.consumeNewline())
            throw this.error(this.pos, "Expected the end of the line, but found " + this.describe(this.peek()));
    }

    private void skipWhitespaceAndComments() throws ConfigParseException{
        while(!this.atEnd()){
            char c = this.peek();
            if(c == ' ' || c == '\t')
                this.pos++;
            else if(c == '\n' || c == '\r')
                this.consumeNewline();
            else if(c == '#')
                this.readComment();
            else
                break;
        }
    }

    private String joinPendingComments(){
        if(this.pendingComments.isEmpty())
            return null;
        return String.join("\n", this.pendingComments);
    }

    private void expect(char c) throws ConfigParseException{
        if(this.atEnd())
            throw this.error(this.pos, "Expected '" + c + "', but found the end of the file");
        if(this.peek() != c)
            throw this.error(this.pos, "Expected '" + c + "', but found " + this.describe(this.peek()));
        this.pos++;
    }

    private static boolean isBareKeyChar(char c){
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_' || c == '-';
    }

    private List<String> parseKey() throws ConfigParseException{
        List<String> parts = new ArrayList<>();
        while(true){
            this.skipSpaces();
            parts.add(this.parseKeyPart());
            this.skipSpaces();
            if(!this.atEnd() && this.peek() == '.')
                this.pos++;
            else
                return parts;
        }
    }

    private String parseKeyPart() throws ConfigParseException{
        if(this.atEnd())
            throw this.error(this.pos, "Expected a key, but found the end of the file");
        char c = this.peek();
        if(c == '"')
            return this.parseBasicString();
        if(c == '\'')
            return this.parseLiteralString();
        int start = this.pos;
        while(!this.atEnd() && isBareKeyChar(this.peek()))
            this.pos++;
        if(start == this.pos)
            throw this.error(this.pos, "Expected a key, but found " + this.describe(c));
        return this.text.substring(start, this.pos);
    }

    private static String keyPath(List<String> path, int count){
        return String.join(".", path.subList(0, count));
    }

    private void parseKeyValue(ConfigTable table, boolean topLevel, int depth) throws ConfigParseException{
        int start = this.pos;
        List<String> key = this.parseKey();
        this.skipSpaces();
        this.expect('=');
        this.skipSpaces();
        ConfigElement value = this.parseValue(depth + 1);

        ConfigTable parent = table;
        for(int i = 0; i < key.size() - 1; i++){
            ConfigElement existing = parent.get(key.get(i));
            if(existing == null){
                ConfigTable created = topLevel ? ConfigTable.section() : ConfigTable.inline();
                parent.put(key.get(i), created);
                this.kinds.put(created, Kind.DOTTED);
                parent = created;
            }else if(existing.isTable() && this.kinds.get(existing.asTable()) == Kind.DOTTED)
                parent = existing.asTable();
            else
                throw this.error(start, "Key '" + keyPath(key, i + 1) + "' conflicts with an earlier definition");
        }
        String last = key.get(key.size() - 1);
        if(parent.contains(last))
            throw this.error(start, "Duplicate key '" + String.join(".", key) + "'");
        parent.put(last, value);
        if(topLevel){
            String comment = this.joinPendingComments();
            if(comment != null)
                parent.setComment(last, comment);
        }
    }

    private void parseTableHeader() throws ConfigParseException{
        int start = this.pos;
        boolean array = this.text.startsWith("[[", this.pos);
        this.pos += array ? 2 : 1;
        List<String> path = this.parseKey();
        this.skipSpaces();
        this.expect(']');
        if(array)
            this.expect(']');

        ConfigTable table = this.root;
        for(int i = 0; i < path.size() - 1; i++){
            String part = path.get(i);
            ConfigElement existing = table.get(part);
            if(existing == null){
                ConfigTable created = ConfigTable.section();
                table.put(part, created);
                this.kinds.put(created, Kind.IMPLICIT);
                table = created;
            }else if(existing.isTable()){
                if(this.kinds.get(existing.asTable()) == Kind.INLINE)
                    throw this.error(start, "Table '" + keyPath(path, i + 1) + "' is an inline table and can't be extended");
                table = existing.asTable();
            }else if(existing.isArray() && this.tableArrays.contains(existing.asArray())){
                ConfigArray tables = existing.asArray();
                table = tables.get(tables.size() - 1).asTable();
            }else
                throw this.error(start, "Key '" + keyPath(path, i + 1) + "' isn't a table");
        }

        String last = path.get(path.size() - 1);
        ConfigElement existing = table.get(last);
        String comment = this.joinPendingComments();
        if(array){
            ConfigArray tables;
            if(existing == null){
                tables = new ConfigArray();
                table.put(last, tables);
                this.tableArrays.add(tables);
            }else if(existing.isArray() && this.tableArrays.contains(existing.asArray()))
                tables = existing.asArray();
            else
                throw this.error(start, "Key '" + String.join(".", path) + "' is already defined and isn't an array of tables");
            ConfigTable element = ConfigTable.inline();
            this.kinds.put(element, Kind.DEFINED);
            tables.add(element);
            this.current = element;
        }else{
            ConfigTable created;
            if(existing == null){
                created = ConfigTable.section();
                table.put(last, created);
            }else if(existing.isTable() && this.kinds.get(existing.asTable()) == Kind.IMPLICIT)
                created = existing.asTable();
            else
                throw this.error(start, "Table '" + String.join(".", path) + "' is already defined");
            this.kinds.put(created, Kind.DEFINED);
            this.current = created;
        }
        if(comment != null && table.getComment(last) == null)
            table.setComment(last, comment);
    }

    private ConfigElement parseValue(int depth) throws ConfigParseException{
        if(depth > MAX_DEPTH)
            throw this.error(this.pos, "Arrays and inline tables are nested too deeply");
        if(this.atEnd())
            throw this.error(this.pos, "Expected a value, but found the end of the file");
        char c = this.peek();
        if(c == '"'){
            if(this.text.startsWith("\"\"\"", this.pos))
                return ConfigElement.of(this.parseMultilineBasicString());
            return ConfigElement.of(this.parseBasicString());
        }
        if(c == '\''){
            if(this.text.startsWith("'''", this.pos))
                return ConfigElement.of(this.parseMultilineLiteralString());
            return ConfigElement.of(this.parseLiteralString());
        }
        if(c == '[')
            return this.parseArray(depth);
        if(c == '{')
            return this.parseInlineTable(depth);
        return this.parseScalar();
    }

    private ConfigArray parseArray(int depth) throws ConfigParseException{
        int start = this.pos;
        this.pos++;
        ConfigArray array = new ConfigArray();
        while(true){
            this.skipWhitespaceAndComments();
            if(this.atEnd())
                throw this.error(start, "Array is never closed");
            if(this.peek() == ']'){
                this.pos++;
                return array;
            }
            array.add(this.parseValue(depth + 1));
            this.skipWhitespaceAndComments();
            if(this.atEnd())
                throw this.error(start, "Array is never closed");
            if(this.peek() == ',')
                this.pos++;
            else if(this.peek() == ']'){
                this.pos++;
                return array;
            }else
                throw this.error(this.pos, "Expected ',' or ']' in the array, but found " + this.describe(this.peek()));
        }
    }

    private ConfigTable parseInlineTable(int depth) throws ConfigParseException{
        int start = this.pos;
        this.pos++;
        ConfigTable table = ConfigTable.inline();
        this.kinds.put(table, Kind.INLINE);
        this.skipWhitespaceAndComments();
        if(!this.atEnd() && this.peek() == '}'){
            this.pos++;
            return table;
        }
        while(true){
            this.skipWhitespaceAndComments();
            if(this.atEnd())
                throw this.error(start, "Inline table is never closed");
            this.parseKeyValue(table, false, depth);
            this.skipWhitespaceAndComments();
            if(this.atEnd())
                throw this.error(start, "Inline table is never closed");
            if(this.peek() == ','){
                this.pos++;
                this.skipWhitespaceAndComments();
                if(!this.atEnd() && this.peek() == '}'){
                    this.pos++;
                    return table;
                }
            }else if(this.peek() == '}'){
                this.pos++;
                return table;
            }else
                throw this.error(this.pos, "Expected ',' or '}' in the inline table, but found " + this.describe(this.peek()));
        }
    }

    // Strings

    private static String describeControl(char c){
        String hex = Integer.toHexString(c).toUpperCase();
        return "U+" + "0000".substring(Math.min(hex.length(), 4)) + hex;
    }

    private static boolean isInvalidStringChar(char c){
        return (c < 0x20 && c != '\t') || c == 0x7F;
    }

    private String parseBasicString() throws ConfigParseException{
        int start = this.pos;
        this.pos++;
        StringBuilder builder = new StringBuilder();
        while(true){
            if(this.atEnd() || this.peek() == '\n' || this.peek() == '\r')
                throw this.error(start, "String is never closed");
            char c = this.peek();
            if(c == '"'){
                this.pos++;
                return builder.toString();
            }
            if(c == '\\')
                this.parseEscape(builder);
            else if(isInvalidStringChar(c))
                throw this.error(this.pos, "Control character " + describeControl(c) + " must be escaped in a string");
            else{
                builder.append(c);
                this.pos++;
            }
        }
    }

    private String parseLiteralString() throws ConfigParseException{
        int start = this.pos;
        this.pos++;
        StringBuilder builder = new StringBuilder();
        while(true){
            if(this.atEnd() || this.peek() == '\n' || this.peek() == '\r')
                throw this.error(start, "String is never closed");
            char c = this.peek();
            if(c == '\''){
                this.pos++;
                return builder.toString();
            }
            if(isInvalidStringChar(c))
                throw this.error(this.pos, "Control character " + describeControl(c) + " isn't allowed in a string");
            builder.append(c);
            this.pos++;
        }
    }

    private String parseMultilineBasicString() throws ConfigParseException{
        int start = this.pos;
        this.pos += 3;
        this.skipFirstNewline();
        StringBuilder builder = new StringBuilder();
        while(true){
            if(this.atEnd())
                throw this.error(start, "String is never closed");
            char c = this.peek();
            if(c == '"'){
                if(this.readClosingQuotes('"', builder))
                    return builder.toString();
            }else if(c == '\\'){
                if(!this.skipLineEndingBackslash())
                    this.parseEscape(builder);
            }else if(c == '\n' || c == '\r'){
                this.consumeNewline();
                builder.append('\n');
            }else if(isInvalidStringChar(c))
                throw this.error(this.pos, "Control character " + describeControl(c) + " must be escaped in a string");
            else{
                builder.append(c);
                this.pos++;
            }
        }
    }

    private String parseMultilineLiteralString() throws ConfigParseException{
        int start = this.pos;
        this.pos += 3;
        this.skipFirstNewline();
        StringBuilder builder = new StringBuilder();
        while(true){
            if(this.atEnd())
                throw this.error(start, "String is never closed");
            char c = this.peek();
            if(c == '\''){
                if(this.readClosingQuotes('\'', builder))
                    return builder.toString();
            }else if(c == '\n' || c == '\r'){
                this.consumeNewline();
                builder.append('\n');
            }else if(isInvalidStringChar(c))
                throw this.error(this.pos, "Control character " + describeControl(c) + " isn't allowed in a string");
            else{
                builder.append(c);
                this.pos++;
            }
        }
    }

    private void skipFirstNewline() throws ConfigParseException{
        if(!this.atEnd() && (this.peek() == '\n' || this.peek() == '\r'))
            this.consumeNewline();
    }

    // Returns whether the run of quotes closed the string
    private boolean readClosingQuotes(char quote, StringBuilder builder) throws ConfigParseException{
        int count = 0;
        while(this.pos + count < this.text.length() && this.text.charAt(this.pos + count) == quote)
            count++;
        if(count < 3){
            builder.append(String.valueOf(quote).repeat(count));
            this.pos += count;
            return false;
        }
        if(count > 5)
            throw this.error(this.pos, "Too many quotes in a row at the end of the string");
        builder.append(String.valueOf(quote).repeat(count - 3));
        this.pos += count;
        return true;
    }

    private boolean skipLineEndingBackslash(){
        int i = this.pos + 1;
        while(i < this.text.length() && (this.text.charAt(i) == ' ' || this.text.charAt(i) == '\t'))
            i++;
        if(i >= this.text.length() || (this.text.charAt(i) != '\n' && this.text.charAt(i) != '\r'))
            return false;
        while(i < this.text.length()){
            char c = this.text.charAt(i);
            if(c == ' ' || c == '\t' || c == '\n' || c == '\r')
                i++;
            else
                break;
        }
        this.pos = i;
        return true;
    }

    private void parseEscape(StringBuilder builder) throws ConfigParseException{
        int start = this.pos;
        this.pos++;
        if(this.atEnd())
            throw this.error(start, "String is never closed");
        char c = this.peek();
        int hexDigits = 0;
        switch(c){
            case 'b' -> builder.append('\b');
            case 't' -> builder.append('\t');
            case 'n' -> builder.append('\n');
            case 'f' -> builder.append('\f');
            case 'r' -> builder.append('\r');
            case 'e' -> builder.append('\u001B');
            case '"' -> builder.append('"');
            case '\\' -> builder.append('\\');
            case 'x' -> hexDigits = 2;
            case 'u' -> hexDigits = 4;
            case 'U' -> hexDigits = 8;
            default -> {
                if(this.lenientEscapes){
                    builder.append('\\');
                    return;
                }
                this.escapeProblem = true;
                throw this.error(start, "Invalid escape sequence '\\" + c + "'");
            }
        }
        this.pos++;
        if(hexDigits == 0)
            return;
        int digitsStart = this.pos;
        long codePoint = 0;
        for(int i = 0; i < hexDigits; i++){
            int digit = this.atEnd() ? -1 : Character.digit(this.peek(), 16);
            if(digit < 0){
                if(this.lenientEscapes){
                    this.pos = start + 1;
                    builder.append('\\');
                    return;
                }
                this.escapeProblem = true;
                throw this.error(start, "Escape sequence '\\" + c + "' needs " + hexDigits + " hexadecimal digits");
            }
            codePoint = codePoint * 16 + digit;
            this.pos++;
        }
        if(codePoint > 0x10FFFF || (codePoint >= 0xD800 && codePoint <= 0xDFFF)){
            if(this.lenientEscapes){
                this.pos = digitsStart - 1;
                builder.append('\\');
                return;
            }
            this.escapeProblem = true;
            throw this.error(start, "Escape sequence '" + this.text.substring(start, this.pos) + "' isn't a valid unicode character");
        }
        builder.appendCodePoint((int)codePoint);
    }

    // Numbers, booleans and dates

    private static boolean isTokenEnd(char c){
        return c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == ',' || c == ']' || c == '}' || c == '#';
    }

    private String readToken(){
        int start = this.pos;
        while(!this.atEnd() && !isTokenEnd(this.peek()))
            this.pos++;
        return this.text.substring(start, this.pos);
    }

    private ConfigElement parseScalar() throws ConfigParseException{
        int start = this.pos;
        String token = this.readToken();
        if(token.isEmpty())
            throw this.error(start, "Expected a value, but found " + this.describe(this.peek()));

        if(token.equals("true"))
            return ConfigElement.of(true);
        if(token.equals("false"))
            return ConfigElement.of(false);

        if(token.length() >= 8 && token.charAt(4) == '-' && DATE.matcher(token).matches() && this.pos + 3 < this.text.length()
            && this.text.charAt(this.pos) == ' ' && Character.isDigit(this.text.charAt(this.pos + 1)) && Character.isDigit(this.text.charAt(this.pos + 2)) && this.text.charAt(this.pos + 3) == ':'){
            this.pos++;
            token = token + " " + this.readToken();
        }
        if(token.length() >= 8 && (token.charAt(4) == '-' || token.charAt(2) == ':')){
            Matcher dateTime = DATE_TIME.matcher(token);
            if(dateTime.matches()){
                if(!validDateTime(dateTime, 1))
                    throw this.error(start, "Invalid date or time '" + token + "'");
                return ConfigElement.of(token);
            }
            Matcher time = TIME.matcher(token);
            if(time.matches()){
                if(!validTime(time, 1))
                    throw this.error(start, "Invalid time '" + token + "'");
                return ConfigElement.of(token);
            }
        }

        if(DECIMAL_INTEGER.matcher(token).matches())
            return this.parseInteger(token.replace("_", ""), 10, start, token);
        if(HEX_INTEGER.matcher(token).matches())
            return this.parseInteger(token.substring(2).replace("_", ""), 16, start, token);
        if(OCTAL_INTEGER.matcher(token).matches())
            return this.parseInteger(token.substring(2).replace("_", ""), 8, start, token);
        if(BINARY_INTEGER.matcher(token).matches())
            return this.parseInteger(token.substring(2).replace("_", ""), 2, start, token);
        if(FLOAT.matcher(token).matches())
            return ConfigElement.of(Double.parseDouble(token.replace("_", "")));
        if(SPECIAL_FLOAT.matcher(token).matches()){
            if(token.endsWith("nan") || token.equals("NaN"))
                return ConfigElement.of(Double.NaN);
            return ConfigElement.of(token.startsWith("-") ? Double.NEGATIVE_INFINITY : Double.POSITIVE_INFINITY);
        }
        throw this.error(start, "Invalid value '" + token + "'");
    }

    private ConfigElement parseInteger(String digits, int radix, int start, String token) throws ConfigParseException{
        try{
            return ConfigElement.of(Long.parseLong(digits, radix));
        }catch(NumberFormatException e){
            throw this.error(start, "Integer '" + token + "' doesn't fit in 64 bits");
        }
    }

    private static boolean validDateTime(Matcher matcher, int group){
        int month = Integer.parseInt(matcher.group(group + 1));
        int day = Integer.parseInt(matcher.group(group + 2));
        if(month < 1 || month > 12 || day < 1 || day > 31)
            return false;
        return matcher.group(group + 3) == null || validTime(matcher, group + 3);
    }

    private static boolean validTime(Matcher matcher, int group){
        int hour = Integer.parseInt(matcher.group(group));
        int minute = Integer.parseInt(matcher.group(group + 1));
        int second = Integer.parseInt(matcher.group(group + 2));
        return hour < 24 && minute < 60 && second <= 60;
    }
}
