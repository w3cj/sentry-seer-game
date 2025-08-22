# 3 * 8 = 24 -> Size of the sprite
SPRITE  player_sprite          "images/player.png"          3 3   FAST 5
SPRITE  trace_sprite          "images/traces.png"          3 3   FAST 5
SPRITE  bg_sprite             "images/bg-solid.png"        3 3   FAST 5
BITMAP  bg_row                "images/bg-row.png"

MAP_AUTO_PALETTE world_map "maps/world.tmx" Base FAST 0
MAP_AUTO_PALETTE background_map "maps/world.tmx" Background FAST 0
COLLISION_TILEMAP collision_map          "maps/world.tmx"           Collisions NONE 0
COLLISION_TILEMAP collectables_map          "maps/world.tmx"           Collectables NONE 0

WAV     song                   "sound/level-1.wav"    XGM
WAV     jump                   "sound/jump.wav"             XGM
WAV     scan_1                   "sound/scan-1.wav"             XGM
WAV     scan_2                   "sound/scan-2.wav"             XGM