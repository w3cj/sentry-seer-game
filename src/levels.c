#include "levels.h"

#include "levelgenerator.h"
#include "map.h"
#include "global.h"
#include "traces.h"

#include "resources.h"

void loadLevel() {
	PAL_setPalette(LEVEL_PALETTE, world_map_palette.data, DMA);

	VDP_loadTileSet(&world_map_tileset0, TILE_USER_INDEX, DMA);
	bgb = MAP_create(&background_map, BG_B, TILE_ATTR_FULL(LEVEL_PALETTE, FALSE, FALSE, FALSE, TILE_USER_INDEX));
	bga = MAP_create(&world_map, BG_A, TILE_ATTR_FULL(LEVEL_PALETTE, FALSE, FALSE, FALSE, TILE_USER_INDEX));

	generateCollisionMap(&collision_map);

	// Initialize trace sprites based on collectables map
	initTraceSprites();

	XGM_setPCM(SONG_LEVEL_1, song, sizeof(song));
	XGM_startPlayPCM(SONG_LEVEL_1, 1, SOUND_PCM_CH2);
}