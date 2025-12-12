
package com.jake.riscVcomp.tests;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import com.jake.riscVcomp.Scanner;
import com.jake.riscVcomp.Parser;
import com.jake.riscVcomp.Resolver;

import com.jake.riscVcomp.ast.Program;
import com.jake.riscVcomp.ast.Line;

/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-10-23 Initial implementation
 *
 */
public class ResolverTest
    {

    private static Resolver.Layout layout(String src) {
    Program p = new Parser(new Scanner(src).scanTokens()).parse();
    return new Resolver().layout(p);
  }

  @Test
  void assignsInstructionAddressesAndEntry() {
    String src = """
      .text
      start:
        ADDI a0, x0, 1
        ADDI a1, a0, 2
      """;
    Program p = new Parser(new Scanner(src).scanTokens()).parse();
    Resolver.Layout L = new Resolver().layout(p);

    // pcText should be 8 (two RV32I instructions)
    assertEquals(8, L.pcText);

    // entry: first .text label (start) at 0
    assertEquals(0, L.entry);
    assertEquals(0, L.sym.get("start"));

    // instruction addresses set on AST nodes
    var ins0 = (Line.Instruction) p.lines.get(2);
    var ins1 = (Line.Instruction) p.lines.get(3);
    assertEquals(0, ins0.address);
    assertEquals(4, ins1.address);
  }

  @Test
  void picksStartLabelIfPresent() {
    String src = """
      .text
      foo:
        ADDI a0, x0, 0
      _start:
        ADDI a0, x0, 1
      """;
    Resolver.Layout L = layout(src);
    // `_start` should win as entry
    assertEquals(L.sym.get("_start").intValue(), L.entry);
  }

  @Test
  void laysOutDataWithWordByteAsciz() {
    String src = """
      .data
      data1:
        .word  1, 2
        .byte  7, 8, 9
        .asciz "Hi"
      .text
      _start:
        ADDI a0, x0, 1
      """;
    Program p = new Parser(new Scanner(src).scanTokens()).parse();
    Resolver.Layout L = new Resolver().layout(p);

    // .word (2 * 4) + .byte (3 * 1) + .asciz ("Hi" = 2 + 1 NUL) = 8 + 3 + 3 = 14
    assertEquals(14, L.pcData);

    // Symbols in data recorded at correct offsets
    assertEquals(0, L.sym.get("data1"));

    // Text still laid out (one instruction)
    assertEquals(4, L.pcText);
  }

  @Test
  void alignPadsSectionToPowerOfTwo() {
    String src = """
      .data
        .byte 1
        .byte 2
        .align 2   # align to 2^2 = 4 bytes
        .word  0xDEADBEEF
      .text
      _start:
        ADDI a0, x0, 0
      """;
    Resolver.Layout L = layout(src);
    // Data: two bytes -> 2; align(4) pads to 4; then .word adds 4 => total 8
    assertEquals(8, L.pcData);
  }

  @Test
  void symbolsRecordedInTextAndData() {
    String src = """
      .data
      arr:
        .word 1,2,3
      .text
      loop:
        ADDI a0, x0, 1
      """;
    Resolver.Layout L = layout(src);
    assertTrue(L.sym.containsKey("arr"));
    assertTrue(L.sym.containsKey("loop"));
    assertEquals(0, L.sym.get("arr"));
    assertEquals(0, L.sym.get("loop")); // first instruction at address 0 in .text
  }

  @Test
  void instructionOutsideTextIsError() {
    String src = """
      .data
        ADDI a0, x0, 1
      """;
    Program p = new Parser(new Scanner(src).scanTokens()).parse();
    Resolver r = new Resolver();
    assertThrows(IllegalStateException.class, () -> r.layout(p));
  }

    }
   // end class ResolverTest