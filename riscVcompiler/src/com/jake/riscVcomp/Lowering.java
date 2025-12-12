package com.jake.riscVcomp;

import java.util.*;
import com.jake.riscVcomp.ast.*;

public final class Lowering {

private final Reporter rep;
public Lowering(Reporter rep) { this.rep = rep; }
public Lowering() { this(null); } 
//----- helpers -----
private static int hi20(int x) { return (x + 0x800) >>> 12; }
private static int lo12(int x) {
 int v = x - (hi20(x) << 12);              // true remainder in [-2048, 2047]
 if ((v & 0x800) != 0) v |= ~0xFFF;        // sign-extend 12-bit
 return v;
}

// synthetic token for mnemonics / x0
static final class Token extends com.jake.riscVcomp.Token {
 Token(String lexeme){ super(com.jake.riscVcomp.TokenType.IDENT, lexeme, null, -1, -1); }
}
private static Line.Instruction mk(String m, Operand... ops) {
 return new Line.Instruction(new Token(m), java.util.Arrays.asList(ops));
}
private static boolean isBType(String m) {
 return m.equals("BEQ")||m.equals("BNE")||m.equals("BLT")||m.equals("BLTU")||m.equals("BGE")||m.equals("BGEU");
}

// Pass A output + symbol table for final addresses
private static final class Out {
 final List<Line> lines = new ArrayList<>();
 final Map<String,Integer> symOut = new HashMap<>(); // label -> pcOut
 int pcOut = 0;
 void emit(Line.Instruction ins) { ins.address = pcOut; lines.add(ins); pcOut += 4; }
 void emit(Line line) { lines.add(line); } // labels/directives preserved
}

public Program lowerAndBind(Program p, Resolver.Layout L) {
 // ---- PASS A: expand pseudos, assign new addresses, build symOut ----
 Out out = new Out();

 for (var line : p.lines) {
   if (line instanceof Line.Label lab) {
     // label points to next instruction's final PC
     out.symOut.put(lab.name.lexeme, out.pcOut);
     out.emit(lab);
     continue;
   }
   if (!(line instanceof Line.Instruction ins)) {
     out.emit(line); // directives just pass through (data handled elsewhere)
     continue;
   }

   String m = ins.mnemonic.lexeme.toUpperCase();

   switch (m) {
     case "LI" -> {
       var rd  = (Operand.Reg) ins.operands.get(0);
       int imm = ((Operand.Imm) ins.operands.get(1)).value;
       out.emit(mk("LUI",  new Operand.Reg(rd.name, rd.index),
                          new Operand.Imm(rd.name, hi20(imm))));
       out.emit(mk("ADDI", new Operand.Reg(rd.name, rd.index),
                          new Operand.Reg(rd.name, rd.index),
                          new Operand.Imm(rd.name, lo12(imm))));
     }

     case "LA" -> {
       // PC-relative: AUIPC+ADDI with delta = target - (pc_here + 4)
       var rd  = (Operand.Reg) ins.operands.get(0);
       var sym = (Operand.LabelRef) ins.operands.get(1);
       // We don't know target final PC yet if it's forward; emit with placeholder, bind later
       // We'll store LabelRef in ADDI for pass B to bind. AUIPC gets hi20(delta) after binding too.
       // For simplicity, emit AUIPC/ADDI keeping LabelRef in a custom Imm token container:
       out.emit(mk("AUIPC", new Operand.Reg(rd.name, rd.index),
                             new Operand.LabelRef(sym.name)));
       out.emit(mk("ADDI",  new Operand.Reg(rd.name, rd.index),
                             new Operand.Reg(rd.name, rd.index),
                             new Operand.LabelRef(sym.name)));
     }

     case "MV" -> {
       var rd = (Operand.Reg) ins.operands.get(0);
       var rs = (Operand.Reg) ins.operands.get(1);
       out.emit(mk("ADDI", new Operand.Reg(rd.name, rd.index),
                          new Operand.Reg(rs.name, rs.index),
                          new Operand.Imm(rd.name, 0)));
     }

     case "J" -> {
       var lab = (Operand.LabelRef) ins.operands.get(0);
       out.emit(mk("JAL",
           new Operand.Reg(new Token("x0"), 0),
           new Operand.LabelRef(lab.name))); // bind later
     }

     case "BEQZ", "BNEZ" -> {
       var rs  = (Operand.Reg) ins.operands.get(0);
       var lab = (Operand.LabelRef) ins.operands.get(1);
       String base = m.equals("BEQZ") ? "BEQ" : "BNE";
       out.emit(mk(base,
           new Operand.Reg(rs.name, rs.index),
           new Operand.Reg(new Token("x0"), 0),
           new Operand.LabelRef(lab.name))); // bind later
     }

     default -> {
       if (isBType(m)) {
         // If operand2 is a label, keep it for pass B
         var ops = ins.operands;
         if (ops.get(2) instanceof Operand.LabelRef lab) {
           out.emit(mk(m, ops.get(0), ops.get(1), new Operand.LabelRef(lab.name)));
         } else {
           // Already immediate; just emit with address
           var copy = mk(m, ops.toArray(new Operand[0]));
           out.emit(copy);
         }
       } else if (m.equals("JAL") && ins.operands.get(1) instanceof Operand.LabelRef lab) {
         out.emit(mk("JAL", ins.operands.get(0), new Operand.LabelRef(lab.name)));
       } else {
         // ADDI/LW/SW/etc. → copy as-is
         var copy = mk(m, ins.operands.toArray(new Operand[0]));
         out.emit(copy);
       }
     }
   }
 }

 // ---- PASS B: bind any LabelRef operands to Imm offsets using symOut and final addresses ----
 for (int i = 0; i < out.lines.size(); i++) {
   var ln = out.lines.get(i);
   if (!(ln instanceof Line.Instruction ins)) continue;

   String m = ins.mnemonic.lexeme.toUpperCase();

   // BEQ/BNE/BLT/BGE (operand 2 may be label)
   if (isBType(m) && ins.operands.size() == 3 && ins.operands.get(2) instanceof Operand.LabelRef lab) {
     int target = must(out.symOut, lab.name.lexeme, lab.name);
     int off = target - (ins.address + 4);
     ins.operands = java.util.List.of(ins.operands.get(0), ins.operands.get(1),
                                      new Operand.Imm(lab.name, off));
  // B-type range: ~±4096 bytes (12-bit signed imm << 1)
     if (rep != null) {
       boolean bad = (off < -4096) || (off > 4094) || ((off & 1) != 0);
       if (bad) rep.error("low-offset-range",
           "branch target out of range (off=" + off + " bytes)", lab.name);
     }
     
     ins.operands = java.util.List.of(
                                      ins.operands.get(0), ins.operands.get(1),
                                      new Operand.Imm(lab.name, off));
   }

   // JAL rd, label
   if (m.equals("JAL") && ins.operands.size() == 2 && ins.operands.get(1) instanceof Operand.LabelRef lab) {
     int target = must(out.symOut, lab.name.lexeme, lab.name);
     int off = target - (ins.address + 4);
     ins.operands = java.util.List.of(ins.operands.get(0), new Operand.Imm(lab.name, off));
     
  // JAL range: ±(1<<20) bytes (21-bit signed immediate)
     if (rep != null) {
       boolean bad = (off < -(1<<20)) || (off > ((1<<20) - 1));
       if (bad) rep.error("low-jal-range",
           "jump target out of range (off=" + off + " bytes)", lab.name);
     }

     ins.operands = java.util.List.of(ins.operands.get(0), new Operand.Imm(lab.name, off));
   }

   // AUIPC/ADDI from LA: both carried LabelRef temporarily; bind now
   if (m.equals("AUIPC") && ins.operands.get(1) instanceof Operand.LabelRef lab) {
     int target = must(out.symOut, lab.name.lexeme, lab.name);
     int delta  = target - (ins.address + 4);
     ins.operands = java.util.List.of(ins.operands.get(0), new Operand.Imm(lab.name, hi20(delta)));
   }
   if (m.equals("ADDI") && ins.operands.size()==3 && ins.operands.get(2) instanceof Operand.LabelRef lab) {
     int target = must(out.symOut, lab.name.lexeme, lab.name);
     // delta must be recomputed relative to the AUIPC above; here we just need lo12(delta) at this ADDI's address
     int delta  = target - (ins.address + 4);
     ins.operands = java.util.List.of(ins.operands.get(0), ins.operands.get(1),
                                      new Operand.Imm(lab.name, lo12(delta)));
   }
 }

 return new Program(out.lines);
}

private int must(Map<String,Integer> sym, String name, com.jake.riscVcomp.Token tok) {
Integer v = sym.get(name);
if (v == null) {
  if (rep != null) rep.error("low-undef-label", "undefined label '"+name+"'", tok);
  return 0; // keep going to avoid crashing later passes
}
return v;
}

}
