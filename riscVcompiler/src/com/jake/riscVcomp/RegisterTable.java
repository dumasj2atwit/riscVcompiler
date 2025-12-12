
package com.jake.riscVcomp;

import java.util.*;

/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-10-10 Initial implementation
 *
 */
public final class RegisterTable
    {
    private static final Map<String, Integer> NAME_TO_INDEX = new HashMap<>(64);
    private static final String[] INDEX_TO_ABI = new String[32];

    static {
      // Numeric xN names.
      for (int i = 0; i <= 31; i++) {
        NAME_TO_INDEX.put(("x" + i).toLowerCase(), i);
      }

      // ABI names (RV32I)
      put("zero", 0);   alias(0, "zero");
      put("ra",   1);   alias(1, "ra");
      put("sp",   2);   alias(2, "sp");
      put("gp",   3);   alias(3, "gp");
      put("tp",   4);   alias(4, "tp");
      putRange("t",  5,  7);   // t0..t2 -> 5..7
      put("s0",  8);    alias(8,  "s0");  // also fp
      put("fp",  8);
      put("s1",  9);    alias(9,  "s1");
      putRange("a", 10, 17);   // a0..a7 -> 10..17
      putRange("s", 18, 27);   // s2..s11 -> 18..27
      putRange("t", 28, 31);   // t3..t6 -> 28..31

      // Fill pretty ABI names for reverse lookups/printing
      INDEX_TO_ABI[0]  = "zero";
      INDEX_TO_ABI[1]  = "ra";
      INDEX_TO_ABI[2]  = "sp";
      INDEX_TO_ABI[3]  = "gp";
      INDEX_TO_ABI[4]  = "tp";
      INDEX_TO_ABI[5]  = "t0";
      INDEX_TO_ABI[6]  = "t1";
      INDEX_TO_ABI[7]  = "t2";
      INDEX_TO_ABI[8]  = "s0"; // aka fp
      INDEX_TO_ABI[9]  = "s1";
      INDEX_TO_ABI[10] = "a0";
      INDEX_TO_ABI[11] = "a1";
      INDEX_TO_ABI[12] = "a2";
      INDEX_TO_ABI[13] = "a3";
      INDEX_TO_ABI[14] = "a4";
      INDEX_TO_ABI[15] = "a5";
      INDEX_TO_ABI[16] = "a6";
      INDEX_TO_ABI[17] = "a7";
      INDEX_TO_ABI[18] = "s2";
      INDEX_TO_ABI[19] = "s3";
      INDEX_TO_ABI[20] = "s4";
      INDEX_TO_ABI[21] = "s5";
      INDEX_TO_ABI[22] = "s6";
      INDEX_TO_ABI[23] = "s7";
      INDEX_TO_ABI[24] = "s8";
      INDEX_TO_ABI[25] = "s9";
      INDEX_TO_ABI[26] = "s10";
      INDEX_TO_ABI[27] = "s11";
      INDEX_TO_ABI[28] = "t3";
      INDEX_TO_ABI[29] = "t4";
      INDEX_TO_ABI[30] = "t5";
      INDEX_TO_ABI[31] = "t6";
    }

    private static void put(String name, int index) {
      NAME_TO_INDEX.put(name.toLowerCase(), index);
      NAME_TO_INDEX.put(("X" + index).toLowerCase(), index); // redundant but harmless
    }

    private static void alias(int index, String preferred) {
      // no-op placeholder; kept for readability and future tweaks
    }

    private static void putRange(String prefix, int startIndex, int endIndex) {
      // Example: putRange("a", 10, 17) -> a0..a7
      int base = 0;
      for (int i = startIndex; i <= endIndex; i++) {
        String name = prefix + (i - startIndex);
        NAME_TO_INDEX.put(name.toLowerCase(), i);
      }
    }

    private RegisterTable() {}

    /** True if the given identifier is a known register name (xN or ABI alias). */
    public static boolean isRegister(String ident) {
      if (ident == null) return false;
      String s = ident.trim().toLowerCase();
      if (s.startsWith("x")) {
        // Allow x0..x31 only
        try {
          int n = Integer.parseInt(s.substring(1));
          return n >= 0 && n <= 31;
        } catch (NumberFormatException ignored) {
          return false;
        }
      }
      return NAME_TO_INDEX.containsKey(s);
    }

    /** Convert a register name to its numeric index 0..31. Throws if unknown. */
    public static int toIndex(String ident) {
      if (ident == null) throw new IllegalArgumentException("null register name");
      String s = ident.trim().toLowerCase();

      if (s.startsWith("x")) {
        try {
          int n = Integer.parseInt(s.substring(1));
          if (n < 0 || n > 31) throw new IllegalArgumentException("Register out of range: " + ident);
          return n;
        } catch (NumberFormatException e) {
          throw new IllegalArgumentException("Bad register syntax: " + ident);
        }
      }
      Integer idx = NAME_TO_INDEX.get(s);
      if (idx == null) throw new IllegalArgumentException("Unknown register: " + ident);
      return idx;
    }

    /** Pretty ABI name for a register index (e.g., 10 -> "a0"). */
    public static String prettyName(int index) {
      if (index < 0 || index > 31) throw new IllegalArgumentException("Bad index " + index);
      return INDEX_TO_ABI[index];
    }
    }
   // end class RegisterTable