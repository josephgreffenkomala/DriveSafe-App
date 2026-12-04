#ifndef DRIVESAFE_GSM_H
#define DRIVESAFE_GSM_H

#include "config.h"

enum GsmState : uint8_t {
  GSM_OFFLINE = 0,
  GSM_READY,
  GSM_NO_SIM,
  GSM_NO_NETWORK
};

class DriveSafeGsm {
public:
  bool     begin();
  bool     isReady()   const { return _state == GSM_READY; }
  GsmState state()     const { return _state; }
  int      rssi()      const { return _rssi; }
  int      signalPercent();

  bool     refreshStatus();

  uint16_t batteryMv() const { return _vbat_mv; }
  bool     sendSMS(const char *number, const String &text);
  bool     missedCall(const char *number,
                      uint16_t ring_ms = MISSED_CALL_DURATION_MS);

  using CancelCheck = bool (*)();
  bool     checkBalance(const char *ussd, CancelCheck cancelled = nullptr);
  const String &balanceText() const { return _balance; }
  uint32_t balanceAgeMs()     const { return _balance_ms ? (millis() - _balance_ms) : 0; }
  bool     hasBalance()       const { return _balance.length() > 0; }

  static String sanitize(const String &in, uint8_t maxLen = SMS_MAX_CHARS);

  void     printLog();

private:
  CancelCheck _cancelOperation = nullptr;
  bool operationCancelled() const { return _cancelOperation && _cancelOperation(); }

  bool     prepare(uint32_t reg_timeout_ms);
  void     logLine(const String &s);
  void     flushLog();
  String   _log;

  bool     sendAT(const char *cmd, const char *expect = "OK",
                  uint32_t timeout = GSM_AT_TIMEOUT_MS);
  bool     waitFor(const char *token, uint32_t timeout, String *capture = nullptr,
                   bool fullLine = false);
  void     flushInput();
  void     hardwareReset();

  GsmState _state = GSM_OFFLINE;
  int      _rssi  = 99;
  uint16_t _vbat_mv = 0;
  String   _balance;
  uint32_t _balance_ms = 0;
};

extern DriveSafeGsm Gsm;

#endif
