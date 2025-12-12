
package com.jake.riscVcomp;

import java.util.*;
import com.jake.riscVcomp.ast.*;
/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-10-30 Initial implementation
 *
 */
public final class Interpreter
    {
    private final Cpu cpu;
    private final List<Line.Instruction> code; // lowered, in text order

    public Interpreter(Cpu cpu, List<Line.Instruction> code) {
      this.cpu = cpu;
      this.code = code;
    }

    public void run() {
      cpu.running = true;
      while (cpu.running) {
        int idx = (cpu.pc - cpu.textBase) / 4;
        if (idx < 0 || idx >= code.size()) {
          throw new RuntimeException("PC out of range: pc=" + cpu.pc + " (idx=" + idx + ")");
        }
        Line.Instruction ins = code.get(idx);

        // Speculative increment: many instructions keep pc = next
        cpu.pc += 4;
        exec(ins);
        // Architectural rule: x0 always zero
        cpu.x[0] = 0;
      }
    }

    private void exec(Line.Instruction n) {
      final String m = n.mnemonic.lexeme.toUpperCase();

      switch (m) {
        // ===== Integer core =====
        case "ADDI" -> {
          int rd  = reg(n,0), rs1 = reg(n,1), imm = imm(n,2);
          cpu.x[rd] = cpu.x[rs1] + imm;
        }
        case "ADD" -> {
          int rd  = reg(n,0), r1  = reg(n,1), r2  = reg(n,2);
          cpu.x[rd] = cpu.x[r1] + cpu.x[r2];
        }
        case "SUB" -> {
          int rd  = reg(n,0), r1  = reg(n,1), r2  = reg(n,2);
          cpu.x[rd] = cpu.x[r1] - cpu.x[r2];
        }
        case "LUI" -> {
          int rd = reg(n,0), imm20 = imm(n,1);
          cpu.x[rd] = imm20 << 12;
        }
        case "AUIPC" -> {
          int rd = reg(n,0), off = imm(n,1);
          cpu.x[rd] = (cpu.pc - 4) + (off << 12); // pc is already next; subtract 4 to get this insn's PC
        }
        case "MUL" -> { // low 32 bits of signed* signed
        int rd=reg(n,0), rs1=reg(n,1), rs2=reg(n,2);
        long prod = (long)cpu.x[rs1] * (long)cpu.x[rs2];
        cpu.x[rd] = (int)prod; // low 32
      }

      case "MULH" -> { // high 32 of signed*signed
        int rd=reg(n,0), rs1=reg(n,1), rs2=reg(n,2);
        long prod = (long)cpu.x[rs1] * (long)cpu.x[rs2];
        cpu.x[rd] = (int)(prod >>> 32);
      }

      case "MULHU" -> { // high 32 of unsigned*unsigned
        int rd=reg(n,0), rs1=reg(n,1), rs2=reg(n,2);
        long a = Integer.toUnsignedLong(cpu.x[rs1]);
        long b = Integer.toUnsignedLong(cpu.x[rs2]);
        long prod = a * b;
        cpu.x[rd] = (int)(prod >>> 32);
      }

      case "MULHSU" -> { // high 32 of signed*unsigned
        int rd=reg(n,0), rs1=reg(n,1), rs2=reg(n,2);
        long a = (long)cpu.x[rs1];
        long b = Integer.toUnsignedLong(cpu.x[rs2]);
        long prod = a * b;
        cpu.x[rd] = (int)(prod >>> 32);
      }

      case "DIV" -> { // signed division
        int rd=reg(n,0), rs1=reg(n,1), rs2=reg(n,2);
        int a = cpu.x[rs1], b = cpu.x[rs2];
        if (b == 0) { cpu.x[rd] = -1; } // spec: DIV by zero -> -1
        else if (a == Integer.MIN_VALUE && b == -1) { cpu.x[rd] = Integer.MIN_VALUE; } // overflow
        else { cpu.x[rd] = a / b; }
      }

      case "DIVU" -> { // unsigned division
        int rd=reg(n,0), rs1=reg(n,1), rs2=reg(n,2);
        long a = Integer.toUnsignedLong(cpu.x[rs1]);
        long b = Integer.toUnsignedLong(cpu.x[rs2]);
        cpu.x[rd] = (b == 0) ? -1 : (int)Long.divideUnsigned(a, b); // spec: all 1s on div0
      }

      case "REM" -> { // signed remainder
        int rd=reg(n,0), rs1=reg(n,1), rs2=reg(n,2);
        int a = cpu.x[rs1], b = cpu.x[rs2];
        if (b == 0) { cpu.x[rd] = a; } // spec: remainder = dividend on div0
        else if (a == Integer.MIN_VALUE && b == -1) { cpu.x[rd] = 0; } // overflow pair
        else { cpu.x[rd] = a % b; }
      }

      case "REMU" -> { // unsigned remainder
        int rd=reg(n,0), rs1=reg(n,1), rs2=reg(n,2);
        long a = Integer.toUnsignedLong(cpu.x[rs1]);
        long b = Integer.toUnsignedLong(cpu.x[rs2]);
        cpu.x[rd] = (b == 0) ? cpu.x[rs1] : (int)Long.remainderUnsigned(a, b);
      }


        // ===== Loads/Stores (little-endian) =====
        case "LW" -> {
          int rd = reg(n,0);
          var mem = (Operand.Mem) n.operands.get(1);
          int addr = cpu.x[mem.base.index] + mem.offset.value;
          if ((addr & 3) != 0) throw new RuntimeException("Misaligned LW at " + addr);
          cpu.x[rd] = Memory.u32(cpu.mem, addr);
        }
        case "SW" -> {
          int rs2 = reg(n,0);
          var mem = (Operand.Mem) n.operands.get(1);
          int addr = cpu.x[mem.base.index] + mem.offset.value;
          if ((addr & 3) != 0) throw new RuntimeException("Misaligned SW at " + addr);
          Memory.w32(cpu.mem, addr, cpu.x[rs2]);
        }

        // ===== Branches / Jumps =====
        case "BEQ" -> {
          int r1 = reg(n,0), r2 = reg(n,1), off = imm(n,2);
          if (cpu.x[r1] == cpu.x[r2]) cpu.pc += off;
        }
        case "BNE" -> {
          int r1 = reg(n,0), r2 = reg(n,1), off = imm(n,2);
          if (cpu.x[r1] != cpu.x[r2]) cpu.pc += off;
        }
        case "BLT" -> {
          int r1 = reg(n,0), r2 = reg(n,1), off = imm(n,2);
          if (cpu.x[r1] < cpu.x[r2]) cpu.pc += off;
        }
        case "BGE" -> {
          int r1 = reg(n,0), r2 = reg(n,1), off = imm(n,2);
          if (cpu.x[r1] >= cpu.x[r2]) cpu.pc += off;
        }
        case "JAL" -> {
          int rd = reg(n,0), off = imm(n,1);
          cpu.x[rd] = cpu.pc;     // link = next PC
          cpu.pc += off;      // jump
        }
        case "JALR" -> {
          int rd = reg(n,0), rs1 = reg(n,1), off = imm(n,2);
          int target = (cpu.x[rs1] + off) & ~1; // spec: clear bit 0
          int ret = cpu.pc;
          cpu.pc = target;
          cpu.x[rd] = ret;
        }

        // ===== ECALLs (tiny ABI) =====
        case "ECALL" -> {
        int a7 = cpu.x[17];
        switch (a7) {
          // native (your current)
          case 1  -> System.out.print(cpu.x[10]);                 // print_int(a0)
          case 2  -> System.out.print((char)(cpu.x[10] & 0xFF));  // print_char
          case 3  -> {                                            // print_str
            int addr = cpu.x[10], limit = 1<<20;
            StringBuilder sb = new StringBuilder();
            int b; while (limit-- > 0 && (b = Memory.u8(cpu.mem, addr++)) != 0) sb.append((char)b);
            System.out.print(sb.toString());
          }
          case 93 -> cpu.running = false;                         // exit

          // ---- compatibility (RARS/MARS-style) ----
          case 10 -> cpu.running = false;                         // exit (alias of 93)
          case 11 -> System.out.print((char)(cpu.x[10] & 0xFF));  // print_char (alias of 2)
          case 4  -> {                                            // print_str (alias of 3)
            int addr = cpu.x[10], limit = 1<<20;
            StringBuilder sb = new StringBuilder();
            int b; while (limit-- > 0 && (b = Memory.u8(cpu.mem, addr++)) != 0) sb.append((char)b);
            System.out.print(sb.toString());
          }

          default -> throw new RuntimeException("Unknown ECALL id=" + a7);
        }
      }


        default -> throw new RuntimeException("Unimplemented mnemonic: " + m);
      }
    }

    // ---- helpers ----
    private static int reg(Line.Instruction n, int i) {
      return ((Operand.Reg)n.operands.get(i)).index;
    }
    private static int imm(Line.Instruction n, int i) {
      return ((Operand.Imm)n.operands.get(i)).value;
    }
    }
   // end class Interpreter