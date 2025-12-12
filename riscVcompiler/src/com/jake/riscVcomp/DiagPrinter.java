
package com.jake.riscVcomp;


/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-11-06 Initial implementation
 *
 */
public class DiagPrinter
    {

    public static void print(java.util.List<Diagnostic> ds){
    for (var d : ds){
      System.err.printf("%s:%d:%d: %s[%s]: %s%n",
        d.file!=null?d.file:"<input>", d.line, d.column,
        d.severity.name().toLowerCase(), d.code, d.message);
      if (d.snippet != null){
        System.err.println("  " + d.snippet);
        int col = Math.max(1, d.column);
        System.err.println("  " + " ".repeat(col-1) + "^");
      }
      for (var r : d.related){
        System.err.printf("  note: %s%n", r.label);
        System.err.printf("  %s:%d:%d%n", r.file!=null?r.file:"<input>", r.line, r.column);
      }
    }
  }

    }
   // end class DiagPrinter