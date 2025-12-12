
package com.jake.riscVcomp.tests;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

import com.jake.riscVcomp.Parser;
import com.jake.riscVcomp.Scanner;
import com.jake.riscVcomp.RegisterTable;

import com.jake.riscVcomp.ast.Program;
import com.jake.riscVcomp.ast.Line;
import com.jake.riscVcomp.ast.Operand;
import com.jake.riscVcomp.ast.DirectiveArg;

/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-10-17 Initial implementation
 *
 */
public class ParserTest
    {

    private static Program parse(String src) {
    return new Parser(new Scanner(src).scanTokens()).parse();
  }

  @Test
  void parsesLabelDirectiveInstructionSequence() {
    String src = """
      .text
      main:
        ADDI a0, a0, 5
      """;
    Program p = parse(src);
    assertEquals(3, p.lines.size());

    assertInstanceOf(Line.Directive.class,   p.lines.get(0));
    assertInstanceOf(Line.Label.class,       p.lines.get(1));
    assertInstanceOf(Line.Instruction.class, p.lines.get(2));

    var ins = (Line.Instruction) p.lines.get(2);
    assertEquals("ADDI", ins.mnemonic.lexeme);
    assertEquals(3, ins.operands.size());
    assertInstanceOf(Operand.Reg.class, ins.operands.get(0));
    assertInstanceOf(Operand.Reg.class, ins.operands.get(1));
    assertInstanceOf(Operand.Imm.class, ins.operands.get(2));
    assertEquals(5, ((Operand.Imm) ins.operands.get(2)).value);
  }

  @Test
  void parsesMemOperandForm() {
    String src = "SW a0, 12(a1)\n";
    Program p = parse(src);
    var ins = (Line.Instruction)p.lines.get(0);
    assertEquals("SW", ins.mnemonic.lexeme);
    assertEquals(2, ins.operands.size());

    assertInstanceOf(Operand.Reg.class, ins.operands.get(0));
    assertInstanceOf(Operand.Mem.class, ins.operands.get(1));

    var mem = (Operand.Mem) ins.operands.get(1);
    assertEquals(12, mem.offset.value);
    assertEquals(RegisterTable.toIndex("a1"), mem.base.index);
  }

  @Test
  void labelRefOperandIsParsedWhenNotARegister() {
    String src = "BEQ a0, x0, loop\n";
    Program p = parse(src);
    var ins = (Line.Instruction)p.lines.get(0);
    assertEquals(3, ins.operands.size());
    assertInstanceOf(Operand.LabelRef.class, ins.operands.get(2));
    assertEquals("loop", ((Operand.LabelRef)ins.operands.get(2)).name.lexeme);
  }

  @Test
  void directiveArgsIntStrSym() {
    String src = """
      .data
      .globl main
      .asciz "Hello"
      .word  1, 2, 0x10
      """;
    Program p = parse(src);
    assertEquals(4, p.lines.size());

    var globl = (Line.Directive) p.lines.get(1);
    assertEquals("globl", globl.dotName.lexeme);

    var asciz = (Line.Directive) p.lines.get(2);
    assertEquals("asciz", asciz.dotName.lexeme);
    assertTrue(asciz.args.get(0) instanceof DirectiveArg.StrArg);

    var word = (Line.Directive) p.lines.get(3);
    assertEquals(3, word.args.size());
    var arg2 = (DirectiveArg.IntArg) word.args.get(2);
    assertEquals(0x10, arg2.value.value);
  }

  @Test
  void registerAliasesAreRecognized() {
    String src = "ADDI a0, x0, 1\n";
    Program p = parse(src);
    var ins = (Line.Instruction)p.lines.get(0);
    var rd  = (Operand.Reg) ins.operands.get(0);
    var rs1 = (Operand.Reg) ins.operands.get(1);
    assertEquals(10, rd.index); // a0 -> 10
    assertEquals(0,  rs1.index); // x0 -> 0
  }

  @Test
  void singleInstructionWithoutFinalNewlineIsOk() {
    String src = "ADDI a0, a1, 1";
    Program p = parse(src);
    assertEquals(1, p.lines.size());
  }

    }
   // end class ParserTest