
package com.jake.riscVcomp;

import java.util.ArrayList;
import java.util.List;

import com.jake.riscVcomp.ast.Program;
import com.jake.riscVcomp.ast.Line;
import com.jake.riscVcomp.ast.Operand;
/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-10-10 Initial implementation
 *
 */
public final class Parser {
private final List<Token> tokens;
private final Reporter rep;
private int current = 0;

// Preferred ctor (with Reporter)
public Parser(List<Token> tokens, Reporter rep) {
  this.tokens = tokens;
  this.rep = rep;
}

// Optional convenience ctor (no diagnostics)
public Parser(List<Token> tokens) {
  this(tokens, null);
}

// ENTRY POINT: parse a whole file into an AST Program
public Program parse() {
  List<Line> lines = new ArrayList<>();
  while (!isAtEnd()) {
    if (match(TokenType.NEWLINE)) continue;    // skip blank lines
    Line ln = line();                          // parse one line
    if (ln != null) lines.add(ln);             // only add if successfully parsed
  }
  return new Program(lines);
}

// Parse a single "line" (label | directive | instruction)
private Line line() {
  try {
    // label: IDENT ':'
    if (peekType() == TokenType.IDENT && peekNextType() == TokenType.COLON) {
      Token name = advance();
      consume(TokenType.COLON, "Expect ':' after label name.");
      consumeLineEnd();
      return new Line.Label(name);
    }

    // directive: '.' IDENT args? (end of line)
    if (match(TokenType.DOT)) {
      Token dotName = consume(TokenType.IDENT, "Expect directive name after '.'.");
      var args = parseDirectiveArgs();
      consumeLineEnd();
      return new Line.Directive(dotName, args);
    }

    // instruction: IDENT operandList?
    Token mnemonic = consume(TokenType.IDENT, "Expect instruction mnemonic.");
    List<Operand> ops = operandList(); // can be empty
    consumeLineEnd();
    return new Line.Instruction(mnemonic, ops);

  } catch (ParseError pe) {
    // Report already emitted in error(...); resync and drop this line
    synchronizeToLineEnd();
    return null;
  }
}

// ---- operands & directives ----

private List<Operand> operandList() {
  List<Operand> ops = new ArrayList<>();
  if (check(TokenType.NEWLINE) || check(TokenType.EOF)) return ops;
  ops.add(operand());
  while (match(TokenType.COMMA)) ops.add(operand());
  return ops;
}

private Operand operand() {
  // mem form: INT '(' IDENT ')'  e.g., 12(x1)
  if (check(TokenType.INT) && peekNextType() == TokenType.LPAREN) {
    Token offTok = advance();
    consume(TokenType.LPAREN, "Expect '(' after offset.");
    Token baseTok = consume(TokenType.IDENT, "Expect base register inside '()'.");
    consume(TokenType.RPAREN, "Expect ')' after base register.");
    int offVal = (Integer) offTok.literal;
    int baseIdx = RegisterTable.toIndex(baseTok.lexeme);
    return new Operand.Mem(new Operand.Imm(offTok, offVal), new Operand.Reg(baseTok, baseIdx));
  }

  // register first (so a0 isn't treated as a label)
  if (check(TokenType.IDENT) && RegisterTable.isRegister(peek().lexeme)) {
    Token r = advance();
    int idx = RegisterTable.toIndex(r.lexeme);
    return new Operand.Reg(r, idx);
  }

  // negative immediate: '-' INT
  if (checkLexeme("-")) {
    advance(); // '-'
    Token n = consume(TokenType.INT, "Expect integer after '-'.");
    return new Operand.Imm(n, -((Integer) n.literal));
  }

  // positive immediate
  if (match(TokenType.INT)) {
    Token n = previous();
    return new Operand.Imm(n, (Integer) n.literal);
  }

  // label reference: IDENT (not a register)
  if (match(TokenType.IDENT)) {
    Token name = previous();
    return new Operand.LabelRef(name);
  }

  throw error(peek(), "Unexpected operand.");
}

private List<com.jake.riscVcomp.ast.DirectiveArg> parseDirectiveArgs() {
  var args = new ArrayList<com.jake.riscVcomp.ast.DirectiveArg>();
  while (!check(TokenType.NEWLINE) && !check(TokenType.EOF)) {
    if (match(TokenType.INT)) {
      Token n = previous();
      args.add(new com.jake.riscVcomp.ast.DirectiveArg.IntArg(new Operand.Imm(n, (Integer) n.literal)));
    } else if (match(TokenType.STRING)) {
      Token s = previous();
      args.add(new com.jake.riscVcomp.ast.DirectiveArg.StrArg(s, (String) s.literal));
    } else if (match(TokenType.IDENT)) {
      Token id = previous();
      args.add(new com.jake.riscVcomp.ast.DirectiveArg.SymArg(id));
    } else if (match(TokenType.COMMA) || match(TokenType.LPAREN) || match(TokenType.RPAREN)) {
      // skip separators/parens if they appear
    } else {
      break;
    }
  }
  return args;
}

// ---- tiny helpers ----

private boolean match(TokenType type) {
  if (check(type)) { advance(); return true; }
  return false;
}

private boolean check(TokenType type) {
  if (isAtEnd()) return type == TokenType.EOF;
  return peekType() == type;
}

private Token consume(TokenType type, String message) {
  if (check(type)) return advance();
  throw error(peek(), message);
}

private void consumeLineEnd() {
  if (match(TokenType.NEWLINE)) return;
  if (peekType() == TokenType.EOF) return;
}

private Token advance() {
  if (!isAtEnd()) current++;
  return previous();
}

private boolean isAtEnd() { return peekType() == TokenType.EOF; }

private boolean checkLexeme(String s) { return !isAtEnd() && peek().lexeme.equals(s); }

private Token peek() { return tokens.get(current); }
private Token previous() { return tokens.get(current - 1); }
private TokenType peekType() { return peek().type; }

private TokenType peekNextType() {
  int i = Math.min(current + 1, tokens.size() - 1);
  return tokens.get(i).type;
}

private ParseError error(Token where, String message) {
  if (rep != null) rep.error("par-error", message, where);
  return new ParseError(where, message);
}

private void synchronizeToLineEnd() {
  while (!isAtEnd() && peekType()!=TokenType.NEWLINE && peekType()!=TokenType.EOF) advance();
  if (peekType()==TokenType.NEWLINE) advance();
}

public static final class ParseError extends RuntimeException {
  public final Token where;
  public ParseError(Token where, String msg) { super(msg); this.where = where; }
}
}
   // end class Parser