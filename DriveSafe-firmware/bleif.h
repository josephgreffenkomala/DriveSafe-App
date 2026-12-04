#ifndef DRIVESAFE_BLEIF_H
#define DRIVESAFE_BLEIF_H

#include "config.h"

enum BleCommand : uint8_t {
  BLECMD_NONE = 0,
  BLECMD_CANCEL,
  BLECMD_TEST_SMS,
  BLECMD_RECALIBRATE,
  BLECMD_SIMULATE_CRASH,
  BLECMD_CLEAR_CONTACTS,
  BLECMD_CHECK_BALANCE
};

class DriveSafeBle {
public:
  void begin();
  void startPairing();
  void stopPairing();
  bool isAdvertising() const { return _advertising; }
  bool isConnected()   const { return _connected;   }
  String deviceName()  const { return _name;        }

  void notifyStatus(SystemState state, float speed_kmh, uint8_t battery_pct,
                    bool sensor_ok, bool gps_fix, uint8_t sat,
                    int gsm_pct, uint8_t contacts, uint32_t countdown_ms);

  void notifyEvent(const EventLog &ev, const char *maps_link, const char *phase);

  void refreshConfigValue();

  void clearEvent();

  BleCommand consumeCommand();
  String     consumeCommandArg();

private:
  String   _name;
  bool     _connected   = false;
  bool     _advertising = false;
  uint32_t _eventSeq    = 0;
};

extern DriveSafeBle Ble;

#endif
