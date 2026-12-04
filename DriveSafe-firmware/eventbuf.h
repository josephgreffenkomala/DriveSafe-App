#ifndef DRIVESAFE_EVENTBUF_H
#define DRIVESAFE_EVENTBUF_H

#include "config.h"

class EventBuffer {
public:
  void  begin();

  void  push(const SensorSample &s);

  void  armPostCapture();

  void  release();

  bool  postCaptureDone()  const { return _postCount >= POST_SAMPLES; }
  bool  isCapturing()      const { return _capturing; }
  uint16_t preCount()      const { return _preCount;  }
  uint16_t postCount()     const { return _postCount; }

  bool  at(uint16_t index, SensorSample &out) const;
  uint16_t totalSamples() const { return _preCount + _postCount; }

  static uint32_t memoryBytes() { return (uint32_t)TOTAL_SAMPLES * sizeof(SensorSample); }

private:
  SensorSample _pre[PRE_SAMPLES];
  SensorSample _post[POST_SAMPLES];
  uint16_t _preHead   = 0;
  uint16_t _preCount  = 0;
  uint16_t _postCount = 0;
  bool     _capturing = false;
};

extern EventBuffer EvBuf;

#endif
