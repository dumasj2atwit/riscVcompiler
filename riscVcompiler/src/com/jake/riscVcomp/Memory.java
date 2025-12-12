
package com.jake.riscVcomp;


/**
 * 
 * 
 * @author Jake Dumas
 * @version 1.0.0 2025-10-23 Initial implementation
 *
 */
public class Memory
    {

    public static int u8(byte[] m,int a){ return m[a]&0xFF; }
    public static int s8(byte[] m,int a){ return (byte)m[a]; }
    public static int u32(byte[] m,int a){ return (m[a]&0xFF)|((m[a+1]&0xFF)<<8)|((m[a+2]&0xFF)<<16)|((m[a+3]&0xFF)<<24); }
    public static void w8 (byte[] m,int a,int v){ m[a]=(byte)v; }
    public static void w32(byte[] m,int a,int v){ w8(m,a,v); w8(m,a+1,v>>>8); w8(m,a+2,v>>>16); w8(m,a+3,v>>>24); }

    }
   // end class Memory