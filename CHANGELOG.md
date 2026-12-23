# Changelog

The changes to `com.realtimeregister:realtimeregister-kotlin` per release, newest first.

## 0.1.1 - 2026-12-23 (API 2.18.1)

### API changes

#### API 2.18.1 - 2026-12-23

- Added: optional `processId` field to the `ObjectExists` error, the id of the conflicting process when the existing object is a process of the same customer.
- Added: `showRdapReseller` field to the [Registry account response](https://realtimeregister.com/docs/api/providers/getRegistryAccount/) and as a filter and order field of [List registry accounts](https://realtimeregister.com/docs/api/providers/listRegistryAccounts/), whether or not the reseller is shown in RDAP responses.

### Changes in this client

- Spec fixes: `period` of a domain transfer can be 0, validating a contact takes `verifications`,
  and what the api can leave out is optional: the `hostMaster`, `refresh`, `retry`, `expire`,
  `ttl` and `defaultRecords` of a DNS zone, the `authcode` of a registry contact and the
  `properties` of an update of a contact's registry properties.

## 0.1.0 - 2026-12-21 (API 2.18.0)

The first release, generated from API 2.18.0: the api's changes up to it are in the [API changelog](https://realtimeregister.com/docs/api/changelog/).

A 0.x beta: a new minor version marks a change to how the client is set up that may break your code, and every other release, a new API version included, is a patch release.
