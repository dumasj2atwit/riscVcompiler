
package com.jake.riscVcomp;


/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-10-10 Initial implementation
 *
 */
public class Token {
public final TokenType type;
public final String lexeme;
public final Object literal;     // Integer, String, or null
final int line, column;
Token(TokenType t, String lex, Object lit, int line, int col) {
  this.type=t; this.lexeme=lex; this.literal=lit; this.line=line; this.column=col;
}
public String toString(){ return type+" "+lexeme+" "+literal; }
}
   // end class Token