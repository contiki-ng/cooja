/*
 * Copyright (c) 2026, Hannes Weisbach
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 * 1. Redistributions of source code must retain the above copyright
 *    notice, this list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright
 *    notice, this list of conditions and the following disclaimer in the
 *    documentation and/or other materials provided with the distribution.
 *
 * 3. Neither the name of the copyright holder nor the names of its
 *    contributors may be used to endorse or promote products derived
 *    from this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * ``AS IS'' AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT
 * LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS
 * FOR A PARTICULAR PURPOSE ARE DISCLAIMED.  IN NO EVENT SHALL THE
 * COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT,
 * INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
 * SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION)
 * HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT,
 * STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED
 * OF THE POSSIBILITY OF SUCH DAMAGE.
 */

package se.sics.mspsim.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ELFTest {
  /*
   * The .data and .bss segment of firmware/z1/blink.z1 (msp430-elf-readelf -l):
   *
   *   Type  Offset    VirtAddr   PhysAddr   FileSiz  MemSiz
   *   LOAD  0x005090  0x00001100 0x000080fc 0x00096  0x00b78
   *
   * .data: 0x96 bytes, stored in flash at 0x80fc, copied to RAM at 0x1100 by
   * the startup code. .bss: the other 0xae2 bytes in RAM from 0x1196, which
   * the startup code clears.
   */
  private static final String FIRMWARE = "firmware/z1/blink.z1";
  private static final int FILE_OFFSET = 0x5090;
  private static final int LOAD_ADDRESS = 0x80fc;
  private static final int RUN_ADDRESS = 0x1100;
  private static final int FILE_SIZE = 0x96;
  private static final int MEMORY_SIZE = 0xb78;
  /** A value that the loader never writes. */
  private static final int UNTOUCHED = 0x1234;

  @Test
  void writesOnlyTheFileBytesAtTheLoadAddress() throws IOException {
    ELF elf = ELF.readELF(FIRMWARE);
    var memory = new int[0x20000];
    Arrays.fill(memory, UNTOUCHED);
    elf.loadPrograms(memory);

    // The .data image in flash: the bytes of the file.
    byte[] file = Files.readAllBytes(Path.of(FIRMWARE));
    for (int i = 0; i < FILE_SIZE; i++) {
      assertEquals(file[FILE_OFFSET + i] & 0xff, memory[LOAD_ADDRESS + i],
          "flash at " + Integer.toHexString(LOAD_ADDRESS + i));
    }
    // The flash after the .data image: not written, as by a programmer.
    for (int address = LOAD_ADDRESS + FILE_SIZE; address < LOAD_ADDRESS + MEMORY_SIZE; address++) {
      assertEquals(UNTOUCHED, memory[address], "flash at " + Integer.toHexString(address));
    }
    // RAM: .data and .bss are the startup code's job.
    for (int address = RUN_ADDRESS; address < RUN_ADDRESS + MEMORY_SIZE; address++) {
      assertEquals(UNTOUCHED, memory[address], "RAM at " + Integer.toHexString(address));
    }
  }

  @Test
  void loadsIntoZeroedMemoryAsBefore() throws IOException {
    int[] memory = ELF.readELF(FIRMWARE).loadPrograms(0x20000);
    assertEquals(0x20000, memory.length);
    assertEquals(0, memory[LOAD_ADDRESS + FILE_SIZE]);
    assertEquals(0, memory[RUN_ADDRESS + FILE_SIZE]);
  }
}
