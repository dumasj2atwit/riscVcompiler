
package com.jake.riscVcomp.ast;

import com.jake.riscVcomp.Token;

/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-10-10 Initial implementation
 *
 */
public abstract class Operand
    {
    public abstract <R> R accept(Visitor<R> visitor);

    public interface Visitor<R> {
      R visitReg(Reg n);
      R visitImm(Imm n);
      R visitLabelRef(LabelRef n);
      R visitMem(Mem n);
    }

    // register: a0/x10/s1…
    public static final class Reg extends Operand {
      public final Token name;   // original token (for errors)
      public final int index;    // 0..31
      public Reg(Token name, int index) { this.name=name; this.index=index; }
      @Override public <R> R accept(Visitor<R> v) { return v.visitReg(this); }
    }

    // immediate: 123, -4, 0x100
    public static final class Imm extends Operand {
      public final Token literal;
      public final int value;
      public Imm(Token literal, int value) { this.literal=literal; this.value=value; }
      @Override public <R> R accept(Visitor<R> v) { return v.visitImm(this); }
    }

    // label reference: "loop"
    public static final class LabelRef extends Operand {
      public final Token name;
      // Resolver can stash the bound address/offset here if you like:
      public int resolved = Integer.MIN_VALUE;
      public LabelRef(Token name) { this.name=name; }
      @Override public <R> R accept(Visitor<R> v) { return v.visitLabelRef(this); }
    }

    // memory: imm(base)  e.g., 12(x1)
    public static final class Mem extends Operand {
      public final Imm offset;   // signed immediate
      public final Reg base;     // base register
      public Mem(Imm offset, Reg base) { this.offset=offset; this.base=base; }
      @Override public <R> R accept(Visitor<R> v) { return v.visitMem(this); }
    }
    }
   // end class Operand