# riscVcompiler

 A small educational RISC-V custom compiler in Java built with clear passes and friendly diagnostic feedback:

Scanner → Parser → Resolver → Lowering → Interpreter

ISA: RV32I (+ optional RV32M ops like MUL/DIV)

Pseudos: LI, LA, MV, BEQZ, BNEZ, J

Sections: .text, .data (layout tracked; data emission optional)

Diagnostics: structured reporter (par-*, rsv-*, low-*, rt-*) with token-accurate messages

# Project layout

src/

    com/jake/riscVcomp/
      Main.java
      Scanner.java, Token.java, TokenType.java
      Parser.java
      Resolver.java
      Lowering.java
      Interpreter.java
      Cpu.java, Memory.java, RegisterTable.java
      Reporter.java, Diagnostic.java, DiagPrinter.java
    com/jake/riscVcomp/ast/
      Program.java
      Line.java          // Label, Directive, Instruction
      Operand.java       // Reg, Imm, Mem, LabelRef
      DirectiveArg.java  // IntArg, StrArg, SymArg
  test/java/
  
    com/jake/riscVcomp/tests/
      EndtoEndTest.java  // JUnit 5 tests
samples/
  example.s
README.md

# Quick start
Prereqs

JDK 17+

JUnit 5 (Eclipse: Project → Properties → Java Build Path → Libraries → Add Library → JUnit → JUnit 5)

Build & run (Eclipse)

Right-click Main.java → Run As → Java Application.

Program arguments: path to a .s file (e.g., samples/print55.s).

Build & run (command line, plain javac) from repo root
find src/main/java -name "*.java" > sources.txt
javac @sources.txt -d out

# Running a sample
java -cp out com.jake.riscVcomp.Main samples/example.s

Run tests

Eclipse: Right-click EndtoEndTest.java → Run As → JUnit Test.

# Download junit-platform-console-standalone.jar to lib/
find src/main/java src/test/java -name "*.java" > sources.txt
javac -cp lib/junit-platform-console-standalone.jar @sources.txt -d out
java -jar lib/junit-platform-console-standalone.jar -cp out --scan-classpath

# Samples
These samples were pasted originally in Example.s
samples/print55.s
.text
_start:
  LI  a0, 55
  LI  a7, 1     # print_int
  ECALL
  LI  a7, 93    # exit (Linux/RV)
  ECALL


Output: 55

samples/countdown.s
.text
_start:
  LI  a0, 3
loop:
  ADDI a0, a0, -1
  BNEZ a0, loop
  LI   a7, 1
  ECALL
  LI   a7, 93
  ECALL


Output: 0

(RARS compatibility is supported optionally: a7=10 as an alias for exit.)

## Architecture

Pipeline of passes, each with a single responsibility:

1. **Scanner** → tokens  
2. **Parser** → AST (`Program` of `Line`: `Label` | `Directive` | `Instruction`)  
3. **Resolver** → section PCs + symbol table (addresses), entry point  
4. **Lowering** → expand pseudos, bind labels to immediates (final addresses)  
5. **Interpreter** → execute lowered instructions on `Cpu` + `Memory`



# Key choices

Two-pass lowering: expand pseudos & assign final PCs, then bind label refs using final addresses.

Interpreter PC policy: pre-increment pc += 4; taken branches/jumps do pc += off (offset computed as target − (insPC + 4)).

x0 enforcement: cpu.x[0] = 0 after every instruction.

# Base RV32I

Arithmetic: ADD, ADDI, SUB

Branch/Jump: BEQ, BNE, BLT, BGE, JAL, JALR

Load/Store: LW, SW

Upper/PC-relative: LUI, AUIPC

# Pseudos

LI rd, imm → LUI rd, hi20(imm) + ADDI rd, rd, lo12(imm)

LA rd, label → AUIPC rd, hi20(delta) + ADDI rd, rd, lo12(delta)

MV rd, rs → ADDI rd, rs, 0

BEQZ rs, label → BEQ rs, x0, off

BNEZ rs, label → BNE rs, x0, off

J label → JAL x0, off

# Optional RV32M

MUL, MULH, MULHU, MULHSU, DIV, DIVU, REM, REMU

# Syscalls (ECALL)

Default Linux-style mini-ABI, with optional RARS aliases:

a7	Action	Notes
1. 1	print_int	prints decimal a0
2. 2	print_char	prints low byte of a0
3. 3	print_str	NUL-terminated string at address a0
4. 93	exit	stop interpreter
5. 10	exit (alias)	Optional: RARS/MARS compatibility
6. 11	print_char	Optional alias
7. 4	print_str	Optional alias
# Diagnostics

Emitted via Reporter and printed by DiagPrinter. Each diagnostic has code, message, and a precise token location; some include related notes (e.g., first definition for duplicates).

Parser: par-error (missing token, bad operand, etc.)

Resolver: rsv-dup-label, rsv-instr-in-data, rsv-asciz-arg, rsv-align-arg, rsv-align-range

Lowering: low-undef-label, low-offset-range (branch too far), low-jal-range

Runtime (optional): rt-misaligned-lw/sw, rt-ecall-unknown, rt-mext-disabled

Driver behavior: Main runs each pass; if errors exist, it prints diagnostics and exits non-zero after that pass.

# Testing (JUnit 5)

End-to-end tests with preemptive 2s timeouts (to catch hangs):

Printing & flow: prints55AndExits, loopCountsDownAndPrintsZero

Branches: beqSkipsBlockWhenEqual, bnezCountsIterations

Pseudos: mvPseudoCopiesRegister, beqzAndBnezWork, liLargeImmediatePrintsValue

Memory: storeThenLoadFromStackAndPrint, misalignedLoadThrows

Syscalls: unknownEcallErrors, rarsStyleExit10IsAccepted

RV32M (if enabled): mulPrintsProduct, divSignedAndRemSigned, divByZeroBehaviors, divOverflowCase

# Known limitations / future work

No machine-code emitter / ELF—interpreter execution only.

No synthesized long-branches (out-of-range branches report low-offset-range).

.data is laid out but not yet emitted into memory by default.

Minimal syscall set (expand as needed).

# How to demo (suggested flow)

Happy path: run samples/example.s.

Parser error: missing ) in LW to show par-error.

Resolver error: duplicate label with related pointer.

Lowering error: undefined label or out-of-range branch.

Runtime: misaligned LW or unknown ECALL.

Run tests: show green bar.

# License

WIT

# Author

Jake Dumas — com.jake.riscVcomp (“riscVcompiler”).
