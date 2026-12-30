# PIXY DUAL CLASH 1.4.0 (client-only, Fabric 1.21.11)

**Status: simulated and syntax-checked. Not compiled against Minecraft or tested in game.**

## Install
Build with JDK 25 (GitHub workflow java-version '25'). Put pixy-dual-clash-1.4.0.jar and Fabric API in mods,
remove older Dual Clash jars, and delete config/pixydualclash.json so new defaults apply.

## Use
    /dualclash attacker Name
    /dualclash defender Name
    /dualclash distance 20 | 30 | 60
    /dualclash start | pause | resume | restart | stop | status | reload | center
    /dualclash camera cinematic | free | reset

## Changelog
- Five scenes: punch clash and slide; challenge and double kick; underground ambush, one-hand block, torso
  punch, air kick, slam and defender reset; turn, rush punch, leg catch and spinning throw; low punch finisher.
- Circling rest mode between scenes. Default length 2 minutes (durationMinutes 1.5 to 6). Much of a long fight is rest.
- Smooth slow motion on impacts, new camera script, cloud deck in the last scene, darkening removed.

## New in 1.3.0
- Same five scenes. Living fighting stance, eased speed changes, about 2 minutes total.
- Underground: hop, head-first plunge, fighter not drawn while below, mound trail, upward burst.
- Blocks are temporarily hidden on your client only (brokenBlocks) and restored.
- Softer layered punch and kick effects (vanilla particle sprites), weaker shake, swing and tail sounds.

## SmoothPlayerAnimations (required, mod id spa_packs, 2.1.0+)
While SPA's jointed ("bent") model is enabled, fighters use its idle, walking and running clips, and this mod's
own jointed combat clips (elbows, knees, spine). Uses SpaApi variables plus graph entries merged by id; none of
SPA's files are copied or changed. Verified from its jar by reading only: clip directions and blending need
in-game testing. If SPA's animations break or stop loading, set useSmoothAnimations=false or remove this mod and
send the log lines containing [spa].

## Flashback
1. Start Flashback recording BEFORE `/dualclash start`.
2. Open the replay with the mod still installed. The fight rebuilds itself from the saved take
   (config/pixydualclash-takes.json) at the same world time, in free camera mode.
3. Use Flashback's camera, pause and seek. Do not delete the takes file, and record on the same computer.

This does not use a Flashback API. It relies on the replay reproducing world game time and player names,
and on detecting the replay by class name. All three need testing. Particles restart from the point you seek to.
The darkening is a screen overlay and may not appear in exported video.

## Limits
- Visual only: the server world never changes; others see nothing.
- The cloud deck is smoke particles, not a true overcast sky (needs particles enabled).
- The aerial kick needs open sky; low ceilings flatten it. Narrow side obstacles can clip.
- Player-type targets only. Without SPA's jointed model, limbs stay straight.
