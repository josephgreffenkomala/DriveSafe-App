#ifndef DRIVESAFE_STORAGE_H
#define DRIVESAFE_STORAGE_H

#include "config.h"
#include "eventbuf.h"

struct EmergencyContact {
  char    name[CONTACT_NAME_LEN];
  char    number[CONTACT_NUMBER_LEN];
  uint8_t priority;
  bool    active;
};

struct DeviceConfig {
  char             owner[OWNER_NAME_LEN];
  uint8_t          profile;
  uint16_t         countdown_s;
  uint8_t          contact_count;
  EmergencyContact contacts[MAX_CONTACTS];
};

class DriveSafeStorage {
public:
  bool begin();

  DeviceConfig &config() { return _cfg; }
  bool save();
  bool load();
  void loadDefaults();

  bool addContact(const char *name, const char *number, uint8_t priority);
  bool removeContact(uint8_t index);
  void clearContacts();
  int8_t primaryContactIndex() const;
  uint8_t contactCount() const { return _cfg.contact_count; }
  const EmergencyContact *contact(uint8_t i) const;

  bool setProfileByName(const char *name);
  const char *profileName() const;

  bool saveCalib(const uint8_t *buf22);
  bool loadCalib(uint8_t *buf22);
  bool hasCalib();

  bool persistEvent(const EventLog &ev, const EventBuffer &buf);
  uint16_t storedEventCount();
  bool lastEvent(EventLog &ev);

  static uint32_t contactMemoryBytes() { return MAX_CONTACTS * CONTACT_NUMBER_LEN; }

private:
  DeviceConfig _cfg;
  bool _fsReady = false;
};

extern DriveSafeStorage Store;

#endif
