
package com.jake.riscVcomp;

import java.nio.file.*;
import java.util.*;
import com.jake.riscVcomp.ast.*;
/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-10-30 Initial implementation
 *
 */
public class Main
    {

    public static void main(String[] args) throws Exception {
 // Main.java (inside main)
    Path path  = Path.of(String.join(" ", args));
    String src = Files.readString(path);
    var lines  = Files.readAllLines(path);
    var rep    = new com.jake.riscVcomp.Reporter(path.toString(), lines);

    var tokens  = new Scanner(src).scanTokens();
    var parser  = new Parser(tokens, rep);
    var program = parser.parse();
    if (rep.hasErrors()) { DiagPrinter.print(rep.all()); System.exit(1); }

    var resolver = new Resolver(rep);
    var layout   = resolver.layout(program);
    if (rep.hasErrors()) { DiagPrinter.print(rep.all()); System.exit(1); }

    var lowering = new Lowering(rep);
    var lowered  = lowering.lowerAndBind(program, layout);
    if (rep.hasErrors()) { DiagPrinter.print(rep.all()); System.exit(1); }

    // …collect instructions and run Interpreter…

    // 5) collect lowered instructions in address order
    var code = new ArrayList<Line.Instruction>();
    for (var line : lowered.lines) {
      if (line instanceof Line.Instruction ins) code.add(ins);
    }

    // 6) init CPU + memory (simple flat buffer; expand as needed)
    int totalMem = Math.max(layout.pcText, layout.pcData) + 4096; // headroom
    var cpu = new Cpu(layout.textBase, layout.pcText, layout.dataBase, layout.pcData, totalMem, layout.entry);

    // 7) run
    new Interpreter(cpu, code).run();
  }

    }
   // end class Main