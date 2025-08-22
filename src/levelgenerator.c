#include "levelgenerator.h"

#include "resources.h"
#include "global.h"
#include "map.h"
#include "constants.h"

//Pointer to the collision map TILEMAP data
const TileMap* currentCollisionMap;

//Downlscaled size of the map in order to match the collision map size
Vect2D_u16 roomTileSize;

void freeCollisionMap() {
	//No memory to free since we're using static TILEMAP data
	currentCollisionMap = NULL;
}

void generateCollisionMap(const TileMap* collisionMap) {
	roomSize = newAABB(0, LEVEL_WIDTH_PIXELS, 0, LEVEL_HEIGHT_PIXELS);

	//Each tile is GAME_TILE_SIZExGAME_TILE_SIZE px so we divide LEVEL_WIDTH_PIXELS / GAME_TILE_SIZE, we use bitshifts because it is more performant than divisions
	roomTileSize = newVector2D_u16(LEVEL_WIDTH_TILES, LEVEL_HEIGHT_TILES);

	//Store reference to the collision map TILEMAP
	currentCollisionMap = collisionMap;
	
	// Collision map loaded successfully
}

u16 getTileValue(s16 x, s16 y) {
	if (x >= roomTileSize.x || x < 0 || y < 0 || y >= roomTileSize.y || !currentCollisionMap)
		return 0;

	// Return the collision value directly from the tilemap
	// Our custom COLLISION_TILEMAP extension already outputs the correct values:
	// 0 = no collision, 1 = ground, 2 = ladder, 4 = one-way platform
	return currentCollisionMap->tilemap[y * currentCollisionMap->w + x];
}