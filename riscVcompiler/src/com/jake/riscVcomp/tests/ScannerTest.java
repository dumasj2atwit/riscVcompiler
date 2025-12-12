
package com.jake.riscVcomp.tests;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import com.jake.riscVcomp.Scanner;
import com.jake.riscVcomp.Token;
import com.jake.riscVcomp.TokenType;
/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-10-17 Initial implementation
 *
 */
public class ScannerTest
    {

    private static List<Token> scan(String src) {
    return new Scanner(src).scanTokens();
  }

  @Test
  void scansPunctuationAndNewlines() {
    var toks = scan("SW a0, 12(a1)\n");
    assertTrue(toks.stream().anyMatch(t -> t.type == TokenType.COMMA));
    assertTrue(toks.stream().anyMatch(t -> t.type == TokenType.LPAREN));
    assertTrue(toks.stream().anyMatch(t -> t.type == TokenType.RPAREN));
    assertTrue(toks.stream().anyMatch(t -> t.type == TokenType.NEWLINE));
  }

  @Test
  void scansDecAndHexInts() {
    var toks = scan("ADDI a0, a0, 5\nADDI a0, a0, 0x10\n");
    assertTrue(toks.stream().anyMatch(t -> t.type == TokenType.INT && (int)t.literal == 5));
    assertTrue(toks.stream().anyMatch(t -> t.type == TokenType.INT && (int)t.literal == 0x10));
  }

  @Test
  void scansNegativeIntsOrMinusPlusInt() {
    var toks = scan("ADDI a0, a1, -4\n");
    boolean okSingle = toks.stream().anyMatch(t -> t.type == TokenType.INT && (int)t.literal == -4);
    assertTrue(okSingle || toks.stream().anyMatch(t -> "-".equals(t.lexeme)));
  }

  @Test
  void scansStringsWithEscapes() {
    var toks = scan(".asciz \"Hello\\n\"\n");
    assertTrue(toks.stream().anyMatch(t -> t.type == TokenType.STRING && "Hello\n".equals(t.literal)));
  }

  @Test
  void ignoresComments() {
    var toks = scan("ADDI a0, a0, 1  # incr\nADDI a0, a0, 2 // incr\n");
    assertFalse(toks.stream().anyMatch(t -> "incr".equals(t.lexeme)));
  }

  @Test
  void emitsEofAtEnd() {
    var toks = scan("ADDI a0, a0, 1\n");
    assertEquals(TokenType.EOF, toks.get(toks.size() - 1).type);
  }
    
    }
   // end class ScannerTest