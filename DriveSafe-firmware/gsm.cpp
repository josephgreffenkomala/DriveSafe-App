#include <LittleFS.h>
#include <stdlib.h>
#include "gsm.h"
#include "gsm_response.h"

DriveSafeGsm Gsm;

#define GSM_LOG_FILE      "/gsm.log"
#define GSM_LOG_MAX_BYTES 6000
#define GSM_REG_WAIT_MS   30000
#define GSM_CMGS_WAIT_MS  60000

static HardwareSerial GsmSerial(2);

void DriveSafeGsm::flushInput() {
  while (GsmSerial.available()) GsmSerial.read();
}

void DriveSafeGsm::hardwareReset() {
#if (PIN_GSM_RST >= 0)
  pinMode(PIN_GSM_RST, OUTPUT);
  digitalWrite(PIN_GSM_RST, LOW);
  delay(120);
  digitalWrite(PIN_GSM_RST, HIGH);
  delay(2500);
#endif
}

bool DriveSafeGsm::waitFor(const char *token, uint32_t timeout, String *capture, bool fullLine) {
  const uint32_t t0 = millis();
  String buf;
  buf.reserve(128);

  while (millis() - t0 < timeout) {
    if (operationCancelled()) return false;
    while (GsmSerial.available()) {
      char c = (char)GsmSerial.read();
      buf += c;
      const size_t limit = fullLine ? 1024 : 400;
      if (buf.length() > limit) buf.remove(0, limit / 2);
      if (gsmResponseComplete(buf.c_str(), token, fullLine)) {
        if (capture) *capture = buf;
        return true;
      }
      if (buf.indexOf("ERROR") >= 0) {
        if (capture) *capture = buf;
        return false;
      }
    }
    vTaskDelay(pdMS_TO_TICKS(5));
  }
  if (capture) *capture = buf;
  return false;
}

bool DriveSafeGsm::sendAT(const char *cmd, const char *expect, uint32_t timeout) {
  flushInput();
  GsmSerial.print(cmd);
  GsmSerial.print("\r\n");
  return waitFor(expect, timeout);
}

bool DriveSafeGsm::begin() {
  GsmSerial.setRxBufferSize(512);
  GsmSerial.begin(GSM_BAUD, SERIAL_8N1, PIN_GSM_RX, PIN_GSM_TX);
  Serial.printf("[GSM] UART2 aktif pada RX=%d TX=%d @%lu bps\n",
                PIN_GSM_RX, PIN_GSM_TX, (unsigned long)GSM_BAUD);

  hardwareReset();

  bool alive = false;
  const uint32_t t0 = millis();
  while (millis() - t0 < GSM_BOOT_TIMEOUT_MS) {
    if (sendAT("AT", "OK", 1200)) { alive = true; break; }
    delay(400);
  }

  if (!alive) {
    Serial.println(F("[GSM] Modul tidak merespons. Periksa catu daya 4V/2A "
                     "dan kapasitor bulk (Bab 7.3)."));
    _state = GSM_OFFLINE;
    return false;
  }

  sendAT("ATE0");
  sendAT("AT+CMEE=1");
  sendAT("AT+CMGF=1");
  sendAT("AT+CSCS=\"GSM\"");
  sendAT("AT+CNMI=2,0,0,0,0");

  if (!sendAT("AT+CPIN?", "READY", 5000)) {
    Serial.println(F("[GSM] Kartu SIM tidak terbaca"));
    _state = GSM_NO_SIM;
    return false;
  }

  refreshStatus();
  Serial.printf("[GSM] Status=%d  RSSI=%d (%d%%)\n", _state, _rssi, signalPercent());
  return _state == GSM_READY;
}

bool DriveSafeGsm::refreshStatus() {
  String resp;

  flushInput();
  GsmSerial.print("AT+CSQ\r\n");
  if (waitFor("OK", 2000, &resp)) {
    int p = resp.indexOf("+CSQ:");
    if (p >= 0) _rssi = resp.substring(p + 5, resp.indexOf(',', p)).toInt();
  }

  flushInput();
  GsmSerial.print("AT+CREG?\r\n");
  bool registered = false;
  if (waitFor("OK", 3000, &resp)) {
    int p = resp.indexOf("+CREG:");
    if (p >= 0) {
      int comma = resp.indexOf(',', p);
      int stat  = resp.substring(comma + 1, comma + 2).toInt();
      registered = (stat == 1 || stat == 5);
    }
  }

  flushInput();
  GsmSerial.print("AT+CBC\r\n");
  if (waitFor("OK", 2000, &resp)) {
    int p = resp.indexOf("+CBC:");
    if (p >= 0) {
      int c2 = resp.indexOf(',', resp.indexOf(',', p) + 1);
      if (c2 > 0) {
        int mv = resp.substring(c2 + 1).toInt();
        if (mv > 2500 && mv < 5000) _vbat_mv = (uint16_t)mv;
      }
    }
  }

  _state = registered ? GSM_READY : GSM_NO_NETWORK;
  return registered;
}

int DriveSafeGsm::signalPercent() {
  if (_rssi >= 99 || _rssi < 0) return 0;
  int pct = (_rssi * 100) / 31;
  return pct > 100 ? 100 : pct;
}

String DriveSafeGsm::sanitize(const String &in, uint8_t maxLen) {
  String out;
  out.reserve(in.length() + 1);

  for (size_t i = 0; i < in.length(); i++) {
    char c = in[i];
    if (c == '\r') continue;
    if (c == '\n') { out += '\n'; continue; }
    if ((uint8_t)c < 32 || (uint8_t)c > 126) { out += ' '; continue; }

    if (c == '[' || c == ']' || c == '{' || c == '}' ||
        c == '\\'|| c == '^' || c == '~' || c == '|') { out += '-'; continue; }
    out += c;
  }

  if (out.length() > maxLen) out = out.substring(0, maxLen);
  return out;
}

void DriveSafeGsm::logLine(const String &s) {
  String line = String(millis() / 1000) + "s " + s;
  line.replace("\r", "");
  line.replace("\n", " | ");
  Serial.println("[GSM] " + line);
  _log += line + "\n";
}

void DriveSafeGsm::flushLog() {
  if (_log.isEmpty()) return;
  File f = LittleFS.open(GSM_LOG_FILE, "r");
  const size_t size = f ? f.size() : 0;
  if (f) f.close();
  if (size > GSM_LOG_MAX_BYTES) LittleFS.remove(GSM_LOG_FILE);
  f = LittleFS.open(GSM_LOG_FILE, "a");
  if (f) {
    f.print(_log);
    f.close();
  }
  _log = "";
}

void DriveSafeGsm::printLog() {
  File f = LittleFS.open(GSM_LOG_FILE, "r");
  if (!f) {
    Serial.println(F("(log GSM kosong)"));
    return;
  }
  Serial.println(F("----- log GSM (lama -> baru) -----"));
  while (f.available()) Serial.write(f.read());
  f.close();
  Serial.println(F("----------------------------------"));
}

bool DriveSafeGsm::prepare(uint32_t reg_timeout_ms) {
  bool alive = false;
  for (uint8_t i = 0; i < 8 && !alive; i++) {
    if (operationCancelled()) return false;
    alive = sendAT("AT", "OK", 1000);
    if (!alive) delay(500);
  }
  if (!alive) {
    _state = GSM_OFFLINE;
    logLine("modul tidak menjawab AT");
    return false;
  }

  sendAT("ATE0");
  sendAT("AT+CMEE=2");
  sendAT("AT+CMGF=1");
  sendAT("AT+CSCS=\"GSM\"");

  String resp;
  flushInput();
  GsmSerial.print("AT+CPIN?\r\n");
  if (!waitFor("READY", 5000, &resp)) {
    _state = GSM_NO_SIM;
    logLine("SIM tidak siap: " + resp);
    return false;
  }

  const uint32_t t0 = millis();
  while (!refreshStatus()) {
    if (operationCancelled()) return false;
    if (millis() - t0 >= reg_timeout_ms) {
      logLine("belum terdaftar ke jaringan, sinyal " + String(_rssi));
      return false;
    }
    vTaskDelay(pdMS_TO_TICKS(2000));
  }
  logLine("siap, sinyal " + String(_rssi) + "/31, baterai " + String(_vbat_mv) + " mV");
  return true;
}

static String decodeUcs2Hex(const String &hex) {
  if (hex.length() < 4 || hex.length() % 4) return hex;
  for (uint16_t i = 0; i < hex.length(); i++) {
    const char c = hex[i];
    const bool isHex = (c >= '0' && c <= '9') || (c >= 'A' && c <= 'F') ||
                       (c >= 'a' && c <= 'f');
    if (!isHex) return hex;
  }
  String out;
  out.reserve(hex.length() / 4 + 1);
  for (uint16_t i = 0; i + 3 < hex.length(); i += 4) {
    const uint16_t cp = (uint16_t)strtoul(hex.substring(i, i + 4).c_str(), nullptr, 16);
    if (cp == 0) break;
    if (cp < 0x80)        out += (char)cp;
    else if (cp < 0x800)  { out += (char)(0xC0 | (cp >> 6));  out += (char)(0x80 | (cp & 0x3F)); }
    else                  { out += (char)(0xE0 | (cp >> 12)); out += (char)(0x80 | ((cp >> 6) & 0x3F));
                            out += (char)(0x80 | (cp & 0x3F)); }
  }
  return out.length() ? out : hex;
}

bool DriveSafeGsm::checkBalance(const char *ussd, CancelCheck cancelled) {
  if (!ussd || !*ussd) return false;
  _cancelOperation = cancelled;
  struct CancelGuard {
    CancelCheck &callback;
    ~CancelGuard() {
      if (callback && callback()) GsmSerial.print("AT+CUSD=2\r\n");
      callback = nullptr;
    }
  } guard{_cancelOperation};

  if (!prepare(GSM_REG_WAIT_MS)) {
    logLine("cek pulsa dibatalkan, modul belum siap");
    return false;
  }

  flushInput();
  GsmSerial.print("AT+CUSD=1,\"");
  GsmSerial.print(ussd);
  GsmSerial.print("\",15\r\n");

  String resp;
  if (!waitFor("+CUSD:", GSM_USSD_TIMEOUT_MS, &resp, true)) {
    logLine(String("cek pulsa gagal: ") + resp);
    return false;
  }

  const int q1 = resp.indexOf('"');
  const int q2 = (q1 >= 0) ? resp.indexOf('"', q1 + 1) : -1;
  if (q1 < 0 || q2 < 0) {
    logLine("balasan USSD tanpa teks");
    return false;
  }

  String text = resp.substring(q1 + 1, q2);
  text = decodeUcs2Hex(text);
  text.replace('\r', ' ');
  text.replace('\n', ' ');
  text.trim();

  if (text.length() > BALANCE_TEXT_MAX) text = text.substring(0, BALANCE_TEXT_MAX);

  _balance    = text;
  _balance_ms = millis();
  logLine("pulsa: " + text);
  return true;
}

bool DriveSafeGsm::sendSMS(const char *number, const String &text) {
  if (!number || strlen(number) < 8) return false;

  const String body = sanitize(text);
  logLine(String("kirim SMS ke ") + number);
  bool sent = false;

  for (uint8_t attempt = 0; attempt <= SMS_MAX_RETRY && !sent; attempt++) {
    if (attempt > 0) logLine("percobaan ulang ke-" + String(attempt));

    if (!prepare(attempt == 0 ? GSM_REG_WAIT_MS : GSM_REG_WAIT_MS / 2)) continue;

    flushInput();
    GsmSerial.print("AT+CMGS=\"");
    GsmSerial.print(number);
    GsmSerial.print("\"\r");

    String resp;
    if (!waitFor(">", 6000, &resp)) {
      logLine("prompt '>' tidak muncul: " + resp);
      GsmSerial.write(27);
      delay(500);
      continue;
    }

    GsmSerial.print(body);
    GsmSerial.write(26);

    if (waitFor("+CMGS:", GSM_CMGS_WAIT_MS, &resp)) {
      logLine("SMS TERKIRIM (" + String(body.length()) + " karakter)");
      sent = true;
    } else {
      logLine("SMS gagal: " + (resp.length() ? resp : String("tidak ada jawaban")));
    }
  }

  if (!sent) logLine("SMS ke " + String(number) + " GAGAL setelah semua percobaan");
  flushLog();
  return sent;
}

bool DriveSafeGsm::missedCall(const char *number, uint16_t ring_ms) {
  if (!number || strlen(number) < 8) return false;

  char cmd[32];
  snprintf(cmd, sizeof(cmd), "ATD%s;", number);

  flushInput();
  GsmSerial.print(cmd);
  GsmSerial.print("\r\n");

  String resp;
  if (!waitFor("OK", 8000, &resp)) {
    logLine(String("missed call ke ") + number + " gagal: " + resp);
    sendAT("ATH");
    flushLog();
    return false;
  }

  logLine(String("missed call ke ") + number + " " + String(ring_ms) + " ms");
  vTaskDelay(pdMS_TO_TICKS(ring_ms));
  sendAT("ATH");
  flushLog();
  return true;
}
