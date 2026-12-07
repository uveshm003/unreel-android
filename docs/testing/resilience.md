# Shorts protection across service restarts

Tested on 2026-12-05 with the Android 17 (API 37) Medium Phone emulator, YouTube 21.47.483 (1561317016), and Unreel's debug build at `227c9e2`. The starting exit count was zero. Complete onboarding, grant consent in Apps, select Hard block for YouTube, and enable Unreel in Android Accessibility settings. On a phone with earlier activity, compare changes to its starting count.

| Check | Procedure | Emulator observation |
| --- | --- | --- |
| Ordinary video | Open a regular watch link and interact with the player while the service is connected. Return to Unreel Home. | The regular player stayed open and the exit count stayed at zero. |
| Shorts | From YouTube Home, tap Shorts. Return to Unreel and read the count. | YouTube returned to Home and the count rose to one. |
| Reboot | Leave consent, Hard block and the Android service enabled. Reboot and unlock the device. Open YouTube before opening Unreel, then tap Shorts. | Android rebound the service, YouTube returned to Home, and Unreel subsequently showed two exits. |
| Withdraw consent | Use “Turn off Shorts protection” in Unreel. With the service enabled in Android, open Shorts again. | The Shorts viewer stayed open and the exit count stayed at two. |

For a physical-device run, record the phone model, Android version, YouTube version code, and count before and after each row. Also test process death during an active budget session and during a five-minute pass. Record the remaining allowance and check for a stranded pause screen after recovery. Those cases and OEM-specific reboot behavior still require verification.

## Minified release APK

On 2026-12-07, the unsigned release APK from commit `35bab62` was copied and signed with a local development certificate for installation on the API 37 emulator. On a fresh install, onboarding led to the disclosure, Apps recognized YouTube 21.47.483, and Home showed zero exits. After accepting the disclosure, selecting Hard block, enabling the accessibility service and tapping Shorts in YouTube, Home showed one exit.
