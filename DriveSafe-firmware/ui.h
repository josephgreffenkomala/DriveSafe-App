#ifndef DRIVESAFE_UI_H
#define DRIVESAFE_UI_H

#include "config.h"

enum BuzzPattern : uint8_t {
  BUZZ_OFF = 0,
  BUZZ_BOOT,
  BUZZ_VERIFY,
  BUZZ_COUNTDOWN,
  BUZZ_ALERT,
  BUZZ_CANCEL,
  BUZZ_ERROR,
  BUZZ_PAIRING
};

enum ButtonEvent : uint8_t {
  BTN_NONE = 0,
  BTN_SHORT,
  BTN_LONG
};

class DriveSafeUi {
public:
  void begin();

  void tick(SystemState state, uint32_t countdown_remaining_ms);

  void setBuzzer(BuzzPattern p);
  BuzzPattern buzzer() const { return _pattern; }

  ButtonEvent consumeButtonEvent();

private:
  void updateBuzzer(uint32_t countdown_remaining_ms);
  void updateLed(SystemState state);

  BuzzPattern _pattern     = BUZZ_OFF;
  uint32_t    _patternT0   = 0;
  uint8_t     _step        = 0;
  bool        _buzzOn      = false;

  uint32_t    _ledT0       = 0;
  bool        _ledOn       = false;
};

extern DriveSafeUi Ui;

#endif
