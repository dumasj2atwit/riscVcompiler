
package com.jake.riscVcomp.tests;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List ;

import com.jake.riscVcomp.Scanner;
import com.jake.riscVcomp.Parser;
import com.jake.riscVcomp.Reporter ;
import com.jake.riscVcomp.Resolver;
import com.jake.riscVcomp.Lowering;
import com.jake.riscVcomp.Cpu;
import com.jake.riscVcomp.Interpreter;
import com.jake.riscVcomp.ast.Line;
import com.jake.riscVcomp.ast.Program;
/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-10-30 Initial implementation
 *
 */
public class EndtoEndTest
    {

    private final PrintStream realOut = System.out;
    private ByteArrayOutputStream sink;

    @BeforeEach
    void hookStdout() {
      sink = new ByteArrayOutputStream();
      System.setOut(new PrintStream(sink));
    }

    @AfterEach
    void restoreStdout() {
      System.setOut(realOut);
    }

    /** Build full pipeline and return captured stdout. */
    private String runProgram(String src) {
      var tokens  = new Scanner(src).scanTokens();
      Program p   = new Parser(tokens).parse();

      var resolver = new Resolver();
      var layout   = resolver.layout(p);

      var lowered  = new Lowering().lowerAndBind(p, layout);

      var code = new ArrayList<Line.Instruction>();
      for (var line : lowered.lines) if (line instanceof Line.Instruction i) code.add(i);

      int totalMem = Math.max(layout.pcText, layout.pcData) + 4096;
      var cpu = new Cpu(layout.textBase, layout.pcText, layout.dataBase, layout.pcData, totalMem, layout.entry);

      // NOTE: If you implement .data emission later, write bytes into cpu.mem here.

      new Interpreter(cpu, code).run();
      return sink.toString();
    }

    @Test
    void prints55AndExits() {
      String src = """
        .text
        _start:
          LI  a0, 55
          LI  a7, 1     # print_int
          ECALL
          LI  a7, 93    # exit
          ECALL
        """;

      // Use a preemptive timeout to avoid hangs if exit is broken.
      String out = assertTimeoutPreemptively(Duration.ofSeconds(2), () -> runProgram(src));
      assertEquals("55", out);
    }

    @Test
    void loopCountsDownAndPrintsZero() {
      String src = """
        .text
        _start:
          LI  a0, 3
        loop:
          ADDI a0, a0, -1
          BNEZ a0, loop   # pseudo -> BNE a0, x0, off
          LI  a7, 1       # print_int
          ECALL
          LI  a7, 93      # exit
          ECALL
        """;

      String out = assertTimeoutPreemptively(Duration.ofSeconds(200), () -> runProgram(src));
      assertEquals("0", out);
    }
    
    @Test
    void liLargeImmediatePrintsValue() {
      String src = """
        .text
        _start:
          LI  a0, 305419896    # 0x12345678
          LI  a7, 1
          ECALL
          LI  a7, 93
          ECALL
      """;
      String out = assertTimeoutPreemptively(Duration.ofSeconds(2), () -> runProgram(src));
      assertEquals("305419896", out);
    }
    
    @Test
    void writesToX0HaveNoEffect() {
      String src = """
        .text
        _start:
          LI  a1, 7
          ADDI x0, a1, 123     # should be ignored
          ADDI a0, x0, 0       # read x0 -> 0
          LI  a7, 1
          ECALL
          LI  a7, 93
          ECALL
      """;
      String out = assertTimeoutPreemptively(Duration.ofSeconds(2), () -> runProgram(src));
      assertEquals("0", out);
    }
    
    @Test
    void jalCallsFunctionAndReturns() {
      String src = """
        .text
        _start:
          JAL ra, func
          LI  a7, 93
          ECALL
        func:
          LI  a0, 7
          LI  a7, 1
          ECALL
          JALR x0, ra, 0      # ret
      """;
      String out = assertTimeoutPreemptively(Duration.ofSeconds(2), () -> runProgram(src));
      assertEquals("7", out);
    }
    
    @Test
    void beqFallsThrough_bneTakesBranch() {
      String src = """
        .text
        _start:
          LI  a0, 42
          LI  a1, 42
          BEQ a0, a1, equal
          LI  a0, -1           # not executed
          J end
        equal:
          BNE a0, a1, end      # equal -> not taken
          LI  a7, 1
          ECALL
        end:
          LI  a7, 93
          ECALL
      """;
      String out = assertTimeoutPreemptively(Duration.ofSeconds(2), () -> runProgram(src));
      assertEquals("42", out);
    }
    
    @Test
    void storeThenLoadFromStackAndPrint() {
      String src = """
        .text
        _start:
          ADDI sp, x0, 4096    # simple stack base
          LI   a0, 1337
          SW   a0, 0(sp)
          LI   a0, 0
          LW   a0, 0(sp)
          LI   a7, 1
          ECALL
          LI   a7, 93
          ECALL
      """;
      String out = assertTimeoutPreemptively(Duration.ofSeconds(2), () -> runProgram(src));
      assertEquals("1337", out);
    }
    
    @Test
    void misalignedLoadThrows() {
      String src = """
        .text
        _start:
          ADDI sp, x0, 4096
          LI   a0, 1
          SW   a0, 0(sp)
          LW   a1, 2(sp)     # misaligned
          LI   a7, 93
          ECALL
      """;
      assertThrows(RuntimeException.class,
          () -> assertTimeoutPreemptively(Duration.ofSeconds(2), () -> runProgram(src)));
    }

    @Test
    void mvPseudoCopiesRegister() {
      String src = """
        .text
        _start:
          LI  a1, 99
          MV  a0, a1
          LI  a7, 1
          ECALL
          LI  a7, 93
          ECALL
      """;
      String out = assertTimeoutPreemptively(Duration.ofSeconds(2), () -> runProgram(src));
      assertEquals("99", out);
    }
    
    @Test
    void beqSkipsBlockWhenEqual() {
      String src = """
        .text
        _start:
          LI  a0, 42
          LI  a1, 42
          BEQ a0, a1, equal     # taken → skip the -1 print
          LI  a0, -1            # (would print if BEQ NOT taken)
          LI  a7, 1
          ECALL
          J end
        equal:
          LI  a7, 1
          ECALL
        end:
          LI  a7, 93
          ECALL
      """;
      String out = assertTimeoutPreemptively(Duration.ofSeconds(2), () -> runProgram(src));
      assertEquals("42", out);
    }

    @Test
    void bnezCountsIterations() {
      String src = """
        .text
        _start:
          LI  a0, 3            # counter
          LI  a1, 0            # tally
        loop:
          ADDI a1, a1, 1       # tally++
          ADDI a0, a0, -1      # counter--
          BNEZ a0, loop        # loop while counter != 0
          MV   a0, a1          # print tally (should be 3)
          LI   a7, 1
          ECALL
          LI   a7, 93
          ECALL
      """;
      String out = assertTimeoutPreemptively(Duration.ofSeconds(2), () -> runProgram(src));
      assertEquals("3", out);
    }


    @Test
    void auipcAddsPcUpper() {
      String src = """
        .text
        _start:
          AUIPC a0, 0          # a0 = pc_of_this_insn
          ADDI  a0, a0, 0      # keep it (no-op)
          LI    a7, 1
          ECALL
          LI    a7, 93
          ECALL
      """;
      // We can't know exact value, but it should be >= 0 and reasonably small for tiny programs.
      String out = assertTimeoutPreemptively(Duration.ofSeconds(2), () -> runProgram(src));
      assertTrue(out.matches("\\d+"));
    }
    
    @Test
    void unknownEcallErrors() {
      String src = """
        .text
        _start:
          LI  a7, 999
          ECALL
      """;
      assertThrows(RuntimeException.class,
          () -> assertTimeoutPreemptively(Duration.ofSeconds(2), () -> runProgram(src)));
    }

    @Test
    void branchOutOfRangeReports() {
      // Force a huge gap with many NOPs (ADDI x0,x0,0) so the branch is out-of-range
      StringBuilder sb = new StringBuilder(".text\nL0:\n");
      for (int i=0;i<5000;i++) sb.append("  ADDI x0, x0, 0\n");
      sb.append("  BEQ x0, x0, L0\n");

      var rep = new Reporter("<mem>", List.of(sb.toString().split("\\R")));
      var p   = new Parser(new Scanner(sb.toString()).scanTokens(), rep).parse();
      var L   = new Resolver(rep).layout(p);
      new Lowering(rep).lowerAndBind(p, L);

      assertTrue(rep.all().stream().anyMatch(d -> d.code.equals("low-offset-range")));
    }


    }
   // end class EndtoEndTest