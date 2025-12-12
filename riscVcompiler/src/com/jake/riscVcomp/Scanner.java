
package com.jake.riscVcomp;

import java.util.ArrayList ;
import java.util.List;


/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-10-10 Initial implementation
 *
 */
public final class Scanner {
private final String src;
private final List<Token> tokens = new ArrayList<>();
private int start = 0, current = 0, line = 1, col = 1;

public Scanner(String src) { this.src = src != null ? src : ""; }

public List<Token> scanTokens() {
  while (!isAtEnd()) {
    start = current;
    int before = current;
    scanToken();
    if (current == before) {
      // Safety valve: never spin forever
      char stuck = isAtEnd() ? '\0' : src.charAt(current);
      throw new RuntimeException("Scanner made no progress at line " + line + ", col " + col + " on char '" + printable(stuck) + "'");
    }
  }
  tokens.add(new Token(TokenType.EOF, "", null, line, col));
  return tokens;
}

private void scanToken() {
  char c = advance();

  // Whitespace (not newline)
  switch (c) {
    case ' ', '\t', '\f' -> { return; }

    case '\r' -> { // Handle CRLF as a single newline
      if (match('\n')) { addNewline(); } else { addNewline(); }
      return;
    }
    case '\n' -> { addNewline(); return; }

    // Comments: #... or //...
    case '#' -> { skipToEol(); return; }
    case '/' -> {
      if (match('/')) { skipToEol(); return; }
      // If you want to treat lone '/' as unknown, fall through to unknown-char handling below
    }

    // Punctuation
    case ',' -> { addToken(TokenType.COMMA); return; }
    case '(' -> { addToken(TokenType.LPAREN); return; }
    case ')' -> { addToken(TokenType.RPAREN); return; }
    case ':' -> { addToken(TokenType.COLON); return; }
    case '.' -> { addToken(TokenType.DOT); return; }

    // String
    case '"' -> { string(); return; }

    // Negative numbers or minus sign
    case '-' -> {
      if (isDigit(peek())) { number(/*negative=*/true); return; }
      // If you want a separate MINUS token, add it to TokenType; otherwise emit a bare "-" IDENT so parser can see it.
      tokens.add(new Token(TokenType.IDENT, "-", null, line, col - 1));
      return;
    }
  }

  // Numbers
  if (isDigit(c)) {
    // We already consumed first digit (c), back up one char so number() sees the whole token
    current--; col--;
    number(false);
    return;
  }

  // Identifiers (mnemonics, labels, registers)
  if (isAlpha(c) || c == '_') {
    // include first char
    while (isAlphaNumeric(peek()) || peek() == '_') advance();
    String lex = src.substring(start, current);
    tokens.add(new Token(TokenType.IDENT, lex, null, line, col - (current - start)));
    return;
  }

  // Unknown char: consume and move on (prevents infinite loop). You can also throw here.
  // System.err.println("Unknown character at " + line + ":" + (col-1) + " '" + printable(c) + "'");
}

// ----- helpers -----

private void addNewline() {
  tokens.add(new Token(TokenType.NEWLINE, "\\n", null, line, col));
  line++; col = 1;
}

private void skipToEol() {
  while (!isAtEnd()) {
    char ch = peek();
    if (ch == '\n') break;
    if (ch == '\r') break;
    advance();
  }
}

private void string() {
  StringBuilder sb = new StringBuilder();
  while (!isAtEnd()) {
    char ch = advance();
    if (ch == '"') {
      tokens.add(new Token(TokenType.STRING, sb.toString(), sb.toString(), line, col - (sb.length() + 1)));
      return;
    }
    if (ch == '\\') {
      if (isAtEnd()) break;
      char e = advance();
      switch (e) {
        case 'n' -> sb.append('\n');
        case 't' -> sb.append('\t');
        case 'r' -> sb.append('\r');
        case '"' -> sb.append('"');
        case '\\' -> sb.append('\\');
        default -> sb.append(e);
      }
    } else {
      // Handle newlines inside strings as error or allow? Here we allow but track line/col
      if (ch == '\r') { if (match('\n')) { line++; col = 1; } else { line++; col = 1; } sb.append('\n'); }
      else if (ch == '\n') { line++; col = 1; sb.append('\n'); }
      else sb.append(ch);
    }
  }
  // Unterminated string; emit what we have
  tokens.add(new Token(TokenType.STRING, sb.toString(), sb.toString(), line, col));
  // You might want to report an error via your Reporter instead.
}

private void number(boolean negative) {
  // Hex: 0x...
  if (peek() == '0' && (peekNext() == 'x' || peekNext() == 'X')) {
    advance(); advance(); // consume '0' and 'x'
    int startHex = current;
    while (isHexDigit(peek())) advance();
    String hexDigits = src.substring(startHex, current);
    int value = (hexDigits.isEmpty() ? 0 : (int)Long.parseLong(hexDigits, 16));
    if (negative) value = -value;
    String lex = (negative ? "-" : "") + "0x" + hexDigits;
    tokens.add(new Token(TokenType.INT, lex, value, line, col - lex.length()));
    return;
  }
  // Decimal: digits (we already ensured first is digit or '-' then digit)
  int startDec = current;
  while (isDigit(peek())) advance();
  String decDigits = src.substring(startDec, current);
  int value = decDigits.isEmpty() ? 0 : Integer.parseInt(decDigits);
  if (negative) value = -value;
  String lex = (negative ? "-" : "") + decDigits;
  tokens.add(new Token(TokenType.INT, lex, value, line, col - lex.length()));
}

private boolean isAtEnd() { return current >= src.length(); }

private char advance() {
  char c = src.charAt(current++);
  col++;
  return c;
}

private boolean match(char expected) {
  if (isAtEnd()) return false;
  if (src.charAt(current) != expected) return false;
  current++; col++;
  return true;
}

private char peek() { return isAtEnd() ? '\0' : src.charAt(current); }

private char peekNext() { return (current + 1 >= src.length()) ? '\0' : src.charAt(current + 1); }

private static boolean isDigit(char c) { return c >= '0' && c <= '9'; }
private static boolean isAlpha(char c) {
  return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
}
private static boolean isAlphaNumeric(char c) { return isAlpha(c) || isDigit(c); }
private static boolean isHexDigit(char c) {
  return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
}
private static String printable(char c) {
  if (c == '\n') return "\\n";
  if (c == '\r') return "\\r";
  if (c == '\t') return "\\t";
  return String.valueOf(c);
}

private void addToken(TokenType type) {
  String lex = src.substring(start, current);
  tokens.add(new Token(type, lex, null, line, col - (current - start)));
}
}
   // end class Scanner