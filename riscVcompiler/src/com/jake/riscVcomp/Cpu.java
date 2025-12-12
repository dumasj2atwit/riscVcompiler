
package com.jake.riscVcomp;


/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-10-23 Initial implementation
 *
 */
public final class Cpu
    {

    public int pc;
    public final int[] x = new int[32];
    public final byte[] mem;
    public final int textBase, textSize, dataBase, dataSize, entry;
    public boolean running = true;

    public Cpu(int textBase,int textSize,int dataBase,int dataSize,int totalMem,int entry){
      this.textBase=textBase; this.textSize=textSize;
      this.dataBase=dataBase; this.dataSize=dataSize;
      this.mem=new byte[totalMem];
      this.entry=entry; this.pc=entry;
    }

    }
   // end class Cpu