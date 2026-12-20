# Release signing keystore

`release-signing.p12` is the **stable release signing identity** of this app.

## Why it lives in the repo

GitHub runners generate a fresh debug keystore on every job, so builds signed
with it all have *different* certificates — each update would fail with
`INSTALL_FAILED_UPDATE_INCOMPATIBLE` and force an uninstall (which wipes the
user's settings). Committing one keystore means **every release from v1.3.0 on
shares the same signature**, so updates install directly over the previous
version and settings are preserved.

For a hobby open-source app this is an accepted trade-off: anyone who can push
a release tag could publish an update anyway. The passwords below are public by
design — they protect nothing beyond consistency.

## Credentials

| Field     | Value            |
|-----------|------------------|
| Type      | PKCS12 (`.p12`)  |
| Alias     | `assistivetouch` |
| Store pass| `assistivetouch` |
| Key pass  | `assistivetouch` |
| Subject   | CN=AssistiveTouch, O=AssistiveTouch, C=BD |
| Valid until | 2056-12-12     |

CI may still override everything with the `RELEASE_KEYSTORE_*` repository
secrets; when they are absent the committed keystore is used automatically.

## Never do this

- Do not regenerate or delete this file — existing installs could no longer
  update (one uninstall would be needed again).
- Do not use it for anything but release signing.
