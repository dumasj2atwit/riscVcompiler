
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
public class Reporter
    {
    
    private final List<Diagnostic> ds = new ArrayList<>();
    private final String fileName;
    private final List<String> lines; // source lines for snippets; may be null

    public Reporter(String fileName, List<String> lines) {
      this.fileName=fileName; this.lines=lines;
    }

    public Diagnostic error(String code, String msg, Token at){ return add(Diagnostic.Severity.ERROR, code, msg, at); }
    public Diagnostic warn (String code, String msg, Token at){ return add(Diagnostic.Severity.WARNING, code, msg, at); }
    public Diagnostic note (String code, String msg, Token at){ return add(Diagnostic.Severity.NOTE, code, msg, at); }

    private Diagnostic add(Diagnostic.Severity s, String code, String msg, Token at){
      String snippet = (lines!=null && at!=null && at.line>0 && at.line<=lines.size()) ? lines.get(at.line-1) : null;
      Diagnostic d = new Diagnostic(s, code, msg, fileName, at!=null?at.line:0, at!=null?at.column:0, snippet);
      ds.add(d);
      return d;
    }
    public List<Diagnostic> all(){ return ds; }
    public boolean hasErrors(){ return ds.stream().anyMatch(x -> x.severity==Diagnostic.Severity.ERROR); }

    }
   // end class Reporter