#include <math.h>
#include "detector.h"

CrashDetector Detector;

void CrashDetector::begin(VehicleProfile profile) {
  setProfile(profile);
  _hist_n = 0;
  _hist_idx = 0;
  resetVerification();
}

void CrashDetector::setProfile(VehicleProfile profile) {
  if (profile >= PROFILE_COUNT) profile = PROFILE_MOTOR;
  _profile = profile;
}

void CrashDetector::resetVerification() {
  _still_since    = 0;
  _orient_since   = 0;
  _rollover_since = 0;
}

void CrashDetector::computeFeatures(const SensorSample &s, float roll,
                                    float pitch, float yaw, SensorFeature &f) {

  f.a_mag   = sqrtf(s.ax * s.ax + s.ay * s.ay + s.az * s.az);
  f.g_force = f.a_mag / GRAVITY_MS2;

  const uint8_t N = DERIV_WINDOW_SAMPLES;
  if (_hist_n >= N) {
    const uint8_t old = _hist_idx;
    const float dt = N * TS_SECONDS;
    f.jerk = fabsf(f.a_mag - _hist_amag[old]) / dt;
    const float dx = (s.gx - _hist_gx[old]) / dt;
    const float dy = (s.gy - _hist_gy[old]) / dt;
    const float dz = (s.gz - _hist_gz[old]) / dt;
    f.rot_jerk = sqrtf(dx * dx + dy * dy + dz * dz);
  } else {
    f.jerk = 0.0f;
    f.rot_jerk = 0.0f;
  }

  f.omega_mag = sqrtf(s.gx * s.gx + s.gy * s.gy + s.gz * s.gz);
  f.roll  = roll;
  f.pitch = pitch;
  f.yaw   = yaw;

  const float theta_pitch = atan2f(s.ax, sqrtf(s.ay * s.ay + s.az * s.az));

  float c = cosf(theta_pitch);
  if (fabsf(c) < 0.05f) c = 0.05f;
  f.k_slope = 1.0f / fabsf(c);
  if (f.k_slope > K_SLOPE_MAX) f.k_slope = K_SLOPE_MAX;
  if (f.k_slope < 1.0f)        f.k_slope = 1.0f;

  f.k_speed = 1.0f + BETA_SENSITIVITY * (f.omega_mag / OMEGA_REF_DPS);
  if (f.k_speed > K_SPEED_MAX) f.k_speed = K_SPEED_MAX;

  f.g_threshold = PROFILE_TABLE[_profile].g_th * f.k_slope * f.k_speed;

  _hist_amag[_hist_idx] = f.a_mag;
  _hist_gx[_hist_idx] = s.gx;
  _hist_gy[_hist_idx] = s.gy;
  _hist_gz[_hist_idx] = s.gz;
  _hist_idx = (_hist_idx + 1) % N;
  if (_hist_n < N) _hist_n++;
}

bool CrashDetector::stageEventDetection(const SensorSample &s,
                                        const SensorFeature &f,
                                        uint8_t &flags_out) {
  uint8_t flags = 0;

  if (f.g_force  > f.g_threshold)     flags |= TRIG_G;
  if (f.jerk     > jerkThreshold())   flags |= TRIG_J;
  if (f.rot_jerk > rotJerkThreshold())flags |= TRIG_R;

  if (fabsf(s.ax) > SHOCK_AXIS_TH_MS2 && fabsf(s.ay) > SHOCK_AXIS_TH_MS2)
    flags |= TRIG_SHOCK;

  flags_out = flags;
#if REQUIRE_IMPACT_TRIGGER

  return (flags & (TRIG_G | TRIG_SHOCK)) != 0;
#else
  return flags != 0;
#endif
}

bool CrashDetector::stageStillness(const SensorFeature &f, uint32_t now_ms) {
  const bool still_now = (fabsf(f.g_force - 1.0f) < STILL_G_TOLERANCE) &&
                         (f.omega_mag < STILL_GYRO_TH_DPS);

  if (!still_now) { _still_since = 0; return false; }
  if (_still_since == 0) { _still_since = now_ms; return false; }
  return (now_ms - _still_since) >= VERIFY_STILL_MS;
}

bool CrashDetector::stageAbnormalOrientation(const SensorFeature &f,
                                             uint32_t now_ms) {
  const bool abnormal = (fabsf(f.roll)  >  ROLL_ANGLE_TH_DEG) ||
                        (fabsf(f.pitch) >= PITCH_ANGLE_TH_DEG);

  if (!abnormal) { _orient_since = 0; return false; }
  if (_orient_since == 0) { _orient_since = now_ms; return false; }
  return (now_ms - _orient_since) >= VERIFY_ORIENT_MS;
}

bool CrashDetector::checkRolloverPersistent(const SensorFeature &f,
                                            uint32_t now_ms) {

  const bool tilted = (fabsf(f.roll)  > OVERTURN_TH_DEG) ||
                      (fabsf(f.pitch) > OVERTURN_TH_DEG);

  if (!tilted) { _rollover_since = 0; return false; }
  if (_rollover_since == 0) { _rollover_since = now_ms; return false; }
  return (now_ms - _rollover_since) >= ROLLOVER_PERSIST_MS;
}

uint8_t CrashDetector::classifySeverity(float g_peak) {
  if (g_peak < 4.0f) return SEVERITY_MINOR;
  if (g_peak < 7.0f) return SEVERITY_MODERATE;
  return SEVERITY_SEVERE;
}

uint8_t CrashDetector::classifyCrashType(float ax_peak, float ay_peak,
                                         float roll_peak, float pitch_peak,
                                         bool rollover) {
  if (rollover) return CRASH_ROLLOVER;

  if (fabsf(roll_peak) > ROLL_ANGLE_TH_DEG ||
      fabsf(pitch_peak) > ROLL_ANGLE_TH_DEG)
    return CRASH_FALL;

  if (fabsf(ax_peak) > fabsf(ay_peak))
    return (ax_peak < 0) ? CRASH_FRONTAL : CRASH_REAR;

  return CRASH_SIDE;
}
