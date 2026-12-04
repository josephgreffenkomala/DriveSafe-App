#ifndef DRIVESAFE_BLE_JSON_H
#define DRIVESAFE_BLE_JSON_H

#include <stddef.h>
#include <string.h>

// Append JSON string content without splitting an escape or a UTF-8 character.
inline void bleJsonAppendEscaped(char *dst, size_t cap, const char *src) {
  size_t len = strlen(dst);
  for (const unsigned char *p = (const unsigned char *)src; *p;) {
    if (*p < 0x20) { ++p; continue; }
    const bool escape = *p == '"' || *p == '\\';
    size_t width = *p < 0x80 ? 1 : (*p & 0xE0) == 0xC0 ? 2 :
                   (*p & 0xF0) == 0xE0 ? 3 : (*p & 0xF8) == 0xF0 ? 4 : 0;
    if (!width) break;
    for (size_t i = 1; i < width; ++i)
      if (!p[i] || (p[i] & 0xC0) != 0x80) { dst[len] = '\0'; return; }
    if (len + width + (escape ? 1 : 0) >= cap) break;
    if (escape) dst[len++] = '\\';
    for (size_t i = 0; i < width; ++i) dst[len++] = (char)*p++;
  }
  dst[len] = '\0';
}

#endif
