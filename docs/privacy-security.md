# Privacy and security

Prayer is private. Anis collects nothing, because it has nowhere to send it.

## What is stored

| Data | Where | Removed when |
|---|---|---|
| Name, email, city. On the iPhone, the school of law. Android no longer asks for it, and its old column stays unused | `user.db` on the phone | Account deleted |
| Password | PBKDF2 hash and salt, never the password | Account deleted |
| Khatmas, nights, rak'at, groups | `user.db` | Khatma or account deleted |
| Surahs known by heart, and when they were last recited in a prayer | `user.db`, also for a guest | Account deleted, or app deleted for a guest |
| Last place read | `SharedPreferences` or `UserDefaults`, one for each account | Account deleted |
| Settings | `SharedPreferences` or `UserDefaults` | App deleted |
| Prayer waiting for a confirmation | `SharedPreferences` or `UserDefaults`, one for each account | Confirmed, discarded, or account deleted |
| Location | Nowhere. The code of the nearest city replaces it at once | Immediately |
| Voice | Nowhere. Processed in memory, then forgotten | Immediately |

## Rules

1. **No internet.** The Android manifest never declares `INTERNET`, not even through a library. The iPhone app makes no network call.
2. **Passwords:** PBKDF2-HMAC-SHA256, 600,000 iterations, 16 random bytes of salt, compared in constant time. The number comes from the [OWASP password storage guide](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html). Hash off the main thread.
3. **Login errors** never say whether the email exists.
4. **Every query uses parameters.** Never build SQL by joining text.
5. **Roles are checked in the repository**, not only in the interface.
6. **No copy leaves the phone through a backup.** Android: `allowBackup="false"` and `data_extraction_rules.xml`. iPhone: `UserDatabase.onDisk` excludes the file. The cost: changing phone starts from zero, so the interface must say it.
7. **Logs** never contain an email, a name, a password or a position in the Quran.
8. **Exported plans** contain the plan and the first names the person chose to share, nothing else.

## Permissions

| Permission | When it is asked | If refused |
|---|---|---|
| Microphone | When the person chooses to be followed by voice, or starts an everyday prayer. A model on the phone hears the last 4 seconds, and nothing is kept | Tap, and the steady pace |
| Notifications | Once on home on Android, for the next prayer, after a window that says why. Else when the person turns on a reminder or the adhan | None of them |
| Restart of the phone (Android) | Never asked, granted by the system. Sets the alarms again | |
| Exact alarms (Android) | Never asked, granted by the system, for the adhan at its minute. On Android 12 the person can take it back | The adhan can be late |
| Approximate location (Android) | When the person taps "Use my location". The screen says why before | The person picks a city in the list |

Say why before the system dialog appears. Never ask in the pages of the first start.

## An honest limit

The password protects the account inside the app. It does not encrypt the database: someone who fully controls the unlocked phone can read it. Say so if asked, and do not promise more.

## Never commit

`.env`, `*.jks`, `*.keystore`, `keystore.properties`, `ios/Config/Local.xcconfig`, a recording of anyone, the Quran text or its font. For audio files, `make check` fails, and `make hooks` stops the commit.
