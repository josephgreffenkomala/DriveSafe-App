#include "../../DriveSafe-firmware/ble_json.h"
#include <cassert>
#include <string>

int main() {
  char escaped[80] = "prefix";
  bleJsonAppendEscaped(escaped, sizeof(escaped), "A\"B\\C\r\n");
  assert(std::string(escaped) == "prefixA\\\"B\\\\C");
  char utf8[4] = "";
  bleJsonAppendEscaped(utf8, sizeof(utf8), "éé");
  assert(std::string(utf8) == "é");
  char limited[3] = "";
  bleJsonAppendEscaped(limited, sizeof(limited), "a\"");
  assert(std::string(limited) == "a");
  char incomplete[8] = "";
  bleJsonAppendEscaped(incomplete, sizeof(incomplete), "\xF0\x9F");
  assert(std::string(incomplete).empty());
  char config[513] = "";
  const std::string head = "{\"settings\":\"" + std::string(380, 'x') + "\",\"bal\":\"";
  strcpy(config, head.c_str());
  bleJsonAppendEscaped(config, sizeof(config) - 2, std::string(120, '"').c_str());
  strcat(config, "\"}");
  assert(strlen(config) <= 512);
  assert(std::string(config).substr(strlen(config) - 2) == "\"}");
}
