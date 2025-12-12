
package com.jake.riscVcomp.ast;

import java.util.List ;

/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-10-10 Initial implementation
 *
 */
public final class Program
    {

      public final List<Line> lines;
      public Program(List<Line> lines) { this.lines = lines; }

      public <R> R accept(ProgramVisitor<R> visitor) { return visitor.visitProgram(this); }

      public interface ProgramVisitor<R> {
        R visitProgram(Program program);
      }

    }
   // end class Program