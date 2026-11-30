# Spell effect revamp - plan (waiting for go-ahead)

Goal: find the grimoire spells whose effects feel underwhelming and give them their own look, like the newer
grimoires (Meridian, Vector, Ill Omen, Quiet Fuse, Foreseen, Bound Demon).

1. Measure every spell (no mod changes)
   - Uncached game-test run (`check.sh nocache`): effect packets in the first 2 s, damage, per spell.
   - One-off screenshot sweep: cast each spell at the dummy, picture at its peak, score how much of the screen the
     effect covers against an empty scene.
   - Rank: damaging spells with few effects and little screen change first.
2. Look at the weakest ~30 by hand (screenshots + code); drop false alarms (quiet buffs, late peaks).
   Send a contact sheet and a short "what's weak" list.
3. The user picks; a 1-2 line revamp idea per spell; build only after approval, in batches of 6-10 with before/after
   screenshots. Looks, sounds and camera feel only - damage, range, cooldown and mana unchanged unless chosen.
