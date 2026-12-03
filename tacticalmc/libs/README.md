# libs

Optional, development only. The build never compiles against these jars and
never ships them.

The compiled Fabric 1.20.1 fork of MrCrayfish's Gun Mod (`cgm`) needs two
libraries at runtime, so copy all three into this folder before a dev run:

```
libs/cgm-fabric-1.20.1-1.4.20.jar
libs/framework-0.8.0.jar
libs/forgeconfigapiport-8.0.3.jar
```

The three jars are already in `../../tacticalmc/pack/mods/` at the repository root; copy
them here (they are gitignored):

```
cp ../../tacticalmc/pack/mods/cgm-fabric-1.20.1-1.4.20.jar \
   ../../tacticalmc/pack/mods/framework-0.8.0.jar \
   ../../tacticalmc/pack/mods/forgeconfigapiport-8.0.3.jar .
```

`build.gradle` adds every `*.jar` here as `modRuntimeOnly`, so a dev run has the
real guns, scopes, ammo and grenades while `CgmWeaponBridge` still resolves them
through `Registries.ITEM` and NBT at runtime.

The CGM fork jar was built with Loom 1.11.8, which refuses to be remapped by an
older Loom. That is why this project uses Loom 1.11.8 and Gradle 8.14 (JDK 21
for the build JVM); the mod itself compiles with `options.release = 17`.

The shipped mod treats CGM as optional (`suggests` in `fabric.mod.json`): on a
server without it the gamemode still runs, with the bridge reporting no firearms.
