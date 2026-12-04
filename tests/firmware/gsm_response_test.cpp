#include "../../DriveSafe-firmware/gsm_response.h"
#include <cassert>
#include <string>

int main() {
  const std::string reply = "\r\nOK\r\n+CUSD: 0,\"Pulsa Rp 10000\",15\r\n";
  // UART fragmentation: no prefix of a complete reply may count as a full USSD line.
  for (size_t length = 0; length < reply.size(); ++length) {
    assert(!gsmResponseComplete(reply.substr(0, length).c_str(), "+CUSD:", true));
  }
  assert(gsmResponseComplete(reply.c_str(), "+CUSD:", true));
  assert(!gsmResponseComplete("OK\r\n", "+CUSD:", true));
  assert(gsmResponseComplete("\r\n> ", ">", false));
  assert(gsmResponseComplete("\r\n+CMGS:", "+CMGS:", false));
}
