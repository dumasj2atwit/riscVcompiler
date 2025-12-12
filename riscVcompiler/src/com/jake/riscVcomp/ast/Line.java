
package com.jake.riscVcomp.ast;

import com.jake.riscVcomp.Token;
import java.util.List;
/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-10-10 Initial implementation
 *
 */
public abstract class Line
    {
    
    public abstract <R> R accept(Visitor<R> visitor);

    public interface Visitor<R> {
      R visitLabel(Label n);
      R visitDirective(Directive n);
      R visitInstruction(Instruction n);
    }

    // label: "main:"
    public static final class Label extends Line {
      public final Token name;
      public Label(Token name) { this.name = name; }
      @Override public <R> R accept(Visitor<R> v) { return v.visitLabel(this); }
    }

    // directive: ".text", ".data", ".word 123", ".asciz "hi""
    public static final class Directive extends Line {
      public final Token dotName;                         // token after '.'
      public final java.util.List<DirectiveArg> args;     // possibly empty
      public Directive(Token dotName, List<DirectiveArg> args) {
        this.dotName = dotName; this.args = args;
      }
      @Override public <R> R accept(Visitor<R> v) { return v.visitDirective(this); }
    }

    // instruction: "ADDI a0, a1, 5"
    public static final class Instruction extends Line {
      public final Token mnemonic;
      public java.util.List<Operand> operands;      // 0..3 typically
      // Optional: address assigned during resolve (byte PC in .text)
      public int address = -1;

      public Instruction(Token mnemonic, List<Operand> operands) {
        this.mnemonic = mnemonic; this.operands = operands;
      }
      @Override public <R> R accept(Visitor<R> v) { return v.visitInstruction(this); }
    }
    }
   // end class Line