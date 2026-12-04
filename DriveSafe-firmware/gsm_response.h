#ifndef DRIVESAFE_GSM_RESPONSE_H
#define DRIVESAFE_GSM_RESPONSE_H

#include <string.h>

// USSD replies arrive a byte at a time. A prefix alone does not contain the quoted text.
inline bool gsmResponseComplete(const char *response, const char *token, bool fullLine) {
  const char *found = strstr(response, token);
  return found && (!fullLine || strchr(found + strlen(token), '\n'));
}

#endif
