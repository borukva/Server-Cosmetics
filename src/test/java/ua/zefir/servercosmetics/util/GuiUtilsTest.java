package ua.zefir.servercosmetics.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GuiUtilsTest {
  @ParameterizedTest
  @CsvSource({"3,1,4,0", "3,0,4,0", "3,8,4,1", "3,9,4,2", "1,9,4,1", "-1,9,4,0", "3,9,0,0"})
  void clampsPageToCurrentResultCount(int current, int count, int size, int expected) {
    assertEquals(expected, GuiUtils.clampPage(current, count, size));
  }
}
