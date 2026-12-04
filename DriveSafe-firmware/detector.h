#ifndef DRIVESAFE_DETECTOR_H
#define DRIVESAFE_DETECTOR_H

#include "config.h"

struct DetectionResult {
  bool          f1;
  bool          f2;
  bool          f3;
  bool          confirmed;
  bool          rollover;
  uint8_t       trigger_flags;
};

class CrashDetector {
public:
  void  begin(VehicleProfile profile);
  void  setProfile(VehicleProfile profile);
  VehicleProfile profile() const { return _profile; }
  const ProfileThreshold &thresholds() const { return PROFILE_TABLE[_profile]; }

  void  computeFeatures(const SensorSample &s, float roll, float pitch,
                        float yaw, SensorFeature &f);

  bool  stageEventDetection(const SensorSample &s, const SensorFeature &f,
                            uint8_t &flags_out);

  bool  stageStillness(const SensorFeature &f, uint32_t now_ms);

  bool  stageAbnormalOrientation(const SensorFeature &f, uint32_t now_ms);

  bool  checkRolloverPersistent(const SensorFeature &f, uint32_t now_ms);

  void  resetVerification();

  float jerkThreshold()    const { return PROFILE_TABLE[_profile].j_th * JERK_THRESHOLD_SCALE; }
  float rotJerkThreshold() const { return PROFILE_TABLE[_profile].r_th * ROTJERK_THRESHOLD_SCALE; }

  static uint8_t classifySeverity(float g_peak);
  static uint8_t classifyCrashType(float ax_peak, float ay_peak,
                                   float roll_peak, float pitch_peak,
                                   bool rollover);

private:
  VehicleProfile _profile   = PROFILE_MOTOR;

  float    _hist_amag[DERIV_WINDOW_SAMPLES] = {0};
  float    _hist_gx[DERIV_WINDOW_SAMPLES]   = {0};
  float    _hist_gy[DERIV_WINDOW_SAMPLES]   = {0};
  float    _hist_gz[DERIV_WINDOW_SAMPLES]   = {0};
  uint8_t  _hist_idx        = 0;
  uint8_t  _hist_n          = 0;

  uint32_t _still_since     = 0;
  uint32_t _orient_since    = 0;
  uint32_t _rollover_since  = 0;
};

extern CrashDetector Detector;

#endif
