#ifndef DRIVESAFE_CONFIG_H
#define DRIVESAFE_CONFIG_H

#include <Arduino.h>

#define FW_NAME                 "DriveSafe"
#define FW_VERSION              "1.2.1"

#define PIN_I2C_SDA             21
#define PIN_I2C_SCL             22
#define I2C_CLOCK_HZ            400000UL
#define BNO055_I2C_ADDR         0x28

#define PIN_GPS_RX              16
#define PIN_GPS_TX              17
#define GPS_BAUD                9600UL

#define PIN_GSM_RX              26
#define PIN_GSM_TX              27
#define PIN_GSM_RST             -1
#define GSM_BAUD                9600UL

#define PIN_BUZZER              25
#define PIN_BUTTON              4
#define PIN_LED_STATUS          2

#define PIN_VBAT_ADC            34
#define VBAT_DIVIDER_RATIO      2.0f
#define VBAT_ADC_REF            3.30f
#define VBAT_FULL               4.20f
#define VBAT_EMPTY              3.20f

#define SAMPLE_RATE_HZ          100.0f
#define SAMPLE_PERIOD_MS        10
#define TS_SECONDS              (1.0f / SAMPLE_RATE_HZ)
#define GRAVITY_MS2             9.81f

#define SENSOR_MODE_NDOF        0
#define SENSOR_MODE_AMG         1
#define SENSOR_MODE             SENSOR_MODE_AMG

#define LPF_ACC_BW_HZ           62.5f
#define LPF_GYR_BW_HZ           116.0f
#define LPF_TYPICAL_DELAY_MS    8.0f

#define COMP_FILTER_ALPHA       0.98f

enum VehicleProfile : uint8_t {
  PROFILE_SEPEDA = 0,
  PROFILE_MOTOR  = 1,
  PROFILE_MOBIL  = 2,
  PROFILE_COUNT  = 3
};

struct ProfileThreshold {
  const char *name;
  float g_th;
  float r_th;
  float j_th;
};

static const ProfileThreshold PROFILE_TABLE[PROFILE_COUNT] = {

  { "sepeda",  2.0f,   600.0f,  30.0f },
  { "motor",   3.2f,   800.0f,  40.0f },
  { "mobil",   4.5f,   500.0f,  50.0f }
};

#define DERIV_WINDOW_SAMPLES    5

#define REQUIRE_IMPACT_TRIGGER  1

#define JERK_THRESHOLD_SCALE    1.0f
#define ROTJERK_THRESHOLD_SCALE 1.0f

#define BETA_SENSITIVITY        0.15f
#define OMEGA_REF_DPS           100.0f
#define K_SLOPE_MAX             2.00f
#define K_SPEED_MAX             2.00f

#define SHOCK_AXIS_TH_MS2       12.0f
#define ROLL_ANGLE_TH_DEG       60.0f
#define PITCH_ANGLE_TH_DEG      90.0f
#define OVERTURN_TH_DEG         60.0f
#define ROLLOVER_PERSIST_MS     1500

#define STILL_G_TOLERANCE       0.15f
#define STILL_GYRO_TH_DPS       20.0f

#define VERIFY_STILL_MS         3000
#define VERIFY_ORIENT_MS        2000
#define VERIFY_WINDOW_MS        5000

#define SPARE_OBSERVE_MS        10000
#define SPARE_CANCEL_MS         15000
#define SPARE_FINALIZE_MS       5000
#define SPARE_TOTAL_MS          (SPARE_OBSERVE_MS + SPARE_CANCEL_MS + SPARE_FINALIZE_MS)

#define CANCEL_WINDOW_MIN_MS    3000
#define CANCEL_WINDOW_MAX_MS    30000

#define COOLDOWN_MS             20000
#define BUTTON_DEBOUNCE_MS      60
#define BUTTON_LONGPRESS_MS     2000

#define PRE_IMPACT_SECONDS      10
#define POST_IMPACT_SECONDS     5
#define PRE_SAMPLES             ((int)(PRE_IMPACT_SECONDS  * SAMPLE_RATE_HZ))
#define POST_SAMPLES            ((int)(POST_IMPACT_SECONDS * SAMPLE_RATE_HZ))
#define TOTAL_SAMPLES           (PRE_SAMPLES + POST_SAMPLES)

#define ENABLE_FLASH_LOG        1
#define MAX_FLASH_EVENTS        5

#define MAX_CONTACTS            5
#define CONTACT_NAME_LEN        16
#define CONTACT_NUMBER_LEN      16
#define OWNER_NAME_LEN          20
#define NVS_NAMESPACE           "drivesafe"

#define SMS_MAX_CHARS           160
#define SMS_MAX_RETRY           2
#define GSM_AT_TIMEOUT_MS       3000
#define GSM_SMS_TIMEOUT_MS      15000
#define MISSED_CALL_DURATION_MS 15000
#define GSM_BOOT_TIMEOUT_MS     10000
#define GSM_USSD_TIMEOUT_MS     20000
#define BALANCE_TEXT_MAX        120

#define BLE_DEVICE_PREFIX       "DriveSafe-"
#define BLE_SVC_UUID            "4f1a0000-9c1e-4a2b-8d33-7b21c0de5afe"
#define BLE_CHR_CONFIG_UUID     "4f1a0001-9c1e-4a2b-8d33-7b21c0de5afe"
#define BLE_CHR_STATUS_UUID     "4f1a0002-9c1e-4a2b-8d33-7b21c0de5afe"
#define BLE_CHR_EVENT_UUID      "4f1a0003-9c1e-4a2b-8d33-7b21c0de5afe"
#define BLE_CHR_CMD_UUID        "4f1a0004-9c1e-4a2b-8d33-7b21c0de5afe"
#define BLE_STATUS_PERIOD_MS    1000
#define BLE_RX_BUFFER_LEN       768
#define BLE_CONFIG_JSON_LEN     513 // 512-byte GATT value + NUL

struct SensorSample {
  float ax, ay, az;
  float gx, gy, gz;
};

struct SensorFeature {
  float g_force;
  float a_mag;
  float jerk;
  float rot_jerk;
  float omega_mag;
  float roll;
  float pitch;
  float yaw;
  float g_threshold;
  float k_slope;
  float k_speed;
};

enum CrashSeverity : uint8_t {
  SEVERITY_MINOR    = 0,
  SEVERITY_MODERATE = 1,
  SEVERITY_SEVERE   = 2
};

enum CrashType : uint8_t {
  CRASH_UNKNOWN   = 0,
  CRASH_FRONTAL   = 1,
  CRASH_REAR      = 2,
  CRASH_SIDE      = 3,
  CRASH_FALL      = 4,
  CRASH_ROLLOVER  = 5
};

struct EventLog {
  uint32_t timestamp;
  float    g_peak;
  float    j_peak;
  float    r_peak;
  float    lat;
  float    lon;
  float    roll_peak;
  float    pitch_peak;
  uint8_t  severity;
  uint8_t  crash_type;
  uint8_t  profile;
  uint8_t  trigger_flags;
};

#define TRIG_G        0x01
#define TRIG_J        0x02
#define TRIG_R        0x04
#define TRIG_SHOCK    0x08
#define TRIG_ROLLOVER 0x10

enum SystemState : uint8_t {
  ST_BOOT = 0,
  ST_CALIBRATING,
  ST_MONITORING,
  ST_VERIFYING,
  ST_COUNTDOWN,
  ST_ALERTING,
  ST_CANCELLED,
  ST_COOLDOWN,
  ST_PAIRING
};

const char *stateName(SystemState s);
const char *severityName(uint8_t s);
const char *crashTypeName(uint8_t t);

#endif
