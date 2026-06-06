package minidb.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class Tokenizer {
    private final String input;
    private int pos = 0;
    
    private static final Set<String> KEYWORDS = Set.of(
        "CREATE", "TABLE", "PRIMARY", "KEY", "INT", "VARCHAR", "BOOLEAN", 
        "INSERT", "INTO", "VALUES", "SELECT", "FROM", "WHERE", "DELETE",
        "BEGIN", "TRANSACTION", "COMMIT", "ROLLBACK",
        "UPDATE", "SET", "JOIN", "ON", "LIMIT", "OFFSET", "ORDER", "BY", "ASC", "DESC"
    );

    public Tokenizer(String input) {
        this.input = input;
    }

    public List<Token> tokenize() {
        List<Token> tokens = new ArrayList<>();
        while (pos < input.length()) {
            skipWhitespace();
            if (pos >= input.length()) break;

            char c = input.charAt(pos);
            if ("(),*;.+-/".indexOf(c) != -1) {
                tokens.add(new Token(TokenType.SYMBOL, String.valueOf(c)));
                pos++;
            } else if ("=<>!".indexOf(c) != -1) {
                if (pos + 1 < input.length() && input.charAt(pos + 1) == '=') {
                    tokens.add(new Token(TokenType.SYMBOL, "" + c + '='));
                    pos += 2;
                } else {
                    tokens.add(new Token(TokenType.SYMBOL, String.valueOf(c)));
                    pos++;
                }
            } else if (Character.isDigit(c) || (c == '-' && pos + 1 < input.length() && Character.isDigit(input.charAt(pos + 1)))) {
                tokens.add(new Token(TokenType.NUMBER, readNumber()));
            } else if (c == '"' || c == '\'') {
                tokens.add(new Token(TokenType.STRING, readString(c)));
            } else if (Character.isLetter(c) || c == '_') {
                String word = readWord();
                if (KEYWORDS.contains(word.toUpperCase())) {
                    tokens.add(new Token(TokenType.KEYWORD, word.toUpperCase()));
                } else if (word.equalsIgnoreCase("true") || word.equalsIgnoreCase("false")) {
                    tokens.add(new Token(TokenType.BOOLEAN, word.toLowerCase()));
                } else {
                    tokens.add(new Token(TokenType.IDENTIFIER, word));
                }
            } else {
                throw new RuntimeException("Syntax error: Unknown character '" + c + "' at position " + pos);
            }
        }
        tokens.add(new Token(TokenType.EOF, ""));
        return tokens;
    }

    private void skipWhitespace() {
        while (pos < input.length() && Character.isWhitespace(input.charAt(pos))) {
            pos++;
        }
    }

    private String readNumber() {
        int start = pos;
        if (input.charAt(pos) == '-') pos++;
        while (pos < input.length() && Character.isDigit(input.charAt(pos))) {
            pos++;
        }
        return input.substring(start, pos);
    }

    private String readString(char quote) {
        pos++; 
        int start = pos;
        while (pos < input.length() && input.charAt(pos) != quote) {
            pos++;
        }
        if (pos >= input.length()) throw new RuntimeException("Unterminated string");
        String val = input.substring(start, pos);
        pos++; 
        return val;
    }

    private String readWord() {
        int start = pos;
        while (pos < input.length() && (Character.isLetterOrDigit(input.charAt(pos)) || input.charAt(pos) == '_')) {
            pos++;
        }
        return input.substring(start, pos);
    }
}
