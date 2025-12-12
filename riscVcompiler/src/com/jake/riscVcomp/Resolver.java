
package com.jake.riscVcomp;

import java.util.*;

import com.jake.riscVcomp.ast.Program;
import com.jake.riscVcomp.ast.Line;
import com.jake.riscVcomp.ast.DirectiveArg;
/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-10-17 Initial implementation
 *
 */
public class Resolver
    {
 // ---- diagnostics wiring ----
    private final Reporter rep;
    public Resolver(Reporter rep) { this.rep = rep; }
    public Resolver() { this(null); } // backward-compatible

    public static final class Layout {
      /** Symbol table: label name -> byte address within its section (final). */
      public final Map<String, Integer> sym = new LinkedHashMap<>();

      /** Section bases (can remain 0 for both; relocate later if desired). */
      public int textBase = 0;
      public int dataBase = 0;

      /** Section program counters (sizes after layout). */
      public int pcText = 0;
      public int pcData = 0;

      /** Entry point address (byte address in .text). */
      public int entry = 0;

      /** First label encountered in .text (used as fallback entry). */
      private Integer firstTextLabel = null;

      /** Remember if we saw a _start in .text */
      private Integer startLabel = null;

      void noteTextLabel(String name, int addr) {
        if (firstTextLabel == null) firstTextLabel = addr;
        if ("_start".equals(name)) startLabel = addr;
      }

      void decideEntry() {
        if (startLabel != null) entry = startLabel;
        else if (firstTextLabel != null) entry = firstTextLabel;
        else entry = 0;
      }
    }

    private enum Section { TEXT, DATA }

    /**
     * Perform layout + symbols. This does NOT resolve label refs in operands.
     * Use Lowering to bind branch/jump offsets & desugar pseudos.
     */
    public Layout layout(Program program) {
      Layout L = new Layout();

      // track first definition token for duplicate-label notes
      Map<String, Token> firstTok = new HashMap<>();

      Section section = Section.TEXT; // default to .text until changed

      for (var line : program.lines) {

        if (line instanceof Line.Directive d) {
          String name = d.dotName.lexeme.toLowerCase(Locale.ROOT);

          switch (name) {
            case "text" -> section = Section.TEXT;
            case "data" -> section = Section.DATA;

            case "globl" -> {
              // no-op for layout (symbol visibility)
            }

            case "word" -> {
              int bytes = 4 * d.args.size();
              if (section == Section.TEXT) L.pcText += bytes;
              else                         L.pcData += bytes;
            }

            case "byte" -> {
              int bytes = d.args.size(); // each IntArg is one byte
              if (section == Section.TEXT) L.pcText += bytes;
              else                         L.pcData += bytes;
            }

            case "asciz" -> {
              if (d.args.isEmpty() || !(d.args.get(0) instanceof DirectiveArg.StrArg str)) {
                // diagnostic instead of throw
                if (rep != null) rep.error("rsv-asciz-arg", ".asciz expects a string argument", d.dotName);
              } else {
                // include NUL terminator
                int bytes = str.value.length() + 1;
                if (section == Section.TEXT) L.pcText += bytes;
                else                         L.pcData += bytes;
              }
            }

            case "align" -> {
              if (d.args.isEmpty() || !(d.args.get(0) instanceof DirectiveArg.IntArg ia)) {
                if (rep != null) rep.error("rsv-align-arg", ".align expects an integer exponent", d.dotName);
              } else {
                int pow = ia.value.value;
                if (pow < 0 || pow > 30) {
                  if (rep != null) rep.error("rsv-align-range", ".align exponent out of range: " + pow, d.dotName);
                  pow = Math.max(0, Math.min(pow, 30)); // clamp to keep going
                }
                int mask = (1 << pow) - 1;
                if (section == Section.TEXT) L.pcText = (L.pcText + mask) & ~mask;
                else                         L.pcData = (L.pcData + mask) & ~mask;
              }
            }

            default -> {
              // Unknown directives can be ignored here (or warn later).
            }
          }
        }

        else if (line instanceof Line.Label lab) {
          int addr = (section == Section.TEXT) ? L.pcText : L.pcData;
          String name = lab.name.lexeme;

          if (L.sym.containsKey(name)) {
            // duplicate label diagnostic
            if (rep != null) {
              var d = rep.error("rsv-dup-label", "duplicate label '"+name+"'", lab.name);
              Token first = firstTok.get(name);
              if (first != null) {
                d.related.add(new Diagnostic.Related("first defined here",
                    null, first.line, first.column));
              }
            }
            // keep last-one-wins for now so later passes have some value
          } else {
            firstTok.put(name, lab.name);
          }

          L.sym.put(name, addr);
          if (section == Section.TEXT) {
            L.noteTextLabel(name, addr);
          }
        }

        else if (line instanceof Line.Instruction ins) {
          if (section != Section.TEXT) {
            // Report but keep going; still assign address within .data to avoid NPEs
            if (rep != null) rep.error("rsv-instr-in-data", "instruction outside .text", ins.mnemonic);
            // assign address where it occurs so tools have a number, but it won't be executed
            ins.address = (section == Section.TEXT) ? L.pcText : L.pcData;
            if (section == Section.TEXT) L.pcText += 4; else L.pcData += 4;
          } else {
            ins.address = L.pcText;
            L.pcText += 4; // RV32I fixed width
          }
        }
      }

      L.decideEntry();
      return L;
    }
    }
   // end class Resolver