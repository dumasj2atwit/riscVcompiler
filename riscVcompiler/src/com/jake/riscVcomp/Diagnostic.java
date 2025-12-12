
package com.jake.riscVcomp;
import java.util.ArrayList;
import java.util.List;

/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-11-06 Initial implementation
 *
 */
public final class Diagnostic
    {

    public enum Severity { ERROR, WARNING, NOTE }
    public final Severity severity;
    public final String code, message, file;
    public final int line, column;
    public final String snippet; // optional
    public static final class Related {
      public final String label, file; public final int line, column;
      public Related(String label, String file, int line, int column){
        this.label=label; this.file=file; this.line=line; this.column=column;
      }
    }
    public final List<Related> related = new ArrayList<>();
    public Diagnostic(Severity s, String code, String message,
                      String file, int line, int column, String snippet) {
      this.severity=s; this.code=code; this.message=message;
      this.file=file; this.line=line; this.column=column; this.snippet=snippet;
    }

    }
   // end class Diagnostic