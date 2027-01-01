package com.farmsight.common.logging;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class SensitiveDataTest {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '`',
      value = {
        "password=letmein                      | password=***",
        "Password: letmein, user 5             | Password: ***, user 5",
        "passwordHash=abc123                   | passwordHash=***",
        "{\"accountNumber\":\"1234\",\"a\":1}  | {\"accountNumber\":***,\"a\":1}",
        "Account[accountNumber=1234, bank=X]   | Account[accountNumber=***, bank=X]",
        "account_number=1234                   | account_number=***",
        "Authorization: Bearer abc.def         | Authorization: ***",
        "resetCode=493021                      | resetCode=***",
        "sent eyJhbGci.eyJzdWIi.c2ln to user   | sent *** to user",
        "mail to karim.uddin@example.com       | mail to k***@example.com",
        "call 01712345678                      | call ***",
        "call +8801712345678 now               | call *** now",
        "paid to 1234567890123                 | paid to ***",
      })
  void hidesPrivateValues(String text, String expected) {
    assertThat(SensitiveData.mask(text)).isEqualTo(expected);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "Withdrawal of 50000.00 BDT approved",
        "Published event 01234567-0123-4123-8123-012345678901 to capital.postings.v1",
        "Password reset requested",
        "at com.farmsight.capital.LedgerService.post(LedgerService.java:42)",
        "2026-12-31T22:01:45.123Z"
      })
  void leavesOrdinaryTextAlone(String text) {
    assertThat(SensitiveData.mask(text)).isEqualTo(text);
  }

  @Test
  void staysFastOnLongText() {
    var text = "a".repeat(200_000);
    var start = System.nanoTime();
    assertThat(SensitiveData.mask(text)).isEqualTo(text);
    assertThat(System.nanoTime() - start).isLessThan(2_000_000_000L);
  }
}
