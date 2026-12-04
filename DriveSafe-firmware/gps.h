#ifndef DRIVESAFE_GPS_H
#define DRIVESAFE_GPS_H

#include "config.h"

struct GpsFix {
  double   lat       = 0;
  double   lon       = 0;
  float    speed_kmh = 0;
  float    hdop      = 99.9f;
  uint8_t  satellites= 0;
  uint32_t epoch     = 0;
  bool     valid     = false;
  uint32_t age_ms    = 0;
};

class DriveSafeGps {
public:
  void begin();
  void poll();

  bool   hasFix()      const { return _live.valid; }
  bool   hasAnyFix()   const { return _last.valid; }
  GpsFix current()     const { return _live; }
  GpsFix lastKnown()   const { return _last; }

  float  speedKmh()    const { return _live.valid ? _live.speed_kmh : 0.0f; }
  uint8_t satellites() const { return _live.satellites; }
  uint32_t epochNow();

  String mapsLink();
  String coordString();

private:
  GpsFix _live;
  GpsFix _last;
  uint32_t _lastFixMs = 0;
};

extern DriveSafeGps Gps;

#endif
