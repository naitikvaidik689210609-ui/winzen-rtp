# WinZenRTP 1.2.0 (Paper 26.3, Java 25)

## Build
- GitHub: upload all files (including `.github`), open Actions > Build JAR, download `WinZenRTP-jar`.
- Maven + JDK 25: `mvn -B clean package` -> `target/WinZenRTP-1.2.0.jar`
- JDK 25 + an already started Paper server: `python3 package_jar.py /path/to/server`

## Install and update
Put the JAR in `plugins/` and restart. When updating from WinzemRTP, remove the old JAR. The data folder is now `plugins/WinZenRTP/`; copy the old `data.yml` to keep locks.

## Commands and permissions
| Command | Permission | Default |
|---|---|---|
| `/rtp [overworld/nether/end]` (`/wild`, `/randomtp`) | winzenrtp.use | everyone |
| `/rtplock <dimension>` | winzenrtp.lock | op |
| `/rtpunlock <dimension>` | winzenrtp.unlock | op |
| `/winzenrtp reload` / `status` | winzenrtp.reload / winzenrtp.status | op |
| skip cooldown / lock | winzenrtp.bypass.cooldown / winzenrtp.bypass.lock | nobody |

## Style
`config.yml`: `small-caps` and `animations` toggles. `messages.yml`: all text; `{phase}` animates a gradient.

## Test checklist
- [ ] GUI border animates; items cannot be taken (click, shift-click, drag)
- [ ] 5-4-3-2-1 title, boss bar, helix; teleport works in all three dimensions
- [ ] Boss bar disappears on success, move, damage, lock, quit and reload
- [ ] Chat and action bar messages are animated and readable
- [ ] `/rtplock` survives a restart
