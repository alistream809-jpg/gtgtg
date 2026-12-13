# MindCraft AI (Forge 1.20.1)
AI NPC mod. Build: push to GitHub -> Actions -> artifact `mindcraftai-forge-1.20.1` (JAR). Tag `v*` also creates a Release with the JAR.
Setup: edit `config/mindcraftai-common.toml` (provider, model, apiKey, endpoint) or use `/mindcraft provider|model|key|endpoint|test|status`.
Without a key the NPC runs in offline keyword mode (EN/TR).

## Implemented
Wand spawn + GUI, server-side NPC entity, owner permissions, persistent memory/inventory, OpenAI/Gemini/custom/local async client,
JSON action system, task queue + planner (log/cobblestone collection, crafting chain), follow/stay/come/sit/protect/guard/explore, combat, health commands, EN/TR.
## v0.2 additions
- 4 skins (Suit Glasses, Mafia Yakuza, Mafia Fancy, Police) + Steve: GUI "Skins" button (or AI: "polis ol").
- "Attack: ON/OFF" button: NPC attacks players on sight, but never creative/spectator players (survival/adventure only). Config: attackOwnerWhenAggressive.
- Idle NPC stands still and only turns its head toward the nearest player.
- NPC inventory GUI ("Inventory" button, or Shift+right-click with empty hand): hands, armor, 27-slot backpack. Armor is rendered.
- TACZ (optional, via reflection): NPC holds guns and fires them in fights. Config: taczShoot, taczInfiniteAmmo.
- Smarter AI prompt (world, owner, equipment context) + actions: attack_players, equip, unequip, skin.
Right-click NPC with empty hand = open control screen.

## v0.3 (V2)
- Building: AI/offline `build` action (templates house/tower/wall/pyramid or custom blueprints). Built where the owner looks, front faces the owner, site is cleared, foundation added. `undo_build` reverts the last structure. Config: allowBuilding, buildBlocksPerTick, buildMaxBlocks, buildClearSite.
- TACZ: gun is drawn first, shot results are logged ([MindCraftAI] TACZ shoot result), and a built-in gunshot fallback hurts targets if the TACZ API fails (taczFallbackShot / taczFallbackDamage).
- Commands: messages sent while the AI is busy are queued (not dropped); many action name aliases; plain-string actions accepted; new actions attack{target}, goto{x,y,z}.

## NOT implemented yet (honest list)
Custom skins/URL upload, GeckoLib animations (sit = crouch), sleep/wave, house building, Behavior/Combat/Inventory/Appearance/Statistics/Memory/Advanced tabs
(GUI has Chat + quick buttons; settings via config), trusted-player list, response caching, task persistence across restarts, tunnel mining.
Crafting simplification: a crafting_table ITEM in inventory is needed for tools. NOT yet compiled/tested in-game - first CI run may need small fixes.
