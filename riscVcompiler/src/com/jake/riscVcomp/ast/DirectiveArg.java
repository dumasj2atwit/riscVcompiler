
package com.jake.riscVcomp.ast;

import com.jake.riscVcomp.Token;
/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-10-10 Initial implementation
 *
 */
public abstract class DirectiveArg
    {
    public abstract <R> R accept(Visitor<R> visitor);

    public interface Visitor<R> {
      R visitIntArg(IntArg a);
      R visitStrArg(StrArg a);
      R visitSymArg(SymArg a);
    }

    // numeric: .word 123
    public static final class IntArg extends DirectiveArg {
      public final Operand.Imm value;
      public IntArg(Operand.Imm value) { this.value = value; }
      @Override public <R> R accept(Visitor<R> v) { return v.visitIntArg(this); }
    }

    // string: .asciz "Hello"
    public static final class StrArg extends DirectiveArg {
      public final Token tok; public final String value;
      public StrArg(Token tok, String value) { this.tok=tok; this.value=value; }
      @Override public <R> R accept(Visitor<R> v) { return v.visitStrArg(this); }
    }

    // symbol: .globl main
    public static final class SymArg extends DirectiveArg {
      public final Token name;
      public SymArg(Token name) { this.name=name; }
      @Override public <R> R accept(Visitor<R> v) { return v.visitSymArg(this); }
    }
    }
   // end class DirectiveArg