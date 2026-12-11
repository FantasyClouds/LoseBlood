English | [中文](README.md)

# Lose Blood

A standalone Minecraft mod built around a "blood loss" mechanic. It does not depend on, and is not part of, any modpack.

The role and disease playtest includes a blood-capacity attribute, a humanoid blood-level HUD, a manually triggered test disease, and a role editor.

## Environment

| Item | Value |
|---|---|
| Platform | Fabric |
| Minecraft | 1.21.1 |
| Java | 21 |
| Requirements | Fabric Loader (>= 0.16), Fabric API, **LDLib2**, **CloudsLib**, **Patchouli**, Fabric Language Kotlin |

LDLib2 is the UI / rendering / data-sync library this mod is built on, so it is a hard
requirement (2.2.42 or newer).

More Minecraft versions will be added as separate version modules: one code base, one jar per version.

## Build

```powershell
powershell -File tools/gw.ps1 buildAll     # build every version
powershell -File tools/gw.ps1 printMatrix  # show the supported version matrix
```

Output jars land in `versions/<version>/build/libs/` and can be dropped straight into `mods/`.

(`tools/gw.ps1` is just a thin wrapper around `gradlew` that works around a throttled
Cloudflare edge on this machine; on a healthy network plain `./gradlew buildAll` works too.)

## Usage

In a test world with cheats enabled, run `/loseblood editor` to edit a role’s blood capacity, disease parameters, and presentation text. Run `/loseblood status` to inspect the active role and blood state. See the [playtest walkthrough (Chinese)](docs/ROLE-PLAYTEST.md).

## License

MIT.
